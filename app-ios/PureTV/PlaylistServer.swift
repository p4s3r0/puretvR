import Foundation
import Network
import PureTVCore

/// AVPlayer loads its manifests over loopback. Segment bytes and keys stay on the CDN.
@MainActor
final class PlaylistServer {
    private let playback: IosPlayback
    private let prefix = "/\(UUID().uuidString)/"
    private var listener: NWListener?
    private var startup: CheckedContinuation<URL, Error>?
    private var connections: [ObjectIdentifier: NWConnection] = [:]
    private var tasks: [ObjectIdentifier: Task<Void, Never>] = [:]

    private(set) var url: URL?
    private(set) var waitingForContent = false

    init(playback: IosPlayback) {
        self.playback = playback
    }

    func start() async throws -> URL {
        let parameters = NWParameters.tcp
        parameters.acceptLocalOnly = true
        parameters.requiredLocalEndpoint = .hostPort(host: "127.0.0.1", port: .any)
        let listener = try NWListener(using: parameters)
        self.listener = listener
        listener.stateUpdateHandler = { [weak self] state in
            Task { @MainActor in self?.listenerChanged(state) }
        }
        listener.newConnectionHandler = { [weak self] connection in
            Task { @MainActor in
                guard let self else { connection.cancel(); return }
                self.accept(connection)
            }
        }
        return try await withCheckedThrowingContinuation { continuation in
            startup = continuation
            listener.start(queue: .main)
        }
    }

    func stop() {
        if let startup {
            self.startup = nil
            startup.resume(throwing: CancellationError())
        }
        listener?.cancel()
        listener = nil
        url = nil
        playback.stop()
        for task in tasks.values { task.cancel() }
        for connection in connections.values { connection.cancel() }
        tasks.removeAll()
        connections.removeAll()
    }

    private func listenerChanged(_ state: NWListener.State) {
        guard let startup else { return }
        switch state {
        case .ready:
            guard let port = listener?.port,
                  let url = URL(string: "http://127.0.0.1:\(port.rawValue)\(prefix)master.m3u8") else {
                self.startup = nil
                startup.resume(throwing: ServerError.missingAddress)
                stop()
                return
            }
            self.startup = nil
            self.url = url
            startup.resume(returning: url)
        case .failed(let error), .waiting(let error):
            self.startup = nil
            startup.resume(throwing: error)
            stop()
        case .cancelled:
            self.startup = nil
            startup.resume(throwing: CancellationError())
        default:
            break
        }
    }

    private func accept(_ connection: NWConnection) {
        guard listener != nil, connections.count < 16 else { connection.cancel(); return }
        let id = ObjectIdentifier(connection)
        connections[id] = connection
        tasks[id] = Task { [weak self] in
            do { try await Task.sleep(nanoseconds: 5_000_000_000) }
            catch { return }
            self?.close(connection)
        }
        connection.stateUpdateHandler = { [weak self, weak connection] state in
            guard case .failed = state, let connection else { return }
            Task { @MainActor in self?.close(connection) }
        }
        connection.start(queue: .main)
        readRequest(connection, received: Data())
    }

    private func readRequest(_ connection: NWConnection, received: Data) {
        connection.receive(minimumIncompleteLength: 1, maximumLength: 8192) { [weak self] data, _, completed, error in
            Task { @MainActor in
                guard let self, self.connections[ObjectIdentifier(connection)] != nil else { return }
                var header = received
                if let data { header.append(data) }
                if header.count > 8192 {
                    self.respond(to: connection, status: "431 Request Header Fields Too Large")
                } else if let end = header.range(of: Data("\r\n\r\n".utf8)) {
                    self.handle(connection, header: Data(header[..<end.lowerBound]))
                } else if completed || error != nil {
                    self.close(connection)
                } else {
                    self.readRequest(connection, received: header)
                }
            }
        }
    }

    private func handle(_ connection: NWConnection, header: Data) {
        let id = ObjectIdentifier(connection)
        tasks.removeValue(forKey: id)?.cancel()
        let parts = String(decoding: header, as: UTF8.self).components(separatedBy: "\r\n")[0].split(separator: " ")
        guard parts.count == 3, parts[0] == "GET" || parts[0] == "HEAD" else {
            respond(to: connection, status: "400 Bad Request")
            return
        }
        let path = parts[1].prefix { $0 != "?" }
        guard path.hasPrefix(prefix) else {
            respond(to: connection, status: "404 Not Found")
            return
        }
        let name = String(path.dropFirst(prefix.count))
        let headOnly = parts[0] == "HEAD"
        if name == "master.m3u8" {
            respond(to: connection, status: "200 OK", content: playback.masterPlaylist, headOnly: headOnly)
        } else if playback.hasMediaRoute(name: name) {
            tasks[id] = Task { [weak self] in
                guard let self else { return }
                await self.serveMedia(name, to: connection, headOnly: headOnly)
            }
        } else {
            respond(to: connection, status: "404 Not Found")
        }
    }

    private func serveMedia(_ name: String, to connection: NWConnection, headOnly: Bool) async {
        do {
            let playlist = try await playback.mediaPlaylist(name: name)
            guard !Task.isCancelled, connections[ObjectIdentifier(connection)] != nil else { return }
            waitingForContent = playlist.waitingForContent
            if let content = playlist.content {
                respond(to: connection, status: "200 OK", content: content, headOnly: headOnly)
            } else {
                // A failed or empty filtered manifest must never send the original window.
                respond(to: connection, status: "503 Service Unavailable")
            }
        } catch {
            if !Task.isCancelled { respond(to: connection, status: "502 Bad Gateway") }
        }
    }

    private func respond(to connection: NWConnection, status: String, content: String = "", headOnly: Bool = false) {
        let body = Data(content.utf8)
        let header = "HTTP/1.1 \(status)\r\nContent-Type: application/vnd.apple.mpegurl\r\n"
            + "Cache-Control: no-store\r\nContent-Length: \(body.count)\r\nConnection: close\r\n\r\n"
        var response = Data(header.utf8)
        if !headOnly { response.append(body) }
        connection.send(content: response, completion: .contentProcessed { [weak self] _ in
            Task { @MainActor in self?.close(connection) }
        })
    }

    private func close(_ connection: NWConnection) {
        let id = ObjectIdentifier(connection)
        tasks.removeValue(forKey: id)?.cancel()
        connections.removeValue(forKey: id)
        connection.cancel()
    }

    private enum ServerError: Error { case missingAddress }
}

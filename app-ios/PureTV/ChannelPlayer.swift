import AVKit
import Combine
import OSLog
import PureTVCore
import SwiftUI

@MainActor
struct ChannelPlayer: View {
    @Environment(\.dismiss) private var dismiss
#if os(tvOS)
    @Environment(\.colorScheme) private var tvColorScheme

    private var tvPalette: PremiumTVPalette { PremiumTVPalette(dark: tvColorScheme == .dark) }
#endif
    @ObservedObject var account: TwitchAccount
    let channel: IosChannel

    @StateObject private var chat = StreamChat()
    @State private var player: AVPlayer?
    @State private var playlistServer: PlaylistServer?
    @State private var protectedRetry: Task<Void, Never>?
    @State private var audioActive = false
    @State private var error: String?
    @State private var playbackAttempt = 0
    @State private var fullscreen = false
    @State private var showChatSignIn = false

    private var chatCredentials: StreamChat.Credentials? {
        guard let session = account.session, session.canChat else { return nil }
        return StreamChat.Credentials(token: session.accessToken, login: session.login)
    }

    var body: some View {
        playerLayout
#if os(tvOS)
        .background((fullscreen ? Color.black : tvPalette.background).ignoresSafeArea())
#else
        .background(fullscreen ? .black : Color(uiColor: .systemBackground))
#endif
#if os(iOS)
        .statusBarHidden(fullscreen)
#elseif os(tvOS)
        .onExitCommand {
            if fullscreen { fullscreen = false }
            else { dismiss() }
        }
#endif
        .sheet(isPresented: $showChatSignIn) {
            TwitchSignInView(account: account) { showChatSignIn = false }
        }
        .task(id: playbackAttempt) { if channel.isLive { await startPlayback() } }
        .task(id: chatCredentials) {
            if channel.isLive { chat.connect(viewer: account.viewer, channel: channel.login, credentials: chatCredentials) }
        }
        .onDisappear {
            stopPlayback()
            chat.disconnect()
        }
        .onReceive(NotificationCenter.default.publisher(for: .AVPlayerItemFailedToPlayToEndTime)) { event in
            guard let item = event.object as? AVPlayerItem, item === player?.currentItem else { return }
            failPlayback()
        }
    }

    @ViewBuilder private var playerLayout: some View {
#if os(tvOS)
        if channel.isLive && fullscreen {
            video
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(.black)
                .ignoresSafeArea()
        } else {
            VStack(alignment: .leading, spacing: 12) {
                header
                    .padding(.vertical, 4)
                    .background(tvPalette.chrome, in: RoundedRectangle(cornerRadius: 7))
                    .overlay { playerBorder }
                if channel.isLive {
                    HStack(alignment: .top, spacing: 12) {
                        VStack(alignment: .leading, spacing: 8) {
                            video
                                .aspectRatio(16 / 9, contentMode: .fit)
                                .background(.black)
                                .clipShape(RoundedRectangle(cornerRadius: 7))
                                .overlay { playerBorder }
                            streamDetails
                        }
                        StreamChatPanel(chat: chat, hasChatAccess: chatCredentials != nil,
                                        isSignedIn: account.session != nil) { showChatSignIn = true }
                            .frame(width: 350)
                            .background(tvPalette.chrome, in: RoundedRectangle(cornerRadius: 7))
                            .overlay { playerBorder }
                    }
                } else {
                    Text("This channel is offline.").foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 38)
            .padding(.vertical, 16)
        }
#else
        GeometryReader { geometry in
            VStack(spacing: 0) {
                if !fullscreen { header }

                if channel.isLive {
                    video
                        .frame(maxWidth: .infinity)
                        .frame(height: fullscreen ? nil : min(geometry.size.width * 9 / 16, geometry.size.height * 0.53))
                        .frame(maxHeight: fullscreen ? .infinity : nil)
                        .background(.black)
                        .ignoresSafeArea(fullscreen ? .all : [], edges: .all)

                    if !fullscreen {
                        streamDetails
                        StreamChatPanel(chat: chat, hasChatAccess: chatCredentials != nil,
                                        isSignedIn: account.session != nil) { showChatSignIn = true }
                    }
                } else {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("This channel is offline.")
                        Link("Open channel on Twitch", destination: profileURL)
                    }
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
            }
            .overlay(alignment: .topTrailing) {
                if fullscreen {
                    Button {
                        fullscreen = false
                    } label: {
                        Label("Exit fullscreen", systemImage: "arrow.down.right.and.arrow.up.left")
                            .labelStyle(.iconOnly)
                            .padding(9)
                            .background(.black.opacity(0.7), in: RoundedRectangle(cornerRadius: 6))
                    }
                    .buttonStyle(.plain)
                    .foregroundStyle(.white)
                    .padding(8)
                }
            }
        }
#endif
    }

#if os(tvOS)
    private var playerBorder: some View {
        RoundedRectangle(cornerRadius: 7)
            .strokeBorder(tvPalette.line)
            .allowsHitTesting(false)
    }
#endif

    private var profileURL: URL {
        URL(string: "https://www.twitch.tv")!.appendingPathComponent(channel.login)
    }

    private var header: some View {
        HStack(spacing: 12) {
            Button { dismiss() } label: {
                Label("Back to channels", systemImage: "chevron.left")
#if os(iOS)
                    .labelStyle(.iconOnly)
                    .frame(minWidth: 32, minHeight: 40)
#endif
            }
#if os(tvOS)
            .buttonStyle(.bordered)
            .controlSize(.small)
#else
            .buttonStyle(.plain)
#endif

#if os(tvOS)
            Text(channel.name).font(.headline.weight(.semibold)).lineLimit(1)
#else
            Link(destination: profileURL) {
                Text(channel.name)
                    .font(.subheadline.weight(.semibold))
                    .lineLimit(1)
            }
            .accessibilityHint("Opens this channel on Twitch")
#endif
            Spacer(minLength: 4)

            if channel.isLive {
                Button { fullscreen = true } label: {
                    Label("Fullscreen", systemImage: "arrow.up.left.and.arrow.down.right")
#if os(iOS)
                        .labelStyle(.iconOnly)
                        .frame(minWidth: 40, minHeight: 40)
#endif
                }
#if os(tvOS)
                .buttonStyle(.bordered)
                .controlSize(.small)
#else
                .buttonStyle(.plain)
#endif
            }
        }
        .padding(.horizontal, 8)
    }

    @ViewBuilder private var video: some View {
        if let player, let item = player.currentItem {
            NativeStreamPlayer(player: player)
                .onReceive(item.publisher(for: \.status).receive(on: RunLoop.main)) { status in
                    if status == .failed && item === self.player?.currentItem { failPlayback() }
                }
        } else if let error {
            VStack(spacing: 6) {
                Text(error).multilineTextAlignment(.center)
                Button("Try again") { playbackAttempt += 1 }
            }
            .padding(8)
            .foregroundStyle(.white)
        } else {
            ProgressView(protectedRetry == nil ? "Connecting to stream" : "Waiting for stream content")
                .tint(.white).foregroundStyle(.white)
        }
    }

    private var streamDetails: some View {
        VStack(alignment: .leading, spacing: 3) {
            if !channel.title.isEmpty {
                Text(channel.title).font(.subheadline.weight(.semibold)).lineLimit(2)
            }
            HStack(spacing: 7) {
                Label("Live", systemImage: "circle.fill")
                    .font(.caption2.weight(.bold)).foregroundStyle(.red)
                if !channel.category.isEmpty {
                    Text(channel.category).font(.caption).foregroundStyle(.secondary).lineLimit(1)
                }
                Spacer(minLength: 0)
                if let count = channel.viewerCount {
                    Text("\(count.intValue.formatted(.number.notation(.compactName))) viewers")
                        .font(.caption2).foregroundStyle(.secondary)
                }
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 7)
    }

    private func startPlayback() async {
        error = nil
        do {
            let playback = try await account.viewer.playback(login: channel.login)
            try Task.checkCancellation()
            let server = PlaylistServer(playback: playback)
            playlistServer = server
            let streamUrl = try await server.start()
            try Task.checkCancellation()
            let audio = AVAudioSession.sharedInstance()
            do {
                try audio.setCategory(.playback, mode: .moviePlayback)
                try audio.setActive(true)
                audioActive = true
            } catch {
                stopPlayback()
                self.error = "Couldn’t start audio playback."
                return
            }
            play(streamUrl)
        } catch {
            if !Task.isCancelled { failPlayback() }
        }
    }

    private func play(_ url: URL) {
        let player = AVPlayer(url: url)
        self.player = player
        player.play()
    }

    private func failPlayback() {
        if let server = playlistServer, server.waitingForContent, let url = server.url, protectedRetry == nil {
            player?.pause()
            player = nil
            protectedRetry = Task {
                do { try await Task.sleep(nanoseconds: 2_000_000_000) }
                catch { return }
                guard playlistServer === server else { return }
                protectedRetry = nil
                play(url)
            }
            return
        }
        stopPlayback()
        error = "Couldn’t play this stream."
    }

    private func stopPlayback() {
        protectedRetry?.cancel()
        protectedRetry = nil
        player?.pause()
        player = nil
        playlistServer?.stop()
        playlistServer = nil
        if audioActive {
            audioActive = false
            do {
                try AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
            } catch {
                Logger(subsystem: "PureTV", category: "Playback").notice("Couldn’t release the audio session.")
            }
        }
    }
}

private struct NativeStreamPlayer: UIViewControllerRepresentable {
    let player: AVPlayer

    func makeUIViewController(context: Context) -> AVPlayerViewController {
        let controller = AVPlayerViewController()
        controller.player = player
        controller.videoGravity = .resizeAspect
        controller.allowsPictureInPicturePlayback = false
        return controller
    }

    func updateUIViewController(_ controller: AVPlayerViewController, context: Context) {
        if controller.player !== player { controller.player = player }
    }
}

@MainActor
private final class StreamChat: ObservableObject {
    struct Credentials: Equatable {
        let token: String
        let login: String
    }

    @Published private(set) var snapshot: IosChatSnapshot?
    private var session: IosChatSession?
    private var generation = UUID()

    func connect(viewer: IosViewer, channel: String, credentials: Credentials?) {
        disconnect()
        let current = generation
        let session = viewer.chat(login: channel, accessToken: credentials?.token, viewerLogin: credentials?.login)
        self.session = session
        session.start { [weak self] snapshot in
            Task { @MainActor in
                guard let self, self.generation == current else { return }
                self.snapshot = snapshot
            }
        }
    }

    func disconnect() {
        generation = UUID()
        session?.stop()
        session = nil
        snapshot = nil
    }

    func send(_ text: String) async throws {
        guard let session else { throw ChatError.disconnected }
        try await session.send(text: text)
    }

    private enum ChatError: Error { case disconnected }
}

@MainActor
private struct StreamChatPanel: View {
    @ObservedObject var chat: StreamChat
    let hasChatAccess: Bool
    let isSignedIn: Bool
    let enableChat: () -> Void
    @State private var draft = ""
    @State private var followLatest = true
    @State private var sending = false
    @State private var failedToSend = false

    private var messages: [ChatMessage] { chat.snapshot?.messages ?? [] }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Text("Chat").font(.subheadline.weight(.semibold))
                Spacer()
#if os(tvOS)
                Button(followLatest ? "Pause auto-scroll" : "Resume auto-scroll") {
                    followLatest.toggle()
                }
                .controlSize(.small)
#endif
                if chat.snapshot?.connected != true {
                    Text("Connecting…").font(.caption2).foregroundStyle(.secondary)
                }
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 6)
            .background(.primary.opacity(0.05))

            ScrollViewReader { reader in
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 4) {
                        ForEach(messages, id: \.id) { message in
                            chatRow(message)
                        }
                        Color.clear.frame(height: 1).id(ChatEnd.end)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(8)
                }
#if os(tvOS)
                .focusable()
#else
                .simultaneousGesture(DragGesture().onChanged { _ in followLatest = false })
#endif
                .onChange(of: messages.last?.id) { _ in
                    if followLatest { reader.scrollTo(ChatEnd.end, anchor: .bottom) }
                }
                .onChange(of: followLatest) { following in
                    if following { reader.scrollTo(ChatEnd.end, anchor: .bottom) }
                }
#if os(iOS)
                .overlay(alignment: .bottomTrailing) {
                    if !followLatest {
                        Button("Latest") { followLatest = true }
                        .buttonStyle(.bordered)
                        .controlSize(.small)
                        .padding(6)
                    }
                }
#endif
            }
            Divider()

            if hasChatAccess {
                HStack(spacing: 6) {
#if os(tvOS)
                    TextField("Send a message", text: $draft)
#else
                    TextField("Send a message", text: $draft, axis: .vertical)
                        .lineLimit(1...3)
                        .font(.subheadline)
                        .textInputAutocapitalization(.never)
#endif
                    Button { send() } label: {
                        Label("Send message", systemImage: "paperplane.fill").labelStyle(.iconOnly)
                    }
                    .disabled(chat.snapshot?.canSend != true || sending || draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 7)
                if failedToSend {
                    Text("Couldn’t send your message. Try again.")
                        .font(.caption2).foregroundStyle(.red)
                        .padding(.horizontal, 10)
                }
            } else {
                Button(isSignedIn ? "Enable chat access" : "Sign in to send messages", action: enableChat)
                    .font(.caption.weight(.semibold))
                    .padding(.horizontal, 10)
                    .padding(.vertical, 7)
            }
        }
    }

    private enum ChatEnd { case end }

    private func chatRow(_ message: ChatMessage) -> some View {
        let line: Text
        if message.deleted {
            line = Text("Message deleted").foregroundColor(.secondary)
        } else if message.isSystem {
            line = Text(verbatim: message.message).foregroundColor(.secondary)
        } else {
            line = Text(verbatim: "\(message.displayName): ").fontWeight(.semibold).foregroundColor(.accentColor)
                + Text(verbatim: message.message)
        }
        return line.font(.caption)
            .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func send() {
        let text = draft.trimmingCharacters(in: .whitespacesAndNewlines)
        sending = true
        failedToSend = false
        Task {
            defer { sending = false }
            do {
                try await chat.send(text)
                if draft.trimmingCharacters(in: .whitespacesAndNewlines) == text { draft = "" }
                followLatest = true
            } catch {
                failedToSend = true
            }
        }
    }
}

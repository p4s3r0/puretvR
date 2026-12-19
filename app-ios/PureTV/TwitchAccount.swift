import Foundation
import PureTVCore
import Security
import SwiftUI

@MainActor
final class TwitchAccount: ObservableObject {
    @Published private(set) var session: Session?
    @Published var error: String?
    let viewer: IosViewer
    private var validation: Task<Session?, Error>?

    init() {
        let clientId = Bundle.main.object(forInfoDictionaryKey: "TwitchPublicClientID") as? String
        viewer = IosViewer(publicClientId: clientId.flatMap { $0.isEmpty ? nil : $0 })
        do {
            session = try SessionStore.load()
            if let session, session.clientId != viewer.clientId {
                try signOut()
            }
        } catch {
            self.error = error.localizedDescription
        }
    }

    struct Session: Codable, Equatable {
        let clientId: String
        let userId: String
        let login: String
        let accessToken: String
        let refreshToken: String?
        let expiresAt: Date
        let validatedAt: Date
        let chatAccess: Bool?

        var canChat: Bool { chatAccess == true }

        func validated(at date: Date, chatAccess: Bool) -> Session {
            Session(clientId: clientId, userId: userId, login: login, accessToken: accessToken,
                    refreshToken: refreshToken, expiresAt: expiresAt, validatedAt: date,
                    chatAccess: chatAccess)
        }
    }

    func signIn(with token: TokenResponse) async throws {
        guard let user = try await viewer.validateSession(accessToken: token.accessToken) else {
            throw AccountError.authorizationRejected
        }
        try Task.checkCancellation()
        let chatAccess = user.has(scope: "chat:read") && user.has(scope: "chat:edit")
        try persist(makeSession(token: token, userId: user.userId, login: user.login, chatAccess: chatAccess)
            .validated(at: Date(), chatAccess: chatAccess))
    }

    func signOut() throws {
        try SessionStore.clear()
        validation?.cancel()
        session = nil
    }

    func currentSession() async throws -> Session? {
        if let validation { return try await validation.value }
        guard let session else { return nil }

        let task = Task { try await self.check(session) }
        validation = task
        defer { validation = nil }
        return try await task.value
    }

    private func check(_ previous: Session) async throws -> Session? {
        let now = Date()
        if previous.expiresAt > now {
            if previous.chatAccess != nil, now.timeIntervalSince(previous.validatedAt) < 3600 { return previous }
            if let user = try await viewer.validateSession(accessToken: previous.accessToken) {
                guard session == previous else { return session }
                let validated = previous.validated(at: now, chatAccess: user.has(scope: "chat:read") && user.has(scope: "chat:edit"))
                try persist(validated)
                return validated
            }
        }
        if viewer.canRefreshSession, let refreshToken = previous.refreshToken,
           let token = try await viewer.renewSession(refreshToken: refreshToken) {
            guard session == previous else { return session }
            let renewed = try makeSession(token: token, userId: previous.userId, login: previous.login,
                                          chatAccess: previous.canChat, previousRefreshToken: refreshToken)
            try persist(renewed)
            return renewed
        }
        guard session == previous else { return session }
        try signOut()
        error = "Your Twitch session ended. Sign in again to see your followed channels."
        return nil
    }

    private func makeSession(token: TokenResponse, userId: String, login: String, chatAccess: Bool,
                             previousRefreshToken: String? = nil) throws -> Session {
        guard token.expiresInSeconds > 0, !token.accessToken.isEmpty else {
            throw AccountError.authorizationRejected
        }
        return Session(
            clientId: viewer.clientId, userId: userId, login: login, accessToken: token.accessToken,
            refreshToken: token.refreshToken ?? previousRefreshToken, expiresAt: Date().addingTimeInterval(Double(token.expiresInSeconds)),
            validatedAt: Date.distantPast, chatAccess: chatAccess
        )
    }

    private func persist(_ session: Session) throws {
        try SessionStore.save(session)
        self.session = session
    }
}

private enum AccountError: LocalizedError {
    case keychain(OSStatus)
    case invalidKeychainData
    case authorizationRejected

    var errorDescription: String? {
        switch self {
        case .keychain(let status): return "Couldn’t access your Twitch session in Keychain (\(status))."
        case .invalidKeychainData: return "The saved Twitch session couldn’t be read."
        case .authorizationRejected: return "Twitch didn’t accept this sign-in. Please try again."
        }
    }
}

private enum SessionStore {
    private static let query: [String: Any] = [
        kSecClass as String: kSecClassGenericPassword,
        kSecAttrService as String: "io.github.p4s3r0.PureTVRestyled.twitch",
        kSecAttrAccount as String: "session"
    ]

    static func load() throws -> TwitchAccount.Session? {
        var request = query
        request[kSecReturnData as String] = true
        request[kSecMatchLimit as String] = kSecMatchLimitOne
        var item: CFTypeRef?
        let status = SecItemCopyMatching(request as CFDictionary, &item)
        if status == errSecItemNotFound { return nil }
        guard status == errSecSuccess else { throw AccountError.keychain(status) }
        guard let data = item as? Data else { throw AccountError.invalidKeychainData }
        return try JSONDecoder().decode(TwitchAccount.Session.self, from: data)
    }

    static func save(_ session: TwitchAccount.Session) throws {
        let data = try JSONEncoder().encode(session)
        let update = [kSecValueData as String: data] as CFDictionary
        var status = SecItemUpdate(query as CFDictionary, update)
        if status == errSecItemNotFound {
            var item = query
            item[kSecValueData as String] = data
            item[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
            status = SecItemAdd(item as CFDictionary, nil)
        }
        guard status == errSecSuccess else { throw AccountError.keychain(status) }
    }

    static func clear() throws {
        let status = SecItemDelete(query as CFDictionary)
        guard status == errSecSuccess || status == errSecItemNotFound else {
            throw AccountError.keychain(status)
        }
    }
}

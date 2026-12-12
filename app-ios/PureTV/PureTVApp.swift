import OSLog
import PureTVCore
import SwiftUI
import UIKit

@main
struct PureTVApp: App {
    @AppStorage("darkTheme") private var darkTheme = true

    var body: some Scene {
        WindowGroup {
            DirectoryView(darkTheme: $darkTheme)
                .preferredColorScheme(darkTheme ? .dark : .light)
                .tint(Color(red: 0.57, green: 0.27, blue: 1))
        }
    }
}

@MainActor
private struct DirectoryView: View {
    @Binding var darkTheme: Bool
    @Environment(\.scenePhase) private var scenePhase
    @StateObject private var account = TwitchAccount()
    @State private var showSignIn = false
    @State private var query = ""
    @State private var channels: [IosChannel] = []
    @State private var selection: ChannelSelection?
    @State private var error: String?
    @State private var loading = true
    @State private var retry = 0
    @State private var shownFor: DirectoryRequest?

    private var request: DirectoryRequest {
        DirectoryRequest(query: query.trimmingCharacters(in: .whitespacesAndNewlines),
                         userId: account.session?.userId, retry: retry)
    }

    var body: some View {
        NavigationStack {
            directoryContent
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(darkTheme ? Color(red: 0.045, green: 0.042, blue: 0.055) : Color(uiColor: .systemBackground))
                .navigationTitle(request.isFollowing ? "Following" : "Channels")
                .navigationBarTitleDisplayMode(.inline)
                .searchable(text: $query, placement: .navigationBarDrawer(displayMode: .automatic), prompt: "Search channels")
                .toolbar {
                    ToolbarItem(placement: .primaryAction) {
                        Menu {
                            if let session = account.session {
                                Text("@\(session.login)")
                                Button("Sign out", role: .destructive) {
                                    do { try account.signOut() }
                                    catch { account.error = "Couldn’t sign out of Twitch. Please try again." }
                                }
                            } else {
                                Button("Sign in to Twitch") { showSignIn = true }
                            }
                            Button(darkTheme ? "Light theme" : "Dark theme") { darkTheme.toggle() }
                        } label: {
                            Image(systemName: account.session == nil ? "person.crop.circle" : "person.crop.circle.fill")
                        }
                        .accessibilityLabel("Account and settings")
                    }
                }
                .task(id: request) { await loadChannels(for: request) }
                .task(id: scenePhase) { await validateSessionWhileActive() }
                .fullScreenCover(item: $selection) { selection in
                    ChannelPlayer(account: account, channel: selection.channel)
                }
                .sheet(isPresented: $showSignIn) {
                    TwitchSignInView(account: account) {
                        query = ""
                        showSignIn = false
                    }
                }
                .alert("Twitch account", isPresented: Binding(
                    get: { account.error != nil },
                    set: { if !$0 { account.error = nil } }
                )) {
                    Button("OK", role: .cancel) {}
                } message: {
                    if let error = account.error { Text(error) }
                }
        }
    }

    @ViewBuilder private var directoryContent: some View {
        if request.isFollowing && request.userId == nil {
            VStack(spacing: 8) {
                Text("See your followed channels").font(.headline)
                Button("Sign in to Twitch") { showSignIn = true }
            }
        } else if loading || shownFor != request {
            ProgressView(request.isFollowing ? "Loading followed channels" : "Loading channels")
        } else if let error {
            VStack(spacing: 8) {
                Text(error).multilineTextAlignment(.center)
                Button("Try again") { retry += 1 }
            }
            .padding(12)
        } else {
            ScrollView {
                LazyVStack(spacing: 4) {
                    if channels.isEmpty {
                        Text(request.isFollowing ? "You aren’t following any channels yet." : "No channels found")
                            .foregroundStyle(.secondary)
                    } else if request.isFollowing {
                        channelGroup("Live", channels.filter(\.isLive), useTiles: true)
                        channelGroup("Offline", channels.filter { !$0.isLive }, useTiles: false)
                    } else {
                        channelRows(channels)
                    }
                }
                .padding(8)
            }
            .refreshable { await loadChannels(for: request, foreground: false) }
        }
    }

    private func channelTiles(_ channels: [IosChannel]) -> some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 8, alignment: .top)], spacing: 12) {
            ForEach(channels, id: \.login) { channel in
                Button { selection = ChannelSelection(channel: channel) } label: {
                    ChannelTile(channel: channel)
                }
                .buttonStyle(.plain)
            }
        }
    }

    @ViewBuilder private func channelGroup(_ title: String, _ channels: [IosChannel], useTiles: Bool) -> some View {
        if !channels.isEmpty {
            Text(title).font(.caption.weight(.semibold))
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.vertical, 4)
                .accessibilityAddTraits(.isHeader)
            if useTiles { channelTiles(channels) }
            else { channelRows(channels) }
        }
    }

    private func channelRows(_ channels: [IosChannel]) -> some View {
        ForEach(channels, id: \.login) { channel in
            Button { selection = ChannelSelection(channel: channel) } label: {
                ChannelRow(channel: channel)
            }
            .buttonStyle(.plain)
        }
    }

    private func loadChannels(for requested: DirectoryRequest, foreground: Bool = true) async {
        if foreground { loading = true }
        error = nil
        let term = requested.query
        defer {
            if !Task.isCancelled && requested == request {
                shownFor = requested
                loading = false
            }
        }
        do {
            let results: [IosChannel]
            if !term.isEmpty {
                try await Task.sleep(nanoseconds: 300_000_000)
                results = try await account.viewer.searchChannels(query: term)
            } else {
                guard let session = try await account.currentSession() else { return }
                results = try await account.viewer.followedChannels(accessToken: session.accessToken, userId: session.userId)
            }
            guard !Task.isCancelled, requested == request else { return }
            channels = results
        } catch {
            guard !Task.isCancelled, requested == request else { return }
            self.error = requested.isFollowing
                ? "Couldn’t load your followed channels. Check your connection and try again."
                : "Couldn’t load channels. Check your connection and try again."
        }
    }

    private func validateSessionWhileActive() async {
        guard scenePhase == .active else { return }
        while !Task.isCancelled {
            do {
                _ = try await account.currentSession()
            } catch {
                Logger(subsystem: "PureTV", category: "TwitchAccount").notice("Session validation failed. A retry is scheduled.")
            }
            do { try await Task.sleep(nanoseconds: 60_000_000_000) }
            catch { return }
        }
    }
}

private struct DirectoryRequest: Equatable {
    let query: String
    let userId: String?
    let retry: Int

    var isFollowing: Bool { query.isEmpty }
}

private struct ChannelSelection: Identifiable {
    let channel: IosChannel
    var id: String { channel.login }
}

private struct ChannelTile: View {
    let channel: IosChannel

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            AsyncImage(url: URL(string: channel.artwork)) { image in
                image.resizable().scaledToFill()
            } placeholder: {
                Rectangle().fill(.quaternary)
            }
            .frame(minWidth: 0, maxWidth: .infinity)
            .aspectRatio(16 / 9, contentMode: .fit)
            .clipped()
            .clipShape(RoundedRectangle(cornerRadius: 6))
            .overlay(alignment: .topLeading) {
                Text("LIVE")
                    .font(.caption2.weight(.bold))
                    .padding(.horizontal, 4)
                    .padding(.vertical, 2)
                    .foregroundStyle(.white)
                    .background(Color(red: 0.75, green: 0.12, blue: 0.19), in: RoundedRectangle(cornerRadius: 4))
                    .padding(5)
            }
            Text(channel.name).font(.subheadline.weight(.semibold)).lineLimit(1)
            Text(channel.title.isEmpty ? channel.category : channel.title)
                .font(.caption).foregroundStyle(.secondary).lineLimit(1)
            if let count = channel.viewerCount {
                Text("\(count.intValue.formatted(.number.notation(.compactName))) viewers")
                    .font(.caption2).foregroundStyle(.secondary).lineLimit(1)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

private struct ChannelRow: View {
    let channel: IosChannel

    var body: some View {
        HStack(spacing: 8) {
            AsyncImage(url: URL(string: channel.artwork)) { image in
                image.resizable().scaledToFill()
            } placeholder: {
                Rectangle().fill(.quaternary)
            }
            .frame(width: 84, height: 48)
            .clipShape(RoundedRectangle(cornerRadius: 5))

            VStack(alignment: .leading, spacing: 2) {
                Text(channel.name).font(.subheadline.weight(.semibold))
                Text(channel.title.isEmpty ? channel.category : channel.title)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
            Spacer(minLength: 4)
            if channel.isLive {
                Text("LIVE")
                    .font(.caption2.weight(.bold))
                    .foregroundStyle(.red)
                    .padding(.horizontal, 4)
                    .padding(.vertical, 2)
                    .background(Color.red.opacity(0.13), in: RoundedRectangle(cornerRadius: 3))
            }
        }
        .padding(4)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

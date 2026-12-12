import OSLog
import PureTVCore
import SwiftUI

@main
struct PureTVTVApp: App {
    @AppStorage("tvDarkTheme") private var darkTheme = true

    var body: some Scene {
        WindowGroup {
            PremiumTVHome(darkTheme: $darkTheme)
                .preferredColorScheme(darkTheme ? .dark : .light)
                .tint(PremiumTVPalette.violet)
        }
    }
}

struct PremiumTVPalette {
    static let violet = Color(red: 0.569, green: 0.275, blue: 1)
    static let live = Color(red: 0.76, green: 0.13, blue: 0.20)
    let dark: Bool

    var background: Color { dark ? gray(0x07) : .white }
    var chrome: Color { gray(dark ? 0x10 : 0xF6) }
    var surface: Color { gray(dark ? 0x14 : 0xF2) }
    var raised: Color { gray(dark ? 0x1D : 0xE8) }
    var line: Color { gray(dark ? 0x2C : 0xD6) }
    var muted: Color { gray(dark ? 0xAA : 0x56) }

    private func gray(_ value: Int) -> Color {
        let v = Double(value) / 255
        return Color(red: v, green: v, blue: v)
    }
}

@MainActor
private struct PremiumTVHome: View {
    @Binding var darkTheme: Bool
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @FocusState private var focused: FocusTarget?
    @StateObject private var account = TwitchAccount()
    @State private var page: Page = .home
    @State private var query = ""
    @State private var directory: ChannelFeed = .loading
    @State private var followed: ChannelFeed = .loading
    @State private var directoryRevision = 0
    @State private var followingRevision = 0
    @State private var profileURL: URL?
    @State private var selection: Selection?
    @State private var panel: Panel?

    private enum Page: String, CaseIterable {
        case home = "Home", following = "Following", browse = "Browse"

        var symbol: String {
            switch self {
            case .home: return "house"
            case .following: return "heart"
            case .browse: return "square.grid.2x2"
            }
        }
    }

    private enum Panel: String, Identifiable {
        case settings, signIn
        var id: String { rawValue }
    }

    private enum FocusTarget: Hashable {
        case search, appearance, profile, featured
        case page(Page), shortcut(String), card(String)
    }

    private enum ChannelFeed {
        case loading, ready([IosChannel]), failed
    }

    private struct DirectoryRequest: Equatable {
        let term: String
        let revision: Int
    }

    private struct FollowingRequest: Equatable {
        let userId: String?
        let revision: Int
    }

    private struct Selection: Identifiable {
        let channel: IosChannel
        var id: String { channel.login }
    }

    private var palette: PremiumTVPalette { PremiumTVPalette(dark: darkTheme) }

    private var directoryRequest: DirectoryRequest {
        DirectoryRequest(term: query.trimmingCharacters(in: .whitespacesAndNewlines), revision: directoryRevision)
    }

    private var followingRequest: FollowingRequest {
        FollowingRequest(userId: account.session?.userId, revision: followingRevision)
    }

    private var liveFollows: [IosChannel] {
        if case .ready(let channels) = followed { return channels.filter(\.isLive) }
        return []
    }

    var body: some View {
        VStack(spacing: 0) {
            header
            Rectangle().fill(palette.line).frame(height: 1)
            HStack(spacing: 0) {
                sidebar
                Rectangle().fill(palette.line).frame(width: 1)
                ScrollView {
                    content
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 24)
                        .padding(.vertical, 18)
                }
                .focusSection()
            }
        }
        .background(palette.background.ignoresSafeArea())
        .task(id: directoryRequest) { await loadDirectory(directoryRequest) }
        .task(id: followingRequest) { await loadFollowing(followingRequest) }
        .task(id: account.session?.userId) { await loadAvatar(for: account.session?.userId) }
        .task(id: scenePhase) { await validateSessionWhileActive() }
        .sheet(item: $panel) { item in
            switch item {
            case .settings: settings
            case .signIn:
                TwitchSignInView(account: account) {
                    query = ""
                    panel = nil
                }
            }
        }
        .fullScreenCover(item: $selection) { item in
            ChannelPlayer(account: account, channel: item.channel)
                .preferredColorScheme(darkTheme ? .dark : .light)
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

    private var header: some View {
        ZStack {
            HStack(spacing: 12) {
                Image("LiveBadge")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 49, height: 49)
                    .accessibilityHidden(true)
                Text("Twitch Premium")
                    .font(.system(size: 27, weight: .bold))
                    .tracking(-0.4)
                Spacer()
                appearanceSwitch
                profileButton
            }

            HStack(spacing: 10) {
                Image(systemName: "magnifyingglass").foregroundStyle(palette.muted)
                TextField("Search channels", text: $query)
                    .textFieldStyle(.plain)
                    .focused($focused, equals: .search)
                    .focusEffectDisabled()
            }
            .font(.system(size: 22))
            .padding(.horizontal, 13)
            .frame(width: 460, height: 48)
            .background(palette.background, in: RoundedRectangle(cornerRadius: 7))
            .overlay {
                RoundedRectangle(cornerRadius: 7)
                    .strokeBorder(focused == .search ? PremiumTVPalette.violet : palette.line, lineWidth: 2)
                    .allowsHitTesting(false)
            }
        }
        .padding(.horizontal, 22)
        .frame(height: 72)
        .background(palette.chrome.ignoresSafeArea(edges: .top))
        .focusSection()
    }

    private var sidebar: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 5) {
                ForEach(Page.allCases, id: \.self) { item in
                    Button {
                        page = item
                        query = ""
                    } label: {
                        Label(item.rawValue, systemImage: item.symbol)
                            .font(.system(size: 23, weight: page == item ? .semibold : .regular))
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.horizontal, 12)
                            .frame(height: 48)
                            .background(page == item && directoryRequest.term.isEmpty ? palette.raised : .clear,
                                        in: RoundedRectangle(cornerRadius: 7))
                            .focusedOutline(focused == .page(item))
                    }
                    .buttonStyle(PremiumTVFocusButtonStyle())
                    .focused($focused, equals: .page(item))
                    .focusEffectDisabled()
                    .accessibilityAddTraits(page == item && directoryRequest.term.isEmpty ? .isSelected : [])
                }
                if !liveFollows.isEmpty {
                    Text("FOLLOWING · LIVE")
                        .font(.system(size: 16, weight: .semibold))
                        .tracking(0.7)
                        .foregroundStyle(palette.muted)
                        .padding(.top, 14)
                        .padding(.horizontal, 10)
                    ForEach(liveFollows.prefix(7), id: \.login) { channel in
                        Button { open(channel) } label: {
                            HStack(spacing: 9) {
                                circlePortrait(name: channel.name, url: imageURL(channel.avatarUrl), size: 31)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(channel.name).font(.system(size: 19, weight: .semibold)).lineLimit(1)
                                    if !channel.category.isEmpty {
                                        Text(channel.category).font(.system(size: 15))
                                            .foregroundStyle(palette.muted).lineLimit(1)
                                    }
                                }
                                Spacer(minLength: 0)
                                if let count = channel.viewerCount {
                                    Text(count.intValue.formatted(.number.notation(.compactName)))
                                        .font(.system(size: 16)).monospacedDigit()
                                        .foregroundStyle(palette.muted)
                                }
                            }
                            .padding(.horizontal, 8)
                            .frame(height: 50)
                            .background(focused == .shortcut(channel.login) ? palette.raised : .clear,
                                        in: RoundedRectangle(cornerRadius: 7))
                            .focusedOutline(focused == .shortcut(channel.login))
                        }
                        .buttonStyle(PremiumTVFocusButtonStyle())
                        .focused($focused, equals: .shortcut(channel.login))
                        .focusEffectDisabled()
                    }
                }
            }
            .padding(12)
        }
        .frame(width: 246)
        .background(palette.chrome)
        .focusSection()
    }

    private var appearanceSwitch: some View {
        Button {
            withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.16)) { darkTheme.toggle() }
        } label: {
            ZStack(alignment: darkTheme ? .trailing : .leading) {
                Capsule().fill(palette.background)
                Capsule().fill(PremiumTVPalette.violet).frame(width: 39, height: 32).padding(3)
                HStack(spacing: 0) {
                    Image(systemName: "sun.max").foregroundStyle(darkTheme ? palette.muted : .white)
                        .frame(maxWidth: .infinity)
                    Image(systemName: "moon").foregroundStyle(darkTheme ? .white : palette.muted)
                        .frame(maxWidth: .infinity)
                }
                .font(.system(size: 17, weight: .semibold))
            }
            .frame(width: 85, height: 38)
            .overlay { Capsule().strokeBorder(focused == .appearance ? PremiumTVPalette.violet : palette.line, lineWidth: 2) }
            .frame(height: 48)
        }
        .buttonStyle(PremiumTVFocusButtonStyle())
        .focused($focused, equals: .appearance)
        .focusEffectDisabled()
        .accessibilityLabel("Dark mode")
        .accessibilityValue(darkTheme ? "On" : "Off")
    }

    private var profileButton: some View {
        Button { panel = .settings } label: {
            circlePortrait(name: account.session?.login, url: profileURL, size: 45)
                .overlay {
                    Circle().strokeBorder(focused == .profile ? PremiumTVPalette.violet : palette.line, lineWidth: 2)
                }
                .frame(width: 50, height: 50)
        }
        .buttonStyle(PremiumTVFocusButtonStyle())
        .focused($focused, equals: .profile)
        .focusEffectDisabled()
        .accessibilityLabel("Profile and settings")
    }

    @ViewBuilder private var content: some View {
        let searching = !directoryRequest.term.isEmpty
        VStack(alignment: .leading, spacing: 16) {
            Text(searching ? "Search results" : page.rawValue)
                .font(.system(size: 34, weight: .semibold))
                .tracking(-0.4)
            if searching {
                showFeed(directory, noResults: "No channels found", retry: { directoryRevision += 1 }) { channels in
                    channelGrid(channels)
                }
            } else {
                switch page {
                case .home:
                    showFeed(directory, noResults: "No live channels found", retry: { directoryRevision += 1 }) { channels in
                        if let featured = channels.first {
                            featuredStream(featured)
                            if channels.count > 1 {
                                sectionHeading("Live Now")
                                channelGrid(Array(channels.dropFirst()))
                            }
                        }
                    }
                case .following:
                    if account.session == nil {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("Sign in to see the channels you follow.").foregroundStyle(palette.muted)
                            Button("Sign in to Twitch") { panel = .signIn }.controlSize(.small)
                        }
                    } else {
                        showFeed(followed, noResults: "No followed channels yet", retry: { followingRevision += 1 }) { channels in
                            let live = channels.filter(\.isLive)
                            let offline = channels.filter { !$0.isLive }
                            if !live.isEmpty {
                                sectionHeading("Live")
                                channelGrid(live)
                            }
                            if !offline.isEmpty {
                                sectionHeading("Offline")
                                channelGrid(offline)
                            }
                        }
                    }
                case .browse:
                    showFeed(directory, noResults: "No live channels found", retry: { directoryRevision += 1 }) { channels in
                        channelGrid(channels)
                    }
                }
            }
        }
    }

    @ViewBuilder private func showFeed<Content: View>(
        _ feed: ChannelFeed, noResults: String, retry: @escaping () -> Void,
        @ViewBuilder content: ([IosChannel]) -> Content
    ) -> some View {
        switch feed {
        case .loading: ProgressView().frame(height: 104)
        case .failed: Button("Couldn’t load channels. Try again", action: retry).controlSize(.small)
        case .ready(let channels):
            if channels.isEmpty { Text(noResults).foregroundStyle(palette.muted) }
            else { content(channels) }
        }
    }

    private func sectionHeading(_ title: String) -> some View {
        Text(title).font(.system(size: 24, weight: .semibold))
            .accessibilityAddTraits(.isHeader)
    }

    private func featuredStream(_ channel: IosChannel) -> some View {
        Button { open(channel) } label: {
            HStack(spacing: 0) {
                StreamArtwork(channel: channel, palette: palette)
                    .frame(maxWidth: .infinity)
                    .frame(height: 264)
                VStack(alignment: .leading, spacing: 11) {
                    Text(channel.name).font(.system(size: 34, weight: .bold)).lineLimit(1)
                    if !channel.title.isEmpty {
                        Text(channel.title).font(.system(size: 24, weight: .medium)).lineLimit(2)
                    }
                    Text(channel.category).font(.system(size: 20)).foregroundStyle(palette.muted).lineLimit(1)
                    Label("Watch live", systemImage: "play.fill")
                        .font(.system(size: 20, weight: .semibold))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 14)
                        .frame(height: 42)
                        .background(Color(red: 0.43, green: 0.14, blue: 0.77), in: RoundedRectangle(cornerRadius: 7))
                        .padding(.top, 3)
                }
                .padding(24)
                .frame(width: 445, alignment: .leading)
            }
            .background(palette.surface, in: RoundedRectangle(cornerRadius: 7))
            .clipShape(RoundedRectangle(cornerRadius: 7))
            .overlay { RoundedRectangle(cornerRadius: 7).strokeBorder(palette.line).allowsHitTesting(false) }
            .focusedOutline(focused == .featured)
        }
        .buttonStyle(PremiumTVFocusButtonStyle())
        .focused($focused, equals: .featured)
        .focusEffectDisabled()
        .accessibilityHint("Opens the live stream")
    }

    private func channelGrid(_ channels: [IosChannel]) -> some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 248), spacing: 16, alignment: .top)], spacing: 19) {
            ForEach(channels, id: \.login) { channel in
                Button { open(channel) } label: {
                    VStack(alignment: .leading, spacing: 5) {
                        Color.clear
                            .aspectRatio(16 / 9, contentMode: .fit)
                            .overlay { StreamArtwork(channel: channel, palette: palette) }
                            .clipShape(RoundedRectangle(cornerRadius: 7))
                            .overlay { RoundedRectangle(cornerRadius: 7).strokeBorder(palette.line).allowsHitTesting(false) }
                        Text(channel.name).font(.system(size: 22, weight: .semibold)).lineLimit(1)
                        if !channel.title.isEmpty || !channel.category.isEmpty {
                            Text(channel.title.isEmpty ? channel.category : channel.title)
                                .font(.system(size: 18)).foregroundStyle(palette.muted).lineLimit(1)
                        }
                    }
                    .padding(4)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .contentShape(Rectangle())
                    .focusedOutline(focused == .card(channel.login))
                    .accessibilityElement(children: .combine)
                }
                .buttonStyle(PremiumTVFocusButtonStyle())
                .focused($focused, equals: .card(channel.login))
                .focusEffectDisabled()
            }
        }
    }

    private var settings: some View {
        VStack(alignment: .leading, spacing: 18) {
            Text("Settings").font(.title2.weight(.semibold))
            HStack(spacing: 12) {
                circlePortrait(name: account.session?.login, url: profileURL, size: 54)
                Text(account.session.map { "@\($0.login)" } ?? "Signed out")
                    .font(.system(size: 24)).foregroundStyle(palette.muted)
            }
            if account.session != nil {
                Button("Refresh followed channels") {
                    followingRevision += 1
                    panel = nil
                }
                Button("Sign out", role: .destructive) {
                    do {
                        try account.signOut()
                        panel = nil
                    } catch { account.error = "Couldn’t sign out of Twitch. Please try again." }
                }
            } else {
                Button("Sign in to Twitch") { panel = .signIn }
            }
            Button("Done") { panel = nil }
        }
        .controlSize(.small)
        .padding(40)
        .frame(minWidth: 520, alignment: .leading)
        .background(palette.chrome)
        .onExitCommand { panel = nil }
    }

    private func circlePortrait(name: String?, url: URL?, size: CGFloat) -> some View {
        ZStack {
            Circle().fill(palette.raised)
            if let url {
                AsyncImage(url: url) { image in
                    image.resizable().scaledToFill()
                } placeholder: {
                    portraitInitial(name)
                }
            } else {
                portraitInitial(name)
            }
        }
        .frame(width: size, height: size)
        .clipShape(Circle())
        .accessibilityHidden(true)
    }

    private func portraitInitial(_ name: String?) -> some View {
        Group {
            if let initial = name?.first { Text(String(initial).uppercased()) }
            else { Image(systemName: "person") }
        }
        .font(.system(size: 19, weight: .semibold))
        .foregroundStyle(palette.muted)
    }

    private func open(_ channel: IosChannel) {
        selection = Selection(channel: channel)
    }

    private func loadDirectory(_ request: DirectoryRequest) async {
        directory = .loading
        do {
            let channels: [IosChannel]
            if request.term.isEmpty {
                channels = try await account.viewer.topChannels()
            } else {
                try await Task.sleep(nanoseconds: 300_000_000)
                channels = try await account.viewer.searchChannels(query: request.term)
            }
            if !Task.isCancelled && request == directoryRequest { directory = .ready(channels) }
        } catch {
            if !Task.isCancelled && request == directoryRequest { directory = .failed }
        }
    }

    private func loadFollowing(_ request: FollowingRequest) async {
        if request.userId == nil {
            followed = .ready([])
            return
        }
        followed = .loading
        do {
            guard let session = try await account.currentSession(), session.userId == request.userId else { return }
            let channels = try await account.viewer.followedChannels(accessToken: session.accessToken, userId: session.userId)
            if !Task.isCancelled && request == followingRequest { followed = .ready(channels) }
        } catch {
            if !Task.isCancelled && request == followingRequest { followed = .failed }
        }
    }

    private func loadAvatar(for userId: String?) async {
        profileURL = nil
        guard let userId else { return }
        do {
            guard let session = try await account.currentSession(), session.userId == userId else { return }
            let avatar = try await account.viewer.profileImage(accessToken: session.accessToken, userId: userId)
            if !Task.isCancelled && account.session?.userId == userId { profileURL = imageURL(avatar) }
        } catch {
            if !Task.isCancelled {
                Logger(subsystem: "TwitchPremium", category: "Profile").notice("Couldn’t load the Twitch profile picture.")
            }
        }
    }

    private func imageURL(_ value: String?) -> URL? {
        guard let value, let url = URL(string: value), url.scheme == "https" else { return nil }
        return url
    }

    private func validateSessionWhileActive() async {
        guard scenePhase == .active else { return }
        while !Task.isCancelled {
            do { _ = try await account.currentSession() }
            catch {
                Logger(subsystem: "TwitchPremium", category: "Account").notice("Session validation failed. A retry is scheduled.")
            }
            do { try await Task.sleep(nanoseconds: 60_000_000_000) }
            catch { return }
        }
    }
}

private struct StreamArtwork: View {
    let channel: IosChannel
    let palette: PremiumTVPalette

    var body: some View {
        Rectangle()
            .fill(palette.raised)
            .overlay {
                AsyncImage(url: URL(string: channel.artwork)) { image in
                    image.resizable().scaledToFill()
                } placeholder: {
                    Image(systemName: channel.isLive ? "play.rectangle" : "person.crop.circle")
                        .font(.system(size: 30))
                        .foregroundStyle(palette.muted)
                }
            }
            .clipped()
            .overlay(alignment: .topLeading) {
                if channel.isLive {
                    Text("LIVE")
                        .font(.system(size: 15, weight: .bold, design: .monospaced))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 3)
                        .background(PremiumTVPalette.live, in: RoundedRectangle(cornerRadius: 4))
                        .padding(8)
                }
            }
            .overlay(alignment: .bottomTrailing) {
                if let count = channel.viewerCount {
                    Text("\(count.intValue.formatted(.number.notation(.compactName))) viewers")
                        .font(.system(size: 14, weight: .medium))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 3)
                        .background(.black.opacity(0.85), in: RoundedRectangle(cornerRadius: 4))
                        .padding(7)
                }
            }
            .accessibilityHidden(true)
    }
}

private struct PremiumTVFocusButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .opacity(configuration.isPressed ? 0.8 : 1)
    }
}

private extension View {
    func focusedOutline(_ active: Bool) -> some View {
        overlay {
            RoundedRectangle(cornerRadius: 7)
                .strokeBorder(active ? PremiumTVPalette.violet : .clear, lineWidth: 2)
                .allowsHitTesting(false)
        }
    }
}

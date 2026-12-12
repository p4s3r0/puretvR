import PureTVCore
import SwiftUI
#if os(iOS)
import UIKit
#endif

@MainActor
struct TwitchSignInView: View {
    @Environment(\.dismiss) private var dismiss
    @ObservedObject var account: TwitchAccount
    let onSignedIn: () -> Void
    @State private var userCode: String?
    @State private var failed = false
    @State private var attempt = 0
#if os(iOS)
    @State private var copied = false
#endif

    var body: some View {
        NavigationStack {
            VStack(spacing: 10) {
                if failed {
                    Text("Couldn’t complete Twitch sign-in. Please try again.")
                        .multilineTextAlignment(.center)
                    Button("Try again") { attempt += 1 }
                } else if let userCode {
                    Text("Enter this code on Twitch")
#if os(tvOS)
                    Text(userCode).font(.title2.monospaced().weight(.semibold))
                    Text("Open twitch.tv/activate on your phone or computer.")
                        .foregroundStyle(.secondary)
#else
                    Text(userCode).font(.title2.monospaced().weight(.semibold))
                        .textSelection(.enabled)
                    HStack(spacing: 14) {
                        Button(copied ? "Copied" : "Copy code") {
                            UIPasteboard.general.string = userCode
                            copied = true
                        }
                        Link("Open Twitch", destination: URL(string: account.viewer.activationUrl)!)
                    }
                    Text("Return here after authorizing PureTV.")
                        .font(.caption).foregroundStyle(.secondary)
#endif
                } else {
                    ProgressView("Preparing Twitch sign-in")
                }
            }
            .padding(16)
            .navigationTitle("Sign in to Twitch")
#if os(iOS)
            .navigationBarTitleDisplayMode(.inline)
#endif
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
            }
            .task(id: attempt) { await authorize() }
        }
    }

    private func authorize() async {
        userCode = nil
        failed = false
#if os(iOS)
        copied = false
#endif
        do {
            let device = try await account.viewer.requestAuthorization()
            guard !device.userCode.isEmpty, device.expiresInSeconds > 0 else {
                failed = true
                return
            }
            try Task.checkCancellation()
            userCode = device.userCode
            let expiresAt = ProcessInfo.processInfo.systemUptime + Double(device.expiresInSeconds)
            var interval = max(1, Double(device.intervalSeconds))
            while ProcessInfo.processInfo.systemUptime + interval < expiresAt {
                try await Task.sleep(nanoseconds: UInt64(interval * 1_000_000_000))
                let result = try await account.viewer.pollAuthorization(deviceCode: device.deviceCode)
                try Task.checkCancellation()
                if let success = result as? DevicePollResultSuccess {
                    try await account.signIn(with: success.token)
                    onSignedIn()
                    return
                }
                if result is DevicePollResultExpired { break }
                if result is DevicePollResultSlowDown { interval += 5 }
            }
            failed = true
        } catch {
            if !Task.isCancelled { failed = true }
        }
    }
}

# PureTV Restyled

This is a fork of [PureTV by dhawal-ss](https://github.com/dhawal-ss/puretv) with a redesigned desktop interface. It adds a compact stream grid, a darker palette, a light/dark switch, smaller player and chat controls, and subtle rounded corners.

## macOS and iOS

- **macOS** runs on Apple Silicon Macs. The desktop app includes the compact layout, dark and light themes, and stream playback with chat.
- **iOS** runs on iPhone with Twitch sign-in, followed channels, channel search, fullscreen live playback, and live chat. Sign the IPA before sideloading it.

## Desktop redesign

The screenshots below show the redesigned app running on macOS.

### Home in dark mode

![PureTV Restyled home screen in dark mode, with a live-channel grid and compact sidebar](docs/images/restyled-home-dark.jpg)

### Home in light mode

![PureTV Restyled home screen in light mode, with the same compact layout](docs/images/restyled-home-light.jpg)

### Stream and chat

![PureTV Restyled stream view with compact playback controls and chat alongside the video](docs/images/restyled-player.jpg)

### Browse categories

![PureTV Restyled Browse screen with a dense grid of Twitch categories and viewer counts](docs/images/restyled-browse.jpg)

### Appearance and playback settings

![PureTV Restyled Settings screen showing corner styles, stream quality, and audio controls](docs/images/restyled-appearance.jpg)

## What you get

|  | |
|---|---|
| **No ads** | Mid-rolls are stripped from the stream on your device. A small pill on the player tells you it is working. |
| **Desktop appearance** | Switch between dark and light from the header. Adjust corner rounding in **Profile → Settings → Appearance**. |
| **Your follows, front and centre** | Live channels first, offline below, on every platform. |
| **Chat beside the stream** | With emotes, on desktop, phone and TV. |
| **NVIDIA RTX Video on Windows** | With an RTX card, Super Resolution sharpens streams shown bigger than they were sent, and RTX HDR turns them into HDR on a display with Windows HDR on. Both are switches in Settings and the player menu. |
| **Upstream release checks** | The inherited updater checks for PureTV releases on launch. |
| **Nothing phones home** | Sign-in goes straight to Twitch. Your session stays encrypted on your device. |

## Build it yourself

Kotlin Multiplatform. A shared `core` module holds the API client, sign-in, ad-block engine and chat; each app builds its own UI on top. The desktop app (Windows, macOS, Linux; the module is still called `app-windows`) uses Compose Multiplatform with VLC, Android and Android TV use Jetpack Compose with ExoPlayer. The iOS and Apple TV targets use SwiftUI and AVPlayer.

```bash
./gradlew :app-windows:run          # desktop, needs JDK 17 and VLC
./gradlew :app-android:assembleDebug
./gradlew :app-tv:assembleDebug
```

Full setup, signing and release instructions live in **[docs/DEVELOPING.md](docs/DEVELOPING.md)**.

The ad-block engine is a Kotlin port of [pixeltris/TwitchAdSolutions](https://github.com/pixeltris/TwitchAdSolutions) (`vaft`). The upstream version and hash it tracks are pinned in **[docs/ADBLOCK-REFERENCE.md](docs/ADBLOCK-REFERENCE.md)**; no third-party script is vendored, bundled or executed by any build.

<br>

## Support PureTV

PureTV is built by one person, in spare time, and it will stay free: no ads, no
accounts, no tracking. If it's earned a spot on your screen and you'd like to
say thanks, a tip on Ko-fi goes straight into keeping it going.

[![ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)](https://ko-fi.com/H2N72BO3IY)

Not in a position to tip? Starring the repo, reporting bugs and sharing ideas
helps just as much.

<br>

## License

PureTV is free software under the **GNU General Public License v3.0**, see [LICENSE](LICENSE).

You can use, study, share and change it. If you share a changed version, it has to stay open under the same license, with its source available. Versions up to Android 1.5.1, Android TV 1.5.1 and desktop 1.17.3 were released under MIT, and those copies stay MIT.

The desktop player's optional upscaling shaders in `app-windows/shaders/` come from Anime4K (MIT and Unlicense) and AMD FidelityFX CAS (MIT), and keep their own license headers.

Copyright (C) 2026 dhawal-ss. Issues and pull requests are very welcome.

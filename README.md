# PureTV Restyled

This is a fork of [PureTV by dhawal-ss](https://github.com/dhawal-ss/puretv) with a redesigned desktop interface. It adds a compact stream grid, a darker palette, a light/dark switch, smaller player and chat controls, and subtle rounded corners.

## Desktop redesign

### Home in dark mode

![PureTV Restyled home screen in dark mode, with a live-channel grid and compact sidebar](docs/images/restyled-home-dark.jpg)

### Home in light mode

![PureTV Restyled home screen in light mode, with the same compact layout](docs/images/restyled-home-light.jpg)

### Stream and chat

![PureTV Restyled stream view with compact playback controls and chat alongside the video](docs/images/restyled-player.jpg)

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

## Upstream downloads

These links go to releases from the original PureTV project. See [Build it yourself](#build-it-yourself) to run this fork from source.

<details>
<summary><b>Windows</b></summary>

<br>

1. [Download the installer](https://github.com/dhawal-ss/puretv/releases/latest) and open it.
2. If Windows shows a blue "Windows protected your PC" screen, click **More info**, then **Run anyway**. That only appears because the app is not code-signed yet.
3. Open PureTV and sign in.

Everything it needs, including the video engine, is in the installer.

</details>

<details>
<summary><b>macOS (Apple Silicon)</b></summary>

<br>

1. [Download the `.dmg`](https://github.com/dhawal-ss/puretv/releases/latest) (`PureTV-for-Twitch-<version>-macos-arm64.dmg`), open it and drag **PureTV for Twitch** into **Applications**.
2. The app is not notarized by Apple yet, so the first time you open it macOS refuses. Go to **System Settings, Privacy & Security**, scroll down and click **Open Anyway**.
3. Open PureTV and sign in.

VLC is inside the app. Intel Macs are not supported yet. New versions are announced in the app; installing one is the same drag into Applications.

</details>

<details>
<summary><b>Linux (Ubuntu, Debian, Mint, Pop!_OS)</b></summary>

<br>

Needs Ubuntu 22.04, Debian 12 or newer, on a 64-bit PC.

1. [Download the `.deb`](https://github.com/dhawal-ss/puretv/releases/latest) (`puretv-for-twitch_<version>_amd64.deb`).
2. Install it with `sudo apt install ./puretv-for-twitch_*_amd64.deb`. That also installs VLC, which PureTV plays through.
3. Open **PureTV for Twitch** from your applications menu and sign in.

Go-live alerts need a system tray. GNOME has none unless you add the AppIndicator extension; KDE, Cinnamon and Xfce have one. New versions are announced in the app.

</details>

<details>
<summary><b>Android</b></summary>

<br>

Sideloaded, not on the Play Store. Needs Android 8.0 or newer.

1. [Download the APK](https://github.com/dhawal-ss/puretv/releases/download/android-latest/PureTV-for-Twitch-Android.apk) on your phone and open it.
2. Android will ask to allow installs from your browser the first time. Turn it on, then tap **Install**.
3. Open PureTV, tap **Copy code**, then go to **twitch.tv/activate** and paste it.

You also get Picture-in-Picture and a fill-to-edge fullscreen that uses the whole display including the camera cutout. Double-tap the video to toggle it.

</details>

<details>
<summary><b>Android TV and Fire TV</b></summary>

<br>

A separate build with a 10-foot layout you drive entirely with the remote. It installs through the free **Downloader** app by AFTVnews.

1. Install **Downloader** on your TV, from the Amazon Appstore or Google Play, and open it.
2. First time only, your TV has to allow installs from Downloader. Fire TV prompts you. On Google TV it is under *Settings, Apps, Security & restrictions, Unknown sources*.
3. Rather than pecking out a long URL with the remote, get a short code: on your phone open **[aftv.news](https://aftv.news)**, paste the link below, and it gives you a 6 or 7 digit code. Type that into Downloader and press Go.

   ```
   https://github.com/dhawal-ss/puretv/releases/download/tv-latest/PureTV-FireTV-AndroidTV.apk
   ```

   The link is permanent, so one code keeps working for every future release.
4. Choose **Install**, then open PureTV and sign in: scan the QR with your phone, or go to **twitch.tv/activate** and type the big code on screen.

**Remote controls:** D-pad to move, Select to open, Back to go back. On a stream, Left or Right shows chat, Play/Pause pauses, and Fast-Forward or Rewind changes quality.

</details>

<br>

> [!NOTE]
> The Android and TV builds are signed with a development key, so your device will call them apps from an "unknown source". That is just how sideloading works.

<br>

## Build it yourself

Kotlin Multiplatform. A shared `core` module holds the API client, sign-in, ad-block engine and chat; each app builds its own UI on top. The desktop app (Windows, macOS, Linux; the module is still called `app-windows`) uses Compose Multiplatform with VLC, Android and TV use Jetpack Compose with ExoPlayer.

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

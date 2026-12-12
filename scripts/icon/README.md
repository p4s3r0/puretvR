# The PureTV icon

`desktop-live.svg` is the Free Twitch LIVE badge used for desktop app icons.
`brand.py` holds the phone, TV, and README mark: a "P" whose bowl is a play
button, with a small "tv" under it, on a violet circle. `puretv-icon.svg` is the full
icon at 1024 px, for reference and for anywhere else it's needed (store pages, the site).

- `python3 android.py` writes the phone and TV launcher layers (foreground, background,
  monochrome) and the notification icon as vector drawables.
- `python3 readme.py` writes the banner at the top of the repo README.
- `python3 desktop_and_tv.py --desktop-only` regenerates the desktop launcher,
  installer, window, and tray icons. It uses ImageMagick 7 and macOS's `iconutil`.
- Run `python3 desktop_and_tv.py` to also redraw the Android TV banner using Chrome.

The in-app wordmarks use path data from `core/.../brand/PureTvMark.kt`; keep it
in step with `brand.py`.

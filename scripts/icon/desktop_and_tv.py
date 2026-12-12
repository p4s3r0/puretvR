"""Renders the desktop icons (.ico, .icns, .png, window and tray PNGs) and the
Android TV banner. Desktop icons use the LIVE badge SVG. The TV banner uses
brand.py and headless Chrome. Rendering needs ImageMagick 7 and, for the .icns,
macOS's iconutil."""
import pathlib, shutil, subprocess, sys, tempfile
from brand import *

BANNER_FONT = 124
BANNER_GAP = 6
BANNER_OVERSHOOT = 0.045

ROOT = pathlib.Path(__file__).resolve().parents[2]
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
FONT = ROOT / "app-windows/src/main/resources/fonts/PureTvSansDisplay-ExtraBold.ttf"
work = pathlib.Path(tempfile.mkdtemp())

def shoot(html: str, out: pathlib.Path, w: int, h: int):
    page = work / (out.stem + ".html"); page.write_text(html)
    subprocess.run([CHROME, "--headless=old", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
                    "--allow-file-access-from-files", "--virtual-time-budget=4000", "--default-background-color=00000000",
                    f"--window-size={w},{h}", f"--screenshot={out}", page.as_uri()], check=True, capture_output=True)

def resize(src, size, dst):
    subprocess.run(["magick", "-background", "none", str(src), "-filter", "Lanczos",
                    "-resize", f"{size}x{size}", "-strip", f"PNG32:{dst}"], check=True)

desktop_icon = pathlib.Path(__file__).with_name("desktop-live.svg")
res = ROOT / "app-windows/src/main/resources"
pack = ROOT / "app-windows/packaging"
sizes = []
for s in (16, 20, 24, 32, 40, 48, 64, 128, 256):
    p = work / f"ico{s}.png"
    resize(desktop_icon, s, p)
    sizes.append(str(p))
subprocess.run(["magick", *sizes, str(res / "icon.ico")], check=True)
resize(desktop_icon, 256, res / "app-icon.png")
resize(desktop_icon, 64, res / "tray-icon.png")
resize(desktop_icon, 512, pack / "icon.png")
iconset = work / "PureTV.iconset"
iconset.mkdir()
for s in (16, 32, 128, 256, 512):
    resize(desktop_icon, s, iconset / f"icon_{s}x{s}.png")
    resize(desktop_icon, s * 2, iconset / f"icon_{s}x{s}@2x.png")
if shutil.which("iconutil"):
    subprocess.run(["iconutil", "-c", "icns", str(iconset), "-o", str(pack / "icon.icns")], check=True)
else:
    print("iconutil not found (not macOS): icon.icns left as it was", file=sys.stderr)

if sys.argv[1:] == ["--desktop-only"]:
    shutil.rmtree(work)
    sys.exit(0)

# Android TV banner, 640x360 for xxxhdpi and 320x180 for xhdpi: the P mark standing in
# for the first letter of the wordmark, so it reads "PureTV". The mark is sized to the
# font's capital height (measured in the page once the font loads), plus overshoot,
# and sits on the text's baseline.
x0, y0, x1, y1 = P_ONLY_BOX
glyph = (f'<svg id="p" viewBox="{x0} {y0} {x1-x0} {y1-y0}" height="80">'
         f'<path fill="#fff" fill-rule="evenodd" d="{P_BODY}"/></svg>')
banner = work / "banner.png"
shoot(f'''<html><head><style>
@font-face{{font-family:PTV;src:url("{FONT.as_uri()}")}}
html,body{{margin:0;width:640px;height:360px;overflow:hidden}}
.b{{width:640px;height:360px;display:flex;align-items:center;justify-content:center;
 background:radial-gradient(circle at 30% 8%,rgba(255,255,255,.26),rgba(255,255,255,0) 62%),linear-gradient(#A472FF,#7B3FF2 55%,#5420C9)}}
.w{{display:flex;align-items:baseline;filter:drop-shadow(0 7px 10px rgba(42,10,107,.45));margin-top:10px}}
.t{{font-family:PTV;font-size:{BANNER_FONT}px;color:#fff;letter-spacing:-2px;line-height:1}}
#p{{margin-right:{BANNER_GAP}px}}
</style></head><body><div class="b"><div class="w">{glyph}<div class="t">ureTV</div></div></div>
<script>document.fonts.load("{BANNER_FONT}px PTV").then(() => {{
  const c = document.createElement("canvas").getContext("2d"); c.font = "{BANNER_FONT}px PTV";
  // Round shapes look smaller than flat ones at the same height, so the P overshoots
  // the capital height a little, above and below, the way round letters do in type.
  const cap = c.measureText("T").actualBoundingBoxAscent, p = document.getElementById("p");
  p.setAttribute("height", cap * (1 + 2 * {BANNER_OVERSHOOT}));
  p.style.transform = `translateY(${{cap * {BANNER_OVERSHOOT}}}px)`;
}});</script></body></html>''', banner, 640, 360)
tvres = ROOT / "app-tv/src/main/res"
subprocess.run(["magick", str(banner), "-strip", f"PNG32:{tvres / 'drawable-xxxhdpi/banner.png'}"], check=True)
subprocess.run(["magick", str(banner), "-filter", "Lanczos", "-resize", "320x180", "-strip", f"PNG32:{tvres / 'drawable-xhdpi/banner.png'}"], check=True)
shutil.rmtree(work)
print("desktop icons and TV banner written")

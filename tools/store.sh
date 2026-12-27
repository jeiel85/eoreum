#!/bin/bash
# Makes the pictures of the store page in store/: tools/store.sh   (after ./gradlew :desktop:path)
# The screens are taken from the game itself, played by its own hand at 1080x1920, each under a line of words on painted sky; the wide picture and the icon are the painted ones.
cd "$(dirname "$0")/../assets" || exit 1
java="${JAVA_HOME:+$JAVA_HOME/bin/}java"; cp="$(cat ../desktop/build/classpath.txt)"; raw=../build/store; rm -rf ../build/store; mkdir -p $raw/fall $raw/aim $raw/pages; export SIZE=1080x1920
"$java" -Xmx900m -cp "$cp" com.jeiel85.eoreum.DesktopKt film $raw/fall 9 2.6 4.2 0.1 5 || exit 1
"$java" -Xmx900m -cp "$cp" com.jeiel85.eoreum.DesktopKt film $raw/aim 7 0.7 0.9 0.1 8 || exit 1
"$java" -Xmx900m -cp "$cp" com.jeiel85.eoreum.DesktopKt pages $raw/pages || exit 1
python - <<'PY'
from pathlib import Path
import glob
from PIL import Image, ImageDraw, ImageFilter, ImageFont
raw = Path("../build/store"); to = Path("../store"); font = "fonts/title.ttf"
sky = Image.open("../art/new/wide.png").convert("RGB").crop((60, 250, 400, 680)).resize((1080, 1366), Image.LANCZOS).filter(ImageFilter.GaussianBlur(1))
def page(shot, s):
    """The words on painted sky, and below them the screen as a print, its lower edge running off the page."""
    im = Image.new("RGB", (1080, 1920)); im.paste(sky, (0, 0)); im.paste(sky.transpose(Image.Transpose.FLIP_TOP_BOTTOM), (0, 1366))
    f = ImageFont.truetype(font, 92); box = f.getbbox(s); assert f.getlength(s) < 980, s; ImageDraw.Draw(im).text(((1080 - f.getlength(s)) / 2, 150 - (box[1] + box[3]) / 2), s, (14, 59, 67), f)
    w, h = 940, 1671; m = Image.new("L", (w, h), 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, w - 1, h - 1), 46, fill=255)
    shade = Image.new("L", im.size, 0); shade.paste(m.point(lambda v: v * 90 // 255), (82, 302)); im.paste((120, 60, 20), (0, 0), shade.filter(ImageFilter.GaussianBlur(14))); im.paste(shot.resize((w, h), Image.LANCZOS), (70, 285), m); return im
fall = sorted(glob.glob(str(raw / "fall/*.png")))
shots = [(glob.glob(str(raw / "aim/*.png"))[0], "약한 목을 겨누세요"), (fall[6], "끊으면 통째로 무너져요"), (fall[11], "크게 무너질수록 큰 점수"), (glob.glob(str(raw / "pages/*cards*.png"))[0], "카드로 점점 강하게"), (glob.glob(str(raw / "pages/*museum*.png"))[0], "얼음 속 유물 18개")]
(to / "screenshots/ko").mkdir(parents=True, exist_ok=True)
for n, (p, s) in enumerate(shots, 1): im = Image.open(p).convert("RGB"); assert im.size == (1080, 1920); page(im, s).save(to / f"screenshots/ko/{n}.png", optimize=True)
wide = Image.open("../art/new/wide.png").convert("RGB"); h = round(wide.height * 1024 / wide.width); wide = wide.resize((1024, h), Image.LANCZOS); cut = 58; wide = wide.crop((0, cut, 1024, cut + 500)); logo = Image.open("gfx/logo.png"); logo.thumbnail((400, 262)); wide.paste(logo, (54, 26), logo); wide.save(to / "feature-ko.png", optimize=True)
Image.open("../art/new/icon.png").convert("RGB").resize((512, 512), Image.LANCZOS).save(to / "icon-512.png", optimize=True)
s = Image.new("RGB", (5 * 364 + 4, 644 + 250), (30, 30, 30))
for n in range(1, 6): s.paste(Image.open(to / f"screenshots/ko/{n}.png").resize((360, 640), Image.LANCZOS), (4 + (n - 1) * 364, 0))
s.paste(wide.resize((512, 250)), (4, 644)); s.paste(Image.open(to / "icon-512.png").resize((240, 240)), (560, 648)); s.save(raw / "sheet.jpg", quality=88)
PY

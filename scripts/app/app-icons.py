#!/usr/bin/env python3
"""Makes the alternate app icons by recolouring the app icon: `python3 scripts/app/app-icons.py` (needs Pillow and numpy).

The artwork has two coloured parts: the gold glow and trims, and the blue smoke and stone around them. Each theme gives both a new
hue (and how much colour they keep), with the light and shade left as they are.
"""
import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "apps/wfhub-ios/WFHub/Assets.xcassets"
RES = ROOT / "apps/wfhub-android/app/src/main/res"

# name: (gold hue, gold saturation factor, background hue, background saturation factor, background brightness factor)
THEMES = {
    "Tau": (4, 1.1, 8, 0.9, 0.85),
    "Corpus": (188, 1.0, 205, 1.05, 1.05),
    "Infested": (90, 1.0, 120, 0.75, 0.85),
    "Void": (265, 0.85, 258, 0.85, 1.0),
    "Stalker": (145, 0.75, 210, 0.12, 0.7),
}


def smooth(x, low, high):
    t = np.clip((x - low) / (high - low), 0, 1)
    return t * t * (3 - 2 * t)


def recolor(image, theme):
    gold_hue, gold_sat, back_hue, back_sat, back_value = THEMES[theme]
    alpha = image.getchannel("A") if "A" in image.getbands() else None
    h, s, v = (np.asarray(c, dtype=np.float32) for c in image.convert("RGB").convert("HSV").split())
    h, s, v = h * 360 / 255, s / 255, v / 255

    # Warm pixels are the gold, cool ones the smoke and the stone. Greys have too little colour for the change to show.
    warm = smooth(h, 5, 18) * (1 - smooth(h, 65, 95))
    cool = smooth(h, 130, 165) * (1 - smooth(h, 250, 285))

    def channels(hue, sat, value):
        hsv = np.stack([np.full_like(h, hue * 255 / 360), np.clip(sat, 0, 1) * 255, np.clip(value, 0, 1) * 255], axis=-1)
        return np.asarray(Image.frombytes("HSV", image.size, hsv.round().astype(np.uint8).tobytes()).convert("RGB"), dtype=np.float32)

    original = np.asarray(image.convert("RGB"), dtype=np.float32)
    gold = channels(gold_hue, s * gold_sat, v)
    back = channels(back_hue, s * back_sat, v * back_value)
    mixed = original + (gold - original) * warm[..., None] + (back - original) * cool[..., None]
    result = Image.fromarray(np.clip(mixed, 0, 255).round().astype(np.uint8))
    if alpha is not None:
        result.putalpha(alpha)
    return result


def write_json(path, value):
    path.write_text(json.dumps(value, indent=2) + "\n")


def main():
    info = {"author": "xcode", "version": 1}
    ios_source = Image.open(ASSETS / "AppIcon.appiconset/icon-v2.png")
    android_source = Image.open(RES / "drawable-nodpi/ic_launcher_foreground.png").convert("RGBA")

    def preview(name, icon):
        folder = ASSETS / f"IconPreview-{name}.imageset"
        folder.mkdir(exist_ok=True)
        icon.resize((192, 192), Image.LANCZOS).save(folder / "preview.png", optimize=True)
        write_json(folder / "Contents.json", {"images": [{"filename": "preview.png", "idiom": "universal"}], "info": info})

    preview("Default", ios_source.convert("RGB"))
    for theme in THEMES:
        icon = recolor(ios_source, theme)
        folder = ASSETS / f"AppIcon-{theme}.appiconset"
        folder.mkdir(exist_ok=True)
        icon.save(folder / "icon.png", optimize=True)
        write_json(folder / "Contents.json", {
            "images": [{"filename": "icon.png", "idiom": "universal", "platform": "ios", "size": "1024x1024"}], "info": info})
        preview(theme, icon)

        lower = theme.lower()
        foreground = recolor(android_source, theme)
        foreground.save(RES / f"drawable-nodpi/ic_launcher_foreground_{lower}.png", optimize=True)
        # The background colour of the adaptive icon: the edge of the artwork, so the mask blends with it.
        pixels = np.asarray(foreground)
        rows, cols = np.nonzero(pixels[..., 3] == 255)
        art = pixels[rows.min():rows.max() + 1, cols.min():cols.max() + 1, :3]
        edge = np.concatenate([art[0], art[-1], art[:, 0], art[:, -1]])
        red, green, blue = np.median(edge, axis=0).round().astype(int)
        (RES / f"mipmap-anydpi-v26/ic_launcher_{lower}.xml").write_text(f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Made by scripts/app/app-icons.py. -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
  <background android:drawable="@color/ic_launcher_background_{lower}" />
  <foreground android:drawable="@drawable/ic_launcher_foreground_{lower}" />
</adaptive-icon>
""")
        colors.append(f'  <color name="ic_launcher_background_{lower}">#{red:02X}{green:02X}{blue:02X}</color>')

    (RES / "values/app_icon_colors.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<!-- Made by scripts/app/app-icons.py. -->\n<resources>\n' + "\n".join(colors) + "\n</resources>\n")


colors = []

if __name__ == "__main__":
    main()

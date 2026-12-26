"""Update Daylens marks in the existing screenshots at their current positions.

Run after generating the Android logo assets. New screenshots may need new positions.
"""

from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "landing-page" / "assets"
LOGO = ROOT / "android/app/src/main/res/drawable-nodpi/daylens_logo.png"
BACKGROUND = (250, 248, 243)


def app_icon(logo, size):
    n = size * 4
    canvas = Image.new("RGBA", (n, n), (248, 244, 235, 255))
    mask = Image.new("L", (n, n))
    ImageDraw.Draw(mask).ellipse((0, 0, n - 1, n - 1), fill=255)
    mark = logo.resize((round(n * .91), round(n * .91)), Image.Resampling.LANCZOS)
    canvas.alpha_composite(mark, ((n - mark.width) // 2, (n - mark.height) // 2))
    canvas.putalpha(mask)
    return canvas.resize((size, size), Image.Resampling.LANCZOS)


def place_icon(image, logo, x, y, size, bottom=None):
    patch = Image.new("RGBA", (size, size), BACKGROUND + (255,))
    patch.alpha_composite(app_icon(logo, size))
    if bottom is not None:
        patch = patch.crop((0, 0, size, bottom - y))
    image.paste(patch.convert("RGB"), (x, y))


def main():
    logo = Image.open(LOGO).convert("RGBA")
    for name in ("today", "app-usage", "app-details"):
        path = ASSETS / f"daylens-{name}.webp"
        with Image.open(path) as source:
            image = source.convert("RGB")
        if name == "today":
            ImageDraw.Draw(image).rectangle((43, 133, 136, 226), fill=BACKGROUND)
            mark = logo.resize((84, 84), Image.Resampling.LANCZOS)
            image.paste(mark, (48, 138), mark)
            place_icon(image, logo, 112, 2037, 96, bottom=2073)
        elif name == "app-usage":
            place_icon(image, logo, 63, 892, 98)
        else:
            place_icon(image, logo, 164, 142, 76)
        image.save(path, lossless=True, method=6)


if __name__ == "__main__":
    main()

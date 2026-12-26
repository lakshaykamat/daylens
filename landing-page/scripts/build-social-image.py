"""Rebuild the social preview with Pillow: python scripts/build-social-image.py."""

from pathlib import Path
from PIL import Image, ImageDraw, ImageFont


ASSETS = Path(__file__).resolve().parent.parent / "assets"
SCALE = 2
SIZE = (1200, 630)


def font(size, bold=False):
    names = (
        ["C:/Windows/Fonts/segoeuib.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"]
        if bold else
        ["C:/Windows/Fonts/segoeui.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"]
    )
    for name in names:
        if Path(name).exists():
            return ImageFont.truetype(name, size * SCALE)
    raise FileNotFoundError("Install Segoe UI or DejaVu Sans to build the preview.")


def box(coords):
    return tuple(round(v * SCALE) for v in coords)


def rounded_image(canvas, name, x, y, width, radius):
    image = Image.open(ASSETS / name).convert("RGBA")
    height = round(width * image.height / image.width)
    image = image.resize((width * SCALE, height * SCALE), Image.Resampling.LANCZOS)
    mask = Image.new("L", image.size)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, image.width - 1, image.height - 1),
                                           radius=radius * SCALE, fill=255)
    canvas.paste(image, (x * SCALE, y * SCALE), mask)
    return height


def phone(canvas, name, x, y, width):
    screen_width = width - 14
    screen_height = round(screen_width * 2340 / 1080)
    draw = ImageDraw.Draw(canvas)
    draw.rounded_rectangle(box((x + 5, y + 8, x + width + 5, y + screen_height + 22)),
                           radius=30 * SCALE, fill="#b6beb0")
    draw.rounded_rectangle(box((x, y, x + width, y + screen_height + 14)),
                           radius=30 * SCALE, fill="#27362d")
    rounded_image(canvas, name, x + 7, y + 7, screen_width, 23)


def main():
    canvas = Image.new("RGB", (SIZE[0] * SCALE, SIZE[1] * SCALE), "#faf8f3")
    draw = ImageDraw.Draw(canvas)
    for x in range(canvas.width):
        t = x / canvas.width
        color = tuple(round(a + (b - a) * t) for a, b in zip((250, 248, 243), (227, 235, 223)))
        draw.line((x, 0, x, canvas.height), fill=color)
    draw.ellipse(box((690, 60, 1260, 630)), fill="#d5e2d3")
    draw.ellipse(box((735, 105, 1215, 585)), outline="#bfd2bf", width=2 * SCALE)
    rounded_image(canvas, "daylens-icon.png", 64, 58, 58, 13)
    draw.text(box((136, 59)), "Daylens", font=font(38, True), fill="#1b211e")
    draw.text(box((64, 158)), "Android screen", font=font(61, True), fill="#1b211e")
    draw.text(box((64, 229)), "time tracker", font=font(61, True), fill="#466a50")
    draw.text(box((66, 333)), "Daily app usage and weekly insights.", font=font(27), fill="#404a40")
    draw.rounded_rectangle(box((64, 414, 380, 464)), radius=25 * SCALE, fill="#e2eade")
    draw.text(box((85, 420)), "Private by default", font=font(25, True), fill="#34533d")
    phone(canvas, "daylens-analytics.webp", 962, 87, 193)
    phone(canvas, "daylens-today.webp", 752, 54, 218)
    canvas.resize(SIZE, Image.Resampling.LANCZOS).save(ASSETS / "daylens-social.jpg", quality=91, optimize=True)


if __name__ == "__main__":
    main()

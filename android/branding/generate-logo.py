"""Render the refined Daylens SVG master into Android logo and launcher assets.

Requires Pillow. The master uses a rounded rectangle, a cubic Bézier stroke,
and a circle. The generated concept is retained in daylens-logo-source.png.
"""

from pathlib import Path
import math
import re
import xml.etree.ElementTree as ET

from PIL import Image, ImageColor, ImageDraw

HERE = Path(__file__).resolve().parent
RES = HERE.parent / "app/src/main/res"
MASTER = HERE / "daylens-mark.svg"
SIZE = 2048


def render(variant):
    root = ET.parse(MASTER).getroot()
    left, top, width, height = map(float, root.attrib["viewBox"].split())
    if width != height:
        raise ValueError("The logo viewBox must be square")
    scale = SIZE / width
    image = Image.new("RGBA", (SIZE, SIZE))
    draw = ImageDraw.Draw(image)

    def point(x, y):
        return ((float(x) - left) * scale, (float(y) - top) * scale)

    def color(value):
        if variant == "mono":
            return "white"
        if variant == "dark":
            return "#C4AFD8" if value.upper() == "#8A7B98" else "#A4C8AC"
        return ImageColor.getrgb(value)

    for element in root:
        tag = element.tag.rsplit("}", 1)[-1]
        a = element.attrib
        if tag == "rect":
            x, y, w, h = (float(a[k]) for k in ("x", "y", "width", "height"))
            draw.rounded_rectangle((*point(x, y), *point(x + w, y + h)),
                                   radius=float(a["rx"]) * scale, fill=color(a["fill"]))
        elif tag == "circle":
            x, y, r = (float(a[k]) for k in ("cx", "cy", "r"))
            draw.ellipse((*point(x - r, y - r), *point(x + r, y + r)), fill=color(a["fill"]))
        elif tag == "path":
            tokens = re.findall(r"[A-Za-z]|-?\d+(?:\.\d+)?", a["d"])
            if tokens[0] != "M":
                raise ValueError("Expected an absolute move")
            current = tuple(map(float, tokens[1:3]))
            points = [point(*current)]
            index = 3
            while index < len(tokens):
                if tokens[index] != "C":
                    raise ValueError("Expected an absolute cubic Bézier")
                numbers = list(map(float, tokens[index + 1:index + 7]))
                p1, p2, p3 = numbers[:2], numbers[2:4], numbers[4:6]
                for step in range(1, 129):
                    t = step / 128
                    u = 1 - t
                    xy = [u**3 * current[k] + 3*u*u*t*p1[k] + 3*u*t*t*p2[k] + t**3*p3[k]
                          for k in (0, 1)]
                    points.append(point(*xy))
                current = p3
                index += 7
            stroke = max(1, round(float(a["stroke-width"]) * scale))
            ink = color(a["stroke"])
            r = stroke / 2
            left_edge, right_edge = [], []
            for i, (x, y) in enumerate(points):
                before = points[max(0, i - 1)]
                after = points[min(len(points) - 1, i + 1)]
                dx, dy = after[0] - before[0], after[1] - before[1]
                length = math.hypot(dx, dy)
                nx, ny = -dy * r / length, dx * r / length
                left_edge.append((x + nx, y + ny))
                right_edge.append((x - nx, y - ny))
            draw.polygon(left_edge + right_edge[::-1], fill=ink)
            for x, y in (points[0], points[-1]):
                draw.ellipse((x-r, y-r, x+r, y+r), fill=ink)
        else:
            raise ValueError(f"Unsupported SVG element {tag}")
    return image.resize((512, 512), Image.Resampling.LANCZOS)


def adaptive(logo, path):
    canvas = Image.new("RGBA", (432, 432))
    mark = logo.resize((264, 264), Image.Resampling.LANCZOS)
    canvas.alpha_composite(mark, (84, 84))
    canvas.save(path)


def legacy(logo, size, rounded, path):
    scale = 4
    n = size * scale
    canvas = Image.new("RGBA", (n, n))
    draw = ImageDraw.Draw(canvas)
    if rounded:
        draw.ellipse((0, 0, n - 1, n - 1), fill="#F8F4EB")
    else:
        draw.rounded_rectangle((0, 0, n - 1, n - 1), radius=n * .2, fill="#F8F4EB")
    mark_size = round(n * .86)
    mark = logo.resize((mark_size, mark_size), Image.Resampling.LANCZOS)
    canvas.alpha_composite(mark, ((n - mark_size) // 2, (n - mark_size) // 2))
    canvas.resize((size, size), Image.Resampling.LANCZOS).save(path)


def main():
    drawables = RES / "drawable-nodpi"
    drawables.mkdir(parents=True, exist_ok=True)
    logo, dark, mono = (render(variant) for variant in ("light", "dark", "mono"))
    logo.save(drawables / "daylens_logo.png")
    dark.save(drawables / "daylens_logo_dark.png")
    adaptive(logo, drawables / "daylens_launcher_mark.png")
    adaptive(mono, drawables / "daylens_launcher_mono.png")
    for density, size in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
        directory = RES / f"mipmap-{density}"
        directory.mkdir(parents=True, exist_ok=True)
        legacy(logo, size, False, directory / "ic_launcher.png")
        legacy(logo, size, True, directory / "ic_launcher_round.png")


if __name__ == "__main__":
    main()

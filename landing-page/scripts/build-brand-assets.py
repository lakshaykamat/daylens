"""Rebuild landing-page brand assets after running android/branding/Generate-Logo.ps1."""

from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "android" / "app" / "src" / "main" / "res"
ASSETS = ROOT / "landing-page" / "assets"


def main():
    with Image.open(RES / "drawable-nodpi" / "daylens_logo.png") as source:
        source.save(ASSETS / "daylens-logo.webp", lossless=True)

    with Image.open(RES / "mipmap-xxxhdpi" / "ic_launcher.png") as source:
        source.save(ASSETS / "daylens-icon.png")
        source.save(ASSETS / "daylens-icon.webp", lossless=True)
        source.resize((180, 180), Image.Resampling.LANCZOS).save(ASSETS / "apple-touch-icon.png")


if __name__ == "__main__":
    main()

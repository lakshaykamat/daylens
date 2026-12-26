"""Check the static page's search metadata and deployable assets."""

import json
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import urlsplit
from xml.etree import ElementTree


ROOT = Path(__file__).resolve().parent.parent


class Page(HTMLParser):
    def __init__(self):
        super().__init__()
        self.links = []
        self.meta = {}
        self.images = []
        self.headings = 0
        self.titles = 0
        self.structured = []
        self.in_schema = False

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == "link":
            self.links.append(attrs)
        elif tag == "meta":
            self.meta[attrs.get("property", attrs.get("name"))] = attrs.get("content")
        elif tag == "img":
            self.images.append(attrs)
        elif tag == "h1":
            self.headings += 1
        elif tag == "title":
            self.titles += 1
        elif tag == "script" and attrs.get("type") == "application/ld+json":
            self.in_schema = True

    def handle_data(self, data):
        if self.in_schema:
            self.structured.append(json.loads(data))

    def handle_endtag(self, tag):
        if tag == "script":
            self.in_schema = False


def main():
    page = Page()
    page.feed((ROOT / "index.html").read_text(encoding="utf-8"))
    assert page.headings == page.titles == 1, "Expected one H1 and one title"
    canonical = next(link["href"] for link in page.links if link.get("rel") == "canonical")
    assert canonical.startswith("https://") and canonical.endswith("/"), "Invalid canonical URL"
    assert page.meta.get("description"), "Missing description"
    assert page.meta.get("og:url") == canonical, "Open Graph URL differs from canonical"
    assert page.structured[0]["url"] == canonical, "Structured data URL differs from canonical"
    assert page.structured[0]["@type"] == "SoftwareApplication", "Unexpected structured data type"

    for image in page.images:
        assert "alt" in image, "Image missing alt attribute"
    for item in page.images + page.links:
        path = item.get("src") or item.get("href", "")
        if path and not urlsplit(path).scheme and not path.startswith("#"):
            assert (ROOT / path).is_file(), f"Missing local asset: {path}"

    for key in ("og:image", "twitter:image"):
        url = page.meta[key]
        assert url.startswith(canonical), f"{key} must use the canonical site URL"
        assert (ROOT / url.removeprefix(canonical)).is_file(), f"Missing {key} asset"

    sitemap = ElementTree.parse(ROOT / "sitemap.xml")
    locations = [node.text for node in sitemap.findall(".//{http://www.sitemaps.org/schemas/sitemap/0.9}loc")]
    assert canonical in locations, "Canonical URL missing from sitemap"
    assert f"Sitemap: {canonical}sitemap.xml" in (ROOT / "robots.txt").read_text(encoding="utf-8")
    print("Landing page SEO checks passed.")


if __name__ == "__main__":
    main()

"""Validate the static site's metadata, sitemap and local links without network access."""

import json
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote, urlsplit
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parent.parent
BASE = "https://lakshaykamat.github.io/daylens/"
PAGES = {"index.html": BASE, "privacy.html": BASE + "privacy.html"}


class Page(HTMLParser):
    def __init__(self):
        super().__init__()
        self.meta = {}
        self.links = []
        self.images = []
        self.ids = set()
        self.duplicate_ids = []
        self.headings = 0
        self.titles = 0
        self.language = None
        self.schemas = []
        self.schema_text = None

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if "id" in attrs:
            if attrs["id"] in self.ids:
                self.duplicate_ids.append(attrs["id"])
            self.ids.add(attrs["id"])
        if tag == "html":
            self.language = attrs.get("lang")
        elif tag == "meta":
            self.meta[attrs.get("property", attrs.get("name"))] = attrs.get("content")
        elif tag in ("a", "link") and "href" in attrs:
            self.links.append(attrs)
        elif tag == "img":
            self.images.append(attrs)
        elif tag == "h1":
            self.headings += 1
        elif tag == "title":
            self.titles += 1
        elif tag == "script" and attrs.get("type") == "application/ld+json":
            self.schema_text = ""

    def handle_data(self, data):
        if self.schema_text is not None:
            self.schema_text += data

    def handle_endtag(self, tag):
        if tag == "script" and self.schema_text is not None:
            self.schemas.append(json.loads(self.schema_text))
            self.schema_text = None


def require(condition, message):
    if not condition:
        raise ValueError(message)


def main():
    pages = {}
    for name in PAGES:
        page = Page()
        page.feed((ROOT / name).read_text(encoding="utf-8"))
        pages[name] = page

    for name, page in pages.items():
        canonical = PAGES[name]
        def check(condition, message):
            require(condition, f"{name}: {message}")

        check(page.language, "missing document language")
        check(page.headings == page.titles == 1, "expected one H1 and one title")
        check(not page.duplicate_ids, f"duplicate IDs: {page.duplicate_ids}")
        canonicals = [link["href"] for link in page.links if link.get("rel") == "canonical"]
        check(canonicals == [canonical], "incorrect canonical URL")
        for key in ("description", "robots", "og:title", "og:description", "og:type",
                    "og:url", "og:image", "og:image:alt", "twitter:card",
                    "twitter:title", "twitter:description", "twitter:image", "twitter:image:alt"):
            check(page.meta.get(key), f"missing {key}")
        check(page.meta["og:url"] == canonical, "Open Graph URL differs from canonical")
        check(len(page.schemas) == 1 and page.schemas[0].get("url") == canonical,
              "structured data URL differs from canonical")
        expected_type = "SoftwareApplication" if name == "index.html" else "WebPage"
        check(page.schemas[0].get("@type") == expected_type, "unexpected structured data type")
        for key in ("og:image", "twitter:image"):
            url = page.meta[key]
            check(url.startswith(BASE) and (ROOT / url.removeprefix(BASE)).is_file(),
                  f"missing local {key} asset")
        for image in page.images:
            check("alt" in image, "image missing alt attribute")
            check(image.get("width") and image.get("height"), "image missing dimensions")
        paths = [item.get("src", "") for item in page.images]
        paths += [item["href"] for item in page.links]
        for path in paths:
            url = urlsplit(path)
            if url.scheme or url.netloc:
                continue
            target = (ROOT / unquote(url.path)).resolve() if url.path else ROOT / name
            if target.is_dir():
                target /= "index.html"
            check(target.is_relative_to(ROOT) and target.is_file(), f"missing local link: {path}")
            if url.fragment and target.name in pages:
                check(unquote(url.fragment) in pages[target.name].ids, f"missing anchor: {path}")

    sitemap = ElementTree.parse(ROOT / "sitemap.xml")
    locations = [node.text for node in sitemap.findall(".//{http://www.sitemaps.org/schemas/sitemap/0.9}loc")]
    require(len(locations) == len(PAGES) and set(locations) == set(PAGES.values()),
            "Sitemap must contain each canonical page exactly once")
    require(f"Sitemap: {BASE}sitemap.xml" in (ROOT / "robots.txt").read_text(encoding="utf-8"),
            "robots.txt is missing the sitemap URL")
    print(f"Landing page SEO checks passed for {len(pages)} pages.")


if __name__ == "__main__":
    main()

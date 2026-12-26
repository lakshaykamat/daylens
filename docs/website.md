# Website and SEO

The static site lives in `landing-page/` and is deployed to [GitHub Pages](https://lakshaykamat.github.io/daylens/) by the landing page workflow on pushes to `main` that change the site or workflow.

## Validate locally

Open `landing-page/index.html` in a browser. Run the following from the repository root to check metadata, structured data, local links, image attributes and sitemap consistency.

~~~powershell
python landing-page/scripts/check-seo.py
~~~

The social preview is a 1200 × 630 JPEG. To regenerate it, install Pillow and run `python landing-page/scripts/build-social-image.py`. The script also requires Segoe UI or DejaVu Sans.

## Change the deployment URL

Update the canonical links, Open Graph URLs, structured data, social image URLs, sitemap and robots file together. Update the `BASE` value in the SEO check and the website links in the documentation.

GitHub Pages project sites live under a repository path. Search engines normally look for `robots.txt` at the domain root, which this project cannot control. Submit the [sitemap](https://lakshaykamat.github.io/daylens/sitemap.xml) directly in Google Search Console or another search engine's webmaster tools after verifying the site. Indexing and ranking remain subject to the search engine.

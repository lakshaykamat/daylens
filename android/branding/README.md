# Daylens branding

The standalone concept in `daylens-logo-source.png` was created with the built-in image generator. `daylens-mark.svg` is the clean, flat-color vector master refined from that concept. The asset generator uses the vector geometry directly.

To rebuild the Android and landing-page assets with Python and Pillow, run from the repository root

```powershell
python android/branding/generate-logo.py
python landing-page/scripts/build-brand-assets.py
python landing-page/scripts/update-screenshot-brand.py
python landing-page/scripts/build-social-image.py
python landing-page/scripts/check-seo.py
```

The screenshot update script uses the positions in the current screenshots. Review those positions after replacing the screenshots.

## Generation prompt

Use case: logo-brand. Create one original ultra-minimal geometric brand symbol for Daylens, a privacy-first screen-time app. Design a distinctive abstract capital D made from exactly three simple elements: a vertical rounded green bar on the left, a separate thick green semicircular D-shaped arc on the right with softly rounded ends, and a small muted lavender dot centered in the open counter. Balanced, precise optical alignment, consistent stroke thickness, generous negative space, crisp flat vector-like edges. Forest green #4B6B54 and muted lavender #8A7B98 only. Single standalone mark centered on a fully transparent background, square canvas, mark occupies about 65% of canvas. No text, no wordmark, no border, no container, no gradients, no shadows, no texture, no lighting, no mockup, no extra symbols. Make it legible at tiny app-icon sizes.

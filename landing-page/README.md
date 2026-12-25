# Daylens landing page

The site uses static HTML, CSS and JavaScript. Node.js 22 or newer is needed for the local server and build scripts. No packages need to be installed.

```powershell
Set-Location landing-page
npm run dev
```

Open http://127.0.0.1:5173. To build and preview the static output, run `npm run build` and `npm run preview`. Deploy the contents of `dist/` to a static host.

The `Deploy landing page` GitHub Actions workflow publishes `dist/` to GitHub Pages on changes to the landing page on `main`.

Download buttons point to `daylens-android.apk` on the latest GitHub release. The signed public APK runs locally. Cloud sync and the leaderboard require an API-configured build. Do not publish an APK containing a private shared API token.

The screenshots in `public/assets/` were captured from Daylens on a Samsung phone. Notification icons and personal device names were obscured for privacy.

For browser checks, run `node verify.mjs`. This requires Chrome or Edge, which can be selected with the `CHROME_PATH` environment variable. The script checks three viewport widths, image loading, anchors, mobile navigation and download links, and writes screenshots to a temporary directory.

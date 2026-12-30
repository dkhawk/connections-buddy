# Play Store Release & Beta Checklist — Connections Buddy

## Already Configured in Repo
- `applicationId`: `com.sphericalchickens.connectionsbuddy`
- `minSdk`: 28, `targetSdk`: 36
- `versionName`: `"1.3.0"` (managed automatically by Release Please via `x-release-please-version`)
- `versionCode`: automatically derived from semver (`major * 10000 + minor * 100 + patch`, e.g. `1.3.0` → `10300`; override locally with `-PversionCode=<int>` if needed)
- Release R8 minification & resource shrinking enabled (`isMinifyEnabled = true`, `isShrinkResources = true`)
- 100% on-device OCR via Google ML Kit (no API keys or developer backend; `INTERNET`/`ACCESS_NETWORK_STATE` remain merged transitively by libraries)
- Upload keystore generated & backed up locally; all 4 signing secrets already configured in GitHub Actions:
  - `UPLOAD_KEYSTORE_BASE64`
  - `UPLOAD_STORE_PASSWORD`
  - `UPLOAD_KEY_ALIAS`
  - `UPLOAD_KEY_PASSWORD`
- Release Please config (`release-please-config.json`, `.release-please-manifest.json`)
- GitHub Actions workflows:
  - `.github/workflows/ci.yml`: runs unit tests and debug + release builds on PRs
  - `.github/workflows/release-please.yml`: opens/updates Release PRs, tags releases, builds signed `.aab` + `.apk`, attaches both to GitHub Releases, and uploads to Google Play once `PLAY_SERVICE_ACCOUNT_JSON` is added
- Store assets & policy ready in repo:
  - `play-store/icon-512.png` — `512 × 512` RGB PNG (no alpha)
  - `play-store/feature-graphic.png` — `1024 × 500` RGB PNG (no alpha)
  - `play-store/screenshots/01-game-unsolved.png` through `05-home-screen.png` (captured on Pixel 10 Pro Fold outer display using Connections #1)
  - `PRIVACY.md` and `docs/privacy.html` (ready to publish via GitHub Pages or raw/blob URL)

## Remaining Steps in Play Console & GitHub

### 1. Create the App & Upload the First `.aab` Manually
1. In [Google Play Console](https://play.google.com/console), create the app with package name `com.sphericalchickens.connectionsbuddy`.
2. Download `connections-buddy-1.3.0.aab` from the [v1.3.0 GitHub Release](https://github.com/dkhawk/connections-buddy/releases/tag/v1.3.0).
3. Go to **Testing → Internal testing → Create new release**, upload `connections-buddy-1.3.0.aab`, and keep **Play App Signing** enabled. *(Google Play's API requires this first manual upload before CI uploads work.)*

### 2. Set Up the Tester Group
- **Internal testing** *(instant, up to 100 testers, no review wait)*:
  - Add an email list of testers and share the opt-in link.
- **Closed testing / Beta** *(recommended for wider beta & required for Production access on newer personal accounts)*:
  - Go to **Testing → Closed testing → Create track** (e.g., `alpha`).
  - Attach a **Google Group** (recommended so you can manage testers without editing Play Console) or an email list.
  - Promote the Internal testing release to Closed testing (or set repo variable `PLAY_TRACK=alpha`).
  - Share the **Join on Android / Join on the web** opt-in link.
  - *Note*: Personal accounts created after Nov 2023 require **12 opted-in testers for 14 continuous days** on Closed Testing before applying for Production access.

### 3. Automate Future CI Uploads (Optional, One-Time)
1. Create a Google Cloud service account and download its JSON key.
2. In Play Console → **Users and permissions**, invite the service account email with **Release to testing tracks** permission for `Connections Buddy`.
3. In GitHub → **Settings → Secrets and variables → Actions**, add:
   - Secret **`PLAY_SERVICE_ACCOUNT_JSON`**: full JSON key contents
   - Optional variable **`PLAY_TRACK`**: defaults to `internal`; set to `alpha` once Closed Testing is live

### 4. Store Listing, Permissions & Compliance Declarations
- **Hi-res icon**: Upload `play-store/icon-512.png` (`512 × 512`, no alpha).
- **Feature graphic**: Upload `play-store/feature-graphic.png` (`1024 × 500`, no alpha).
- **Phone screenshots**: Upload `play-store/screenshots/*.png`. *(Optionally add unfolded/tablet screenshots later.)*
- **Suggested short description** (≤80 chars):
  > Organize Connections puzzle screenshots into color-coded rows before you guess.
- **Suggested full description** (includes unofficial disclaimer):
  > Connections Buddy helps you organize word-grouping puzzles before you submit a guess. Share a screenshot from the puzzle app or pick an image from your photos — Connections Buddy extracts the 16 words on-device, lets you review any uncertain OCR reads, and gives you a color-coded drag-and-drop board to test groups freely.
  >
  > Features:
  > • Smart screenshot import with automatic 4×4 grid detection and saved crop profiles per screen size (great for foldables)
  > • On-device OCR with spell-check review and image-tile fallback for non-word puzzles
  > • Color-coded rows, drag-and-drop row reordering, and long-press web lookup
  > • Optional daily play and unfinished-puzzle streak reminders (off by default)
  > • Quick shortcut to open NYT Games or Connections in the browser
  > • 100% private: no account, no ads, no analytics, and no developer servers
  >
  > Unofficial companion app for organizing Connections puzzles. Not affiliated with or endorsed by The New York Times.
- **Privacy Policy URL**:
  - Enable GitHub Pages (Settings → Pages → Deploy from branch `main`, folder `/docs`) for `https://dkhawk.github.io/connections-buddy/privacy.html`, or paste `https://github.com/dkhawk/connections-buddy/blob/main/PRIVACY.md`.
- **Data Safety Form**:
  - **No data collected or shared** by the app (on-device ML Kit OCR, local storage only).
- **App Permissions (for Play Console declarations if asked)**:
  - `POST_NOTIFICATIONS` — optional opt-in local reminders for daily play / unfinished puzzles (requested only when the user toggles a reminder on; off by default).
  - `RECEIVE_BOOT_COMPLETED` — restores enabled local reminder alarms after a reboot.
  - `<queries>` package `com.nytimes.crossword` — used solely to launch the NYT Games app if installed when tapping "Share a screenshot".
- **Content Rating**: Complete the IARC questionnaire (no user-generated content, ads, or violence — typically rated Everyone).
- **Monochrome themed icon** *(optional polish)*: Replace the full-color PNG in `<monochrome>` of `res/mipmap-anydpi/ic_launcher.xml` with a single-color vector silhouette so Android themed icons look crisp.

## How Releases Work Going Forward
Use [Conventional Commits](https://www.conventionalcommits.org/) on PRs / pushes to `main`:
- `fix: ...` → patch bump (`1.3.0` → `1.3.1`, `versionCode` `10300` → `10301`)
- `feat: ...` → minor bump (`1.3.0` → `1.4.0`, `versionCode` `10300` → `10400`)
- `feat!: ...` → major bump (`1.3.0` → `2.0.0`, `versionCode` `10300` → `20000`)

Release Please automatically opens/updates a Release PR. Merging it tags the release, updates `CHANGELOG.md`, builds the signed `.aab` + `.apk`, attaches them to the GitHub Release, and uploads the `.aab` to your configured Play Console track once `PLAY_SERVICE_ACCOUNT_JSON` is added.

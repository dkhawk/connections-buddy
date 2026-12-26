# Play Store Release & Beta Checklist — Connections Buddy

## Already Configured in Repo
- `applicationId`: `com.sphericalchickens.connectionsbuddy`
- `minSdk`: 28, `targetSdk`: 36
- `versionName`: `"1.0.0"` (managed by Release Please via `x-release-please-version`)
- `versionCode`: automatically derived from semver (`major * 10000 + minor * 100 + patch`, e.g. `1.0.0` → `10000`, `1.0.1` → `10001`, `1.1.0` → `10100`; override locally with `-PversionCode=<int>` if needed)
- Release R8 minification & resource shrinking enabled (`isMinifyEnabled = true`, `isShrinkResources = true`)
- Unused dependencies removed (CameraX, Location, Room, Retrofit, OkHttp, Accompanist, DataStore Preferences, Gemini SDK)
- 100% on-device OCR via Google ML Kit (no API keys or developer backend; `INTERNET`/`ACCESS_NETWORK_STATE` remain merged transitively by libraries)
- `keystore.properties` release signing wired (with `keystore.properties`, `*.jks`, and `*.keystore` gitignored)
- Release Please config (`release-please-config.json`, `.release-please-manifest.json`)
- GitHub Actions workflows:
  - `.github/workflows/ci.yml`: runs unit tests and debug build on PRs
  - `.github/workflows/release-please.yml`: opens/updates Release PRs, tags releases, builds the release `.aab`, attaches it to the GitHub Release, and uploads to Google Play when secrets are configured

## Steps Remaining Before First Release

### 1. Enable GitHub Actions PR Permissions
In GitHub → **Settings → Actions → General → Workflow permissions**:
- Select **Read and write permissions**
- Check **Allow GitHub Actions to create and approve pull requests**

### 2. Create an Upload Keystore (once)
Store it outside the repository and back it up securely:
```bash
keytool -genkeypair -v \
  -keystore ~/keystores/connections-buddy-upload.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```
For local builds, copy `keystore.properties.template` to `keystore.properties` and fill in your values.

### 3. Add GitHub Repository Secrets (for CI Signing & Play Upload)
In GitHub → **Settings → Secrets and variables → Actions**:

| Secret | Value |
| --- | --- |
| `UPLOAD_KEYSTORE_BASE64` | Base64-encoded upload keystore (`base64 -i ~/keystores/connections-buddy-upload.jks \| tr -d '\n'`) |
| `UPLOAD_STORE_PASSWORD` | Keystore password |
| `UPLOAD_KEY_ALIAS` | Key alias (e.g., `upload`) |
| `UPLOAD_KEY_PASSWORD` | Key password |
| `PLAY_SERVICE_ACCOUNT_JSON` | Google Cloud service account JSON key linked to Play Console with release permissions |

Optional repository **variable** (not secret):
- `PLAY_TRACK`: Defaults to `internal` (instant testing). Set to `alpha` (or your custom closed testing track name) once your Closed Testing beta track is set up.

*(Until these secrets are added, Release Please still tags releases, updates `CHANGELOG.md`, and attaches the unsigned `.aab` to the GitHub Release.)*

### 4. Set Up the Play Store Beta Group
1. **Create the app in Play Console** with package name `com.sphericalchickens.connectionsbuddy` and upload your first signed `.aab` manually to **Testing → Internal testing** (Google Play's API only works after the first upload).
2. **Internal testing** *(fast, up to 100 testers, no review wait)*:
   - Add an email list of testers and share the opt-in link.
3. **Closed testing (Beta group)** *(recommended for wider beta & required for new personal accounts)*:
   - Go to **Testing → Closed testing → Create track** (e.g., `Beta` or `alpha`).
   - Under **Testers**, attach either a **Google Group** (recommended — e.g. `connections-buddy-beta@googlegroups.com` so you can add/remove members without editing Play Console) or an **email list**.
   - Promote an Internal testing release to Closed testing (or set `PLAY_TRACK=alpha` in GitHub variables).
   - Share the **Join on Android / Join on the web** opt-in link with your beta testers.
   - *Note*: For personal Google Play developer accounts created after Nov 2023, Google requires at least **12 opted-in testers for 14 continuous days** on Closed Testing before you can apply for Production access.

### 5. Play Console Assets & Store Listing
- **Hi-res app icon**: `512 × 512` PNG (32-bit, no alpha)
- **Feature graphic**: `1024 × 500` PNG/JPEG
- **Screenshots**: At least 2 phone screenshots (plus foldable/tablet screenshots recommended)
- **Monochrome themed icon** *(optional polish)*: Replace the full-color PNG in `<monochrome>` of `res/mipmap-anydpi/ic_launcher.xml` with a single-color vector silhouette so Android themed icons look crisp.
- **Unofficial disclaimer**: Include a brief note such as *"Unofficial companion app for organizing Connections puzzles. Not affiliated with or endorsed by The New York Times."*
- **Privacy Policy URL**:
  - OCR runs strictly on-device via Google ML Kit; screenshots and puzzle words are never uploaded by the app.
  - Long-pressing a word opens the device's web search app with that word.
  - No analytics, ads, tracking, accounts, or developer servers are used.
- **Data Safety Form**: No data collected or shared by the app.
- **Content Rating**: Complete the IARC questionnaire (no user-generated content, ads, or violence — typically rated Everyone).

### 6. How Releases Work Going Forward
Use [Conventional Commits](https://www.conventionalcommits.org/) on PRs / pushes to `main`:
- `fix: ...` → patch bump (`1.0.0` → `1.0.1`, `versionCode` `10000` → `10001`)
- `feat: ...` → minor bump (`1.0.0` → `1.1.0`, `versionCode` `10000` → `10100`)
- `feat!: ...` → major bump (`1.0.0` → `2.0.0`, `versionCode` `10000` → `20000`)

Release Please automatically opens/updates a Release PR. Merging it tags the release, updates `CHANGELOG.md`, builds the signed `.aab`, attaches it to the GitHub Release, and uploads it to your configured Play Console beta track.

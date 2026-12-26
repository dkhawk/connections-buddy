# Play Store Release Checklist — Connections Buddy

## Already Configured in Repo
- `applicationId`: `com.sphericalchickens.connectionsbuddy`
- `minSdk`: 28, `targetSdk`: 36
- `versionCode`: 1, `versionName`: `1.0`
- Release R8 minification & resource shrinking enabled (`isMinifyEnabled = true`, `isShrinkResources = true`)
- Unused dependencies removed (CameraX, Location, Room, Retrofit, OkHttp, Accompanist, DataStore Preferences)
- `keystore.properties` release signing wired (with `keystore.properties`, `*.jks`, and `*.keystore` gitignored)
- `datastore/calibration.json` (which can hold a user-provided Gemini API key) excluded from cloud backup & device transfer

## Steps Remaining Before Uploading

### 1. Create an Upload Keystore (once)
Store it outside the repository and back it up securely:
```bash
keytool -genkeypair -v \
  -keystore ~/keystores/connections-buddy-upload.jks \
  -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```
Copy `keystore.properties.template` to `keystore.properties` and fill in your values.

### 2. Build the Signed Release App Bundle (`.aab`)
```bash
./gradlew :app:bundleRelease
```
Output: `app/build/outputs/bundle/release/app-release.aab`

Before uploading, install and smoke-test a release build locally:
- Import a screenshot (both share intent and **Open Image**)
- Calibrate both portrait and unfolded (if applicable)
- Verify OCR (Local ML Kit + Gemini if configured)
- Test color selection via handles, drag-and-drop reordering, image tiles, and **Resume Previous Game**

### 3. Play Console Assets
- **Hi-res app icon**: `512 × 512` PNG (32-bit, no alpha)
- **Feature graphic**: `1024 × 500` PNG/JPEG
- **Screenshots**: At least 2 phone screenshots (plus 7"/10" or foldable screenshots recommended)
- **Monochrome themed icon** *(optional polish)*: Replace the full-color PNG in `<monochrome>` of `res/mipmap-anydpi/ic_launcher.xml` with a single-color vector silhouette so Android themed icons look crisp.

### 4. Store Listing & Legal
- **Unofficial disclaimer**: Include a brief note such as *"Unofficial companion app for organizing Connections puzzles. Not affiliated with or endorsed by The New York Times."*
- **Privacy Policy URL** (required by Play Console because of `INTERNET` permission):
  - Local ML Kit OCR processes screenshots strictly on-device and sends no data off the phone.
  - Optional Gemini API mode uses a user-supplied API key stored locally on-device (excluded from cloud backup) and sends only the cropped puzzle image directly to Google's Gemini API when invoked by the user.
  - Long-pressing a word opens the device's web search app with that word.
  - No analytics, ads, tracking, or developer servers are used.
- **Data Safety Form**: Reflect the optional Gemini API image upload (user-initiated, encrypted in transit, not collected by developer).
- **Content Rating**: Complete the IARC questionnaire (no user-generated content, ads, or violence — typically rated Everyone).
- **Start with Internal Testing**: Upload your first `.aab` to the **Internal testing** track in Play Console before promoting to Closed/Production testing.

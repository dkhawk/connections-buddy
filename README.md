# Connections Buddy

An Android companion app for organizing **Connections** puzzles before you guess. Share a screenshot (or open an image from your photos), verify the extracted tiles, and group them into the four color rows (**Purple**, **Blue**, **Green**, **Yellow**) in reverse-rainbow order.

> *Unofficial companion app — not affiliated with or endorsed by The New York Times.*

## Features

- **Share or Open Screenshots**: Import puzzles either by sharing a screenshot directly to Connections Buddy or picking an image from your photos.
- **Per-Screen-Size Grid Calibration**: Drag the edges or corners of the green bounding box to frame the 4×4 grid. Crop profiles are saved independently by image dimensions (e.g., portrait outer screen vs. unfolded inner screen on foldables).
- **100% On-Device OCR**: Uses Google ML Kit Text Recognition locally with lossless PNG cropping and multi-line reading-order sorting (no API keys or backend required).
- **Image Tiles for Non-Word Puzzles**: Automatically slices and displays cropped tile images for emojis or non-word tiles, with a one-tap toggle between text and cropped image.
- **Spell-Check Flagging & Quick Fix**: Highlights suspicious OCR words using Android's system spell checker with one-tap suggestion chips, plus an **Edit All** screen.
- **Hyphenated Auto-Fitting Cards**: Scales and hyphenates long words cleanly to fit every tile without clipping or awkward single-letter wraps.
- **Unified Color Selector & Drag Handles**: Tap a row's colored grip handle on the left (Purple, Blue, Green, or Yellow) to select it, tap up to 4 tiles per color, or drag the handle vertically to reorder rows with haptic feedback.
- **Saved Game Resume**: Game state and cropped tile images persist locally across restarts.

## Requirements

- Android 9.0 (API 28) or newer
- JDK 21 and Android SDK (compileSdk 36) for building locally

## Building & Testing

```bash
# Run unit tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Install & launch on a connected device
./gradlew :app:installAndLaunch

# Build release App Bundle (.aab)
./gradlew :app:bundleRelease
```

## Releases & Play Store Publishing

Releases are managed with [Release Please](https://github.com/googleapis/release-please) and GitHub Actions:

- Use [Conventional Commits](https://www.conventionalcommits.org/) (`fix:`, `feat:`, `feat!:`).
- `versionCode` is derived automatically from `versionName` (`major * 10000 + minor * 100 + patch`, e.g., `1.0.0` → `10000`).
- Merging a Release Please PR tags the release, updates `CHANGELOG.md`, builds the signed `.aab` and `.apk`, attaches both to the GitHub Release, and uploads the `.aab` to the configured Google Play beta track when Play Console secrets are set.

To sideload directly on an Android phone from GitHub Releases, download **`connections-buddy-<version>.apk`** (`.aab` is for Google Play only).

See [PLAY_STORE_CHECKLIST.md](PLAY_STORE_CHECKLIST.md) for signing, GitHub secrets, beta group setup, and store listing details.

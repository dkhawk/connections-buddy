# Privacy Policy — Connections Buddy

**Effective date:** December 30, 2026

Connections Buddy ("the App") is an unofficial companion tool for organizing word-grouping puzzle screenshots before you guess. Connections Buddy is not affiliated with or endorsed by The New York Times.

## Summary

- **No account required.**
- **No analytics, ads, or tracking SDKs.**
- **No developer servers.** Your screenshots, words, and game progress stay on your device.

## How Data Is Handled

### Images & Text Recognition (OCR)
When you share a screenshot to the App or pick an image from your photo library, the image is processed **locally on your device** using on-device text recognition (Google ML Kit on Android, Apple Vision on iOS). Your screenshots and extracted words are not uploaded to the developer or shared with third parties by the App.

### Local Storage
Your grid crop calibration profiles, current puzzle board, tile colors, and reminder preferences are stored locally on your device using app-private storage. Clearing app storage or uninstalling the App deletes this data.

### Streak Reminder Notifications
If you opt in to daily play reminders or unfinished-puzzle reminders in Settings, the App requests notification permission (`POST_NOTIFICATIONS` on Android) and schedules local device alarms (`RECEIVE_BOOT_COMPLETED` is used only to restore those reminders after a device restart). No notification data is sent over the network. Reminders are off by default and can be disabled anytime.

### External Links & Web Search
- Long-pressing a word tile opens your device's web search app with that word at your explicit request.
- Tapping **"Share a screenshot"** on the Home screen opens the NYT Games app (if installed) or `https://www.nytimes.com/games/connections` in your browser. Android package visibility (`<queries>`) is limited solely to checking whether `com.nytimes.crossword` is installed to launch it.

Once you leave the App for a browser, search app, or third-party app, that service's own privacy policy applies.

## Children's Privacy
The App does not knowingly collect personal information from anyone, including children under 13.

## Changes to This Policy
If this policy changes, updates will be posted to the repository with a revised effective date.

## Contact
Questions or privacy requests can be submitted via GitHub Issues at [dkhawk/connections-buddy](https://github.com/dkhawk/connections-buddy/issues) or by email at **dkhawk@gmail.com**.

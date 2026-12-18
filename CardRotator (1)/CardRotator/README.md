# Card Rotator

Personal-use Android app (Kotlin, Jetpack Compose, Room, DataStore). Shows one imported card at a time,
never the same card twice per calendar day, and moves to the next unused card when you tap **Mark as scanned**.
No internet permission, no storage permission (Photo Picker), all data on-device.

## Build a debug APK

### Android Studio (easiest)
1. Install Android Studio (Ladybug or newer, JDK 17 is bundled).
2. File > Open > select the `CardRotator` folder. Let Gradle sync (downloads Gradle 8.10.2 and dependencies; needs internet once).
3. Build > Build Bundle(s) / APK(s) > Build APK(s).
4. APK: `app/build/outputs/apk/debug/app-debug.apk`

### Command line
Gradle wrapper files (`gradlew`, jar) are not included. With Gradle 8.10+ and JDK 17 installed:
```
gradle wrapper --gradle-version 8.10.2     # once, optional
./gradlew assembleDebug                     # or: gradle assembleDebug
```

### Install on the phone
Copy `app-debug.apk` to the phone and open it (allow "install unknown apps" for your file manager), or:
`adb install -r app/build/outputs/apk/debug/app-debug.apk`

### GitHub Actions
Push the project to a GitHub repo (branch `main`). `.github/workflows/build-apk.yml` builds on every push
and on manual run (Actions > Build debug APK > Run workflow). Download the APK from the run's **Artifacts**
(`card-rotator-debug-apk`).

## Daily use (v1.1)
- **Home**: card name (with a yellow-blue **NEW** tag if it was never scanned), a line like `3 scanned · 5 left · 2 new`
  with a progress bar. Tap it for **Today's list**. `＋ Add` imports new screenshots from anywhere.
- **Today's list**: Left to scan (NEXT / NEW / WAITING) and Scanned today (✓ with time).
- **Cards**: every card has a badge (✓ time, NEXT, WAITING, NEW) and scanned cards are dimmed. Filter chips: All / Left / New / Scanned.
- **Duplicates are deleted automatically** during import: if the barcode or number is already saved (from today or any earlier day), the copy is discarded at once with no prompt and listed as "Duplicates deleted". The original screenshot in your gallery is not touched.
- **Import result** lists exactly which cards were added, duplicates skipped, and anything you must confirm.
- **New cards first** (Cards > Settings) puts never-scanned cards at the front of the queue. Off by default.
- Existing v1.0 data is kept (database migration); older cards show no "added" date.

## How it works
- **Import**: Cards > Import from gallery (multi-select). Each image is copied to app-private storage, then the barcode
  is decoded (ML Kit, ZXing fallback) and the printed number is read by on-device OCR (digits only).
  Match = saved automatically. Mismatch or only one result = you see the image and confirm/correct.
  Duplicate numbers are rejected and reported. The number is the card's ID.
- **Daily rotation**: a `usage` table has one row per card per date with a unique (card, date) index, so a card
  cannot be used twice in a day even with double taps. "Today" is read from the phone clock/timezone on every
  resume and at midnight if the app stays open; no background job. State survives restarts and being cleared from recents.
- **Undo**: 10-second window after marking. **Reset today's usage** is under Cards, with a confirmation.
- **Display**: default is your screenshot auto-cropped with a white margin and boosted contrast. Switch to
  "Regenerated barcode" in Cards for a clean ZXing render in the same format (EAN-13 checksum is validated;
  if invalid the screenshot is shown instead). Brightness is forced to maximum while the app is in front.
- **Format**: stored per card. `EAN-13 ✓` is shown when detected and the checksum is valid.

## Auto-advance timer
Optional, off by default (Cards > Auto-advance timer). The app **cannot detect an external scanner's beep**, so the
default way to advance is your tap on "Mark as scanned". With the timer on, the card is marked as used automatically
after N seconds on screen (timer pauses when the app is in the background). Undo still works.

## Notes
- Only digit codes are supported for IDs (non-digits are stripped).
- Removing the app deletes the cards and images. Backup is disabled to keep data local.
- Verify permissions: `aapt dump permissions app-debug.apk` should list none.

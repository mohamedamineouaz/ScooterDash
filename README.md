# Scooter Dash

Android Auto–style dashboard for an old Android phone mounted on a scooter.
Tiles: **Speed (GPS)**, **Map (OpenStreetMap, follows you)**, **Music (any player)**, **Notifications**, **Clock**.
Everything is editable on the phone: tap ⚙ → move ◀ ▶, remove ✕, add + tiles/columns, add app shortcuts, toggle dark map.

## Build the APK
1. Install Android Studio (Koala 2024.1 or newer, JDK 17 is bundled).
2. File → Open → select the `ScooterDash` folder, wait for Gradle sync.
3. Plug the old phone (USB debugging on) and press Run, or Build → Build Bundle(s)/APK(s) → Build APK(s).
4. APK: `app/build/outputs/apk/debug/app-debug.apk` (installable directly).

## First launch on the phone
1. Allow Location.
2. Tap "Enable" on the Music/Notifications tile → turn on **Scooter Dash** in Notification access.
3. Optional: Settings → Apps → Default apps → Home app → Scooter Dash (boots straight to the dashboard).
4. Use ⚙ → + to put Google Maps / Spotify / Phone as shortcuts on the left rail.

## Notes
- Speed uses the old phone's own GPS, no pairing needed. Map tiles need internet (phone hotspot); viewed areas are cached.
- Notifications/music shown are those of the phone running the app. To show another phone's notifications, forward them (e.g. KDE Connect).
- Add a tile: add a value in `TileType` (Models.kt) and a case in `TileContent` (Ui.kt).

## Build without Android Studio (GitHub)
1. Create a free GitHub repository and upload all files of this folder (keep the `.github` folder).
2. Open the Actions tab → "Build APK" runs automatically (or press Run workflow).
3. When it is green, open the run → Artifacts → download `ScooterDash-apk` → unzip → `app-debug.apk`.

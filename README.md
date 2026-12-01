# Catris Android

Native Android Tetris-style cat game. Offline, portrait, touch controls; holding left/right/down repeats movement; speed increases with score.

## Build APK without installing Android Studio
1. Create a GitHub repository and upload the contents of this folder.
2. Open the repository's **Actions** tab.
3. Choose **Build Catris APK** and press **Run workflow** (or push to `main`).
4. When complete, open the workflow run and download artifact **Catris-APK**.
5. Extract `app-debug.apk` and install it on Android. If prompted, allow installing apps from that source.

Debug APK is for personal testing. A release APK needs signing for distribution.

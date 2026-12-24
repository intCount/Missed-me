# Missed Me

A small ad-funded Android archery game. The target paints itself, waits, and laughs when you miss.

- `android/`: the app. Build a test APK with `cd android && ./gradlew assembleDebug`.
- `docs/`: the public web pages, including the privacy policy, served by GitHub Pages.

Release builds need `android/keystore.properties` and the upload key. Both are git-ignored and must never be committed.

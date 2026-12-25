# Tally
Offline to-do app for Android 8.0 and later. Plain Java, no libraries, no permissions.

- `build.sh` then `package.sh` makes `Tally.apk`; `test.sh` runs the tests.
- `TOOLS` points at a folder with `bin/` (aapt2 9.5.3, r8 9.5.39, apksig 9.5.3 from Google Maven; android-all 15-robolectric-13954326 from Maven Central, saved as `android-all-35.jar`), and for tests `testlibs/` (Robolectric 4.17, JUnit 4.13.2, androidx.test monitor 1.7.2) and `sdkjars/` (android-all jars).
- Raise the version number in `AndroidManifest.xml` and `build.sh` for each update.
- `tally.keystore` and `signing.properties` are the private signing key. Updates must be signed with it to install over the existing app. Do not share them.

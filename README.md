# Tally

A simple to-do app for Android, built around a progress bar that fills up as you get through your day.

**[Download Tally (APK)](https://github.com/koss4n/todo-progress-bar/releases/latest/download/Tally.apk)** · Android 8.0 or later

I made this app for personal use and designed it around my own wants and needs. I've made it public for anyone who has similar ones.

## Features

- **Progress bar:** see how much of your day is done, in the app or as a widget on your home screen.
- **Effort:** give each task a weight, called effort. The more effort a task has compared to the others, the more of the day it fills.
- **Parts:** split a task into parts and tick them off one at a time. An assignment with 5 questions can be one task with 5 parts, going from 0/5 to 5/5.
- **Favourites:** star a task to quickly use it again.
- **Groups:** save a set of tasks as a group, then add them all again in one go or automatically every day.
- **Carry-over:** unfinished tasks move to the next day automatically. You can turn this off in the options.
- **Themes:** simple theme and color selection, with light, dark and black modes.

Tally works offline and asks for no permissions. Your tasks stay on your phone.

## Installing

Open the downloaded APK on your phone. Android may ask you to allow installs from your browser or file manager first.

## Building from source

Plain Java, no libraries.

- `build.sh` then `package.sh` makes `Tally.apk`; `test.sh` runs the tests.
- `TOOLS` points at a folder with `bin/` (aapt2 9.5.3, r8 9.5.39, apksig 9.5.3 from Google Maven; android-all 15-robolectric-13954326 from Maven Central, saved as `android-all-35.jar`), and for tests `testlibs/` (Robolectric 4.17, JUnit 4.13.2, androidx.test monitor 1.7.2) and `sdkjars/` (android-all jars).
- Raise the version number in `AndroidManifest.xml` and `build.sh` for each update.
- `tally.keystore` and `signing.properties` are the private signing key. Updates must be signed with it to install over the existing app. Do not share them.

## License

[MIT](LICENSE)

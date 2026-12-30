# TODO list (Android)

Kotlin + Jetpack Compose. Works fully offline. Android 8.0 or newer.

## Features
- Add, complete, delete (button or swipe) and undo
- Date and time reminders, with a "Mark done" button on the notification
- Reminders are set again after a reboot
- Animations: sliding rows, checkbox bounce, colour fade, progress bar, floating empty state

## Run it
**Android Studio:** open the `TodoList` folder, let Gradle sync (needs internet once), press Run.

**Without Android Studio:** upload the folder contents (including `.github`) to a GitHub
repository. Open the Actions tab, wait for "Build APK", then download `todo-apk`.

## Test reminders
1. Allow notifications when asked.
2. Add a task with a reminder 2 minutes ahead. If offered, allow exact alarms.
3. Turn on airplane mode and close the app from recents.

Some phone makers restrict background apps. If reminders are late or missing,
set the app's battery use to unrestricted. "Force stop" cancels reminders until the app is opened again.

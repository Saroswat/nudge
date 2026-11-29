# Nudge

**Reminders and to-dos for Android, made to feel calm.**

Type the way you think — *"Call mum tomorrow at 6pm"*, *"Stand-up every weekday at 9:30"*, *"Pay rent in 2 hours"* — and Nudge works out the when. Then it gets out of your way until it's time.

Designed by **Saroswat Roy**.

---

## Download

Grab the latest `.apk` from **[Releases](../../releases/latest)**, open it on your phone, and allow the install when Android asks. Works on Android 8.0 and newer; built with Pixel in mind.

## What it does

- **Natural-language entry.** Dates, times and repeats are picked out as you type, or as you speak, and shown back to you before you save.
- **Reminders that actually arrive.** Exact alarms that survive restarts, with *Done*, *In 10 min* and *Snooze…* right on the notification.
- **Keep nudging.** Important reminders keep alerting until you deal with them.
- **Morning summary.** A gentle look at your day, only when something is due.
- **Repeats your way.** Daily, weekdays, weekly, monthly, yearly, every N days or weeks, chosen weekdays, or the last day of the month.
- **Checklists** inside any reminder.
- **Streaks** for the things you repeat.
- **Lists, week view and search.** Colour and emoji for each list, the next seven days at a glance, and instant search.
- **Share to Nudge** from any app, plus an app-icon shortcut and a home-screen widget with quick add.
- **Swipe to finish, swipe to delete.** Undo is always available.
- **Backup and restore** to a single file you keep.
- **Light, dark, or Material You.**

## Private by design

Nudge has no account, no analytics and no internet permission at all. Your reminders live in a database on your phone and nowhere else. Use *Settings → Export backup* to move them to a new phone.

## Building from source

Requires JDK 17 and the Android SDK.

```bash
./gradlew assembleRelease
```

The APK lands in `app/build/outputs/apk/release/`. Every push to `main` builds a signed APK and publishes it as the release named in `version.txt`.

**Stack:** Kotlin · Jetpack Compose · Material 3 · Room · Glance · DataStore

---

© Saroswat Roy

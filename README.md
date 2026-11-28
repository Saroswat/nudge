# Nudge

**Reminders and to-dos for Android, made to feel calm.**

Type the way you think — *"Call mum tomorrow at 6pm"*, *"Stand-up every weekday at 9:30"*, *"Pay rent in 2 hours"* — and Nudge works out the when. Then it gets out of your way until it's time.

Designed by **Saroswat Roy**.

---

## Download

Grab the latest `.apk` from **[Releases](../../releases/latest)**, open it on your phone, and allow the install when Android asks. Works on Android 8.0 and newer; built with Pixel in mind.

## What it does

- **Natural-language entry.** Dates, times and repeats are picked out as you type, and shown back to you before you save.
- **Reminders that actually arrive.** Exact alarms, notification actions for *Done*, *In 10 min* and *In 1 hour*, and they survive restarts.
- **Repeats.** Daily, weekdays, weekly, monthly, yearly. Ticking one off rolls it to the next time.
- **Lists.** Colour and emoji for each, a tidy grid to jump between them.
- **Swipe to finish, swipe to delete** — with undo.
- **Home-screen widget** showing what's due today, tick-off right from the widget.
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

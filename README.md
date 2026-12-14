# dreame-simple-app

A simpler Android app for a Dreame robot vacuum, for people who find the original app confusing:
large buttons, plain words instead of icons, and only what is needed day to day.

This is an unofficial app. It is not made or endorsed by Dreame. It talks to the same cloud service
as the original Dreame Home app, using the same account, so the original app keeps working next to it.

## Download

Get the APK from the [latest release](https://github.com/Bagareal/dreame-simple-app/releases/latest) and open it on your
Android phone (64-bit, Android 8.0 or newer). Android will ask you to allow installing apps from your browser or file manager,
because the app does not come from the Play Store.

**Updating:** download the new release and install it over the old one. Your account and settings stay.
This works because every release is signed with the same key; versions before `0.2.0` were test builds signed
with a different key, so install `0.2.0` only after uninstalling them.

![Home, cleaning and paused screens](docs/screenshots/overview.png)

*Screens drawn on a computer with made-up data (a robot called "Robot" and invented shortcut names).*

## Why I made it

The original Dreame Home app can do a lot, and that is the problem for some people. A relative who only
wants to say "vacuum the bedrooms" has to find the right screen among maps, schedules, settings and icons
whose meaning is not obvious, and a wrong tap can change something that is hard to undo.

The robot already has what they need: **shortcuts**, saved in the original app, such as "bedrooms" or
"living room and kitchen". So this app does only that: it lists the shortcuts, starts one after a clear
"are you sure?", and lets you pause, resume or send the robot home. Everything else stays in the original app, which keeps working next to this one with the same account.

The rules I followed:

- Big buttons, and words instead of icons.
- One main thing to do on each screen.
- No map, no schedules, no settings of the robot, and no error codes: if something is wrong, the robot
  and the original app say so, and this app points there.
- Text size, light or dark look and colours can be changed, because eyesight differs.

## What it does

- Shows the robot's name, battery and, in words, what it is doing.
- Lists the robot's shortcuts. Tapping "Avvia" asks for confirmation before anything starts.
  "Cosa fa" next to each one explains it (rooms, suction, water, passes, mode).
- While cleaning: elapsed minutes, cleaned square metres and an "Interrompi" button.
  After interrupting, "Riprendi" continues the cleaning and "Torna alla base" sends the robot back to its dock.
- "Controlli": clean and dirty water tanks, dust bag, detergent, brushes and filter.
- "Impostazioni": text size, light or dark look (dark by default), button colour and text colour.

Shortcuts are created and edited in the original app; this app only shows and starts them.

## Languages

The app is available in **Italian, English and French**. By default it follows the phone's language
(and falls back to English); "Impostazioni / Settings / Réglages" lets you choose one by hand.
On Android 13 and later the language can also be set per app in the system settings.

![Italian, English and French](docs/screenshots/languages.png)

The texts live in `app/src/main/res/values` (English, the base), `values-it` and `values-fr`.
The translations are mine and have not been checked by native speakers, so corrections are welcome. To add a language, copy
`values/strings.xml` to `values-xx/`, translate it, and add it to `res/xml/locales_config.xml` and to `AppLanguage`.
A unit test fails if a language is missing a text.

<p>
<img src="docs/screenshots/checks.png" width="270" alt="Checks screen">
<img src="docs/screenshots/settings.png" width="270" alt="Settings screen">
</p>

## How it works

- The user interface is Kotlin with Jetpack Compose (`app/src/main/kotlin`).
- The Dreame cloud protocol is Python, run inside the app with [Chaquopy](https://chaquo.com/chaquopy/).
  `app/src/main/python/dreame_cloud/` is copied unchanged from
  [Tasshack/dreame-vacuum](https://github.com/Tasshack/dreame-vacuum) (MIT, see `THIRD_PARTY_LICENSE_TASSHACK`
  and `app/src/main/python/dreame_cloud/NOTICE.md`). `dreame_bridge.py` is the thin layer on top.
- The account is stored on the phone with Android's encrypted storage. Nothing is sent anywhere except to Dreame's servers.

## Building

You need JDK 17, the Android SDK (platform 34, build-tools 34) and a Python 3.12 for Chaquopy's build step.
Create `local.properties` (it is git-ignored):

```
sdk.dir=/path/to/Android/Sdk
python.build=/path/to/python3.12
```

Then:

```
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # Kotlin tests
python3 -m unittest discover -s tests/python   # Python bridge tests
```

A release build is signed with a key kept outside the project: put its path in `local.properties` as
`signing.properties=/path/to/signing.properties` (a file with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`),
raise `versionCode` and `versionName` in `app/build.gradle.kts`, and run `./gradlew assembleRelease`.
Keep that key: a release signed with another key cannot be installed over an older one.

Install on a phone with USB debugging: `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

## Status

The cloud calls (login, status, shortcuts, start, pause, resume, return to dock, levels) were checked against one
real robot (model `r2469x`, a Dreame L10s Ultra Gen 2), and the app has been used on one Android phone.
Other models may need different numbers in `dreame_bridge.py`.
Not read from the robot yet: detergent, mop pad, tank filter and wiper (shown as "non disponibile").
There is no release APK; build it yourself (above). The app is not signed for the Play Store.

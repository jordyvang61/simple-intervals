# Simple Intervals

A simple interval timer for Android. No ads, no account, no internet access.

**[Download the latest version](https://github.com/jordyvang61/simple-intervals/releases/latest)** (Android 8 or newer)

<p>
  <img src="docs/setup.png" width="240" alt="Setup screen with two intervals, Skipping and Rest up">
  <img src="docs/interval-1.png" width="240" alt="Green running screen counting down the first interval">
  <img src="docs/interval-2.png" width="240" alt="Blue running screen counting down the second interval">
</p>

## What it does

- Chimes at the end of each interval, then moves on to the next and repeats.
- Any number of intervals, each with its own length and name.
- Stops after a time you set, or runs until you stop it.
- Keeps going with the screen off or while you use other apps.
- Fills the screen with a different colour for neighbouring intervals, so you can tell them apart at a glance.
- Optional starting countdown, 3-2-1 beeps and vibration.

The notification shows the countdown and lets you pause, resume and stop:

<img src="docs/notification.png" width="405" alt="Green notification with the countdown and a Pause button">

## Install

1. On your phone, download the `.apk` file from the [latest release](https://github.com/jordyvang61/simple-intervals/releases/latest).
2. Open it. Android will ask you to allow installs from your browser or file manager.
3. Allow it, then tap **Install**.

Android may warn you because the app doesn't come from the Play Store. Updates aren't automatic: download the new version and open it, and your settings are kept.

## Privacy

The app collects nothing. It doesn't ask Android for internet permission, so it can't send anything anywhere. The only permission it asks you for is notifications, and the timer works without it.

## Build it yourself

You need Windows, PowerShell 7, JDK 17, and an Android SDK with platform 35 and build-tools 35.0.0. The app is plain Java with no libraries and no Gradle.

```powershell
./build.ps1 -Jdk <path to JDK> -Sdk <path to Android SDK>
```

The first build creates its own signing key, so your build can't be installed over the released one without uninstalling that first.

## Licence

[MIT](LICENSE)

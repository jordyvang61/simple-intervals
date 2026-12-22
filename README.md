<div align="center">

<img src="docs/icon.svg" width="112" alt="">

# Simple Intervals

**A clean, simple interval timer for Android.**<br>
No ads. No account. No internet access.

[![Latest version](https://img.shields.io/github/v/release/jordyvang61/simple-intervals?label=version&style=flat-square&color=5BD66F&labelColor=30363D)](https://github.com/jordyvang61/simple-intervals/releases/latest)
![Android 8 or newer](https://img.shields.io/badge/Android-8%2B-6FB7FF?style=flat-square&labelColor=30363D)
[![MIT licence](https://img.shields.io/badge/licence-MIT-C9A2FF?style=flat-square&labelColor=30363D)](LICENSE)

[![Download for Android](https://img.shields.io/badge/Download_for_Android-5BD66F?style=for-the-badge&logo=android&logoColor=0B0D0E)](https://github.com/jordyvang61/simple-intervals/releases/latest)

<br>

<img src="docs/app-setup.png" width="30%" alt="Main screen with two intervals: Skipping for 1:00 and Rest up for 0:30">&nbsp;&nbsp;
<img src="docs/app-running.png" width="30%" alt="Green screen counting down Skipping, with 0:48 left">&nbsp;&nbsp;
<img src="docs/app-settings.png" width="30%" alt="Settings screen with four sounds: Wood, Glass, Water and Steel">

</div>

## Why I made this

I wanted a simple interval timer: one that moves through work and rest on its own and chimes at every change, so I never have to touch my phone mid-workout. Everything I tried was clunky, low quality, or full of ads, upsells and account sign-ups.

So I made my own with Claude Opus 5.6. It's simple, modern, polished and completely free.

## How it works

1. **Set your intervals**, such as 1 minute of skipping and 30 seconds of rest.
2. **Choose when to stop**, or let it run until you stop it.
3. **Press Start.** It chimes at every change and repeats.

It works for workouts, stretching, studying or anything else you do in turns.

## Features

- **Any number of intervals**, each with its own name and length
- **Big, colourful countdown** you can read from across the room
- **Four sound sets**, so you always know what's next without looking
- **Runs in the background**, even with the screen off
- **Optional extras:** a starting countdown, 3-2-1 beeps and vibration

You can also pause, resume and stop from the notification:

<div align="center">
<img src="docs/screen-notification.png" width="420" alt="Green notification showing Skipping, 0:46 left, and a Pause button">
</div>

## Sounds

Every set plays the same short tunes on a different material. Tap the gear to hear them and pick one.

| Set | Sounds like | Good for |
|---|---|---|
| **Wood** | A warm marimba | Almost anything |
| **Glass** | Soft, glowing bells | Stretching, yoga, quiet rooms |
| **Water** | Light, playful droplets | Something fun and unobtrusive |
| **Steel** | A bright, punchy bell | Noisy gyms, outdoors, over music |

There are four interval tunes, and the same one never plays twice in a row unless you only have one interval. The countdown builds up to each one, and the finish gets a little flourish. The sounds are all original and made in code, so there are no audio files.

## Install

1. On your phone, open the [latest release](https://github.com/jordyvang61/simple-intervals/releases/latest) and download the file ending in `.apk`.
2. Open the file. If Android asks, allow installs from your browser or file manager.
3. Tap **Install**.

> [!NOTE]
> Android may show a warning because the app isn't from the Play Store.
> Updates aren't automatic. To update, install the newer version over the old one. Your settings are kept.

## Privacy

The app collects nothing. It has no internet permission, so it can't send your data anywhere. The only permission it asks for is notifications, and the timer works without it.

## For developers

<details>
<summary><b>Build it yourself</b></summary>

<br>

The app is plain Java, with no libraries and no Gradle. You need Windows, PowerShell 7, JDK 17, and the Android SDK with platform 35 and build-tools 35.0.0.

```powershell
./build.ps1 -Jdk <path to JDK> -Sdk <path to Android SDK>
```

The first build creates its own signing key. Android treats it as a different developer's app, so uninstall the released version before installing yours.

</details>

Found a bug or have an idea? [Open an issue](https://github.com/jordyvang61/simple-intervals/issues).

## Licence

Free to use, change and share under the [MIT licence](LICENSE).

<div align="center">

<img src="docs/icon.svg" width="112" alt="">

# Simple Intervals

**A clean, simple interval timer for Android.**<br>
No ads. No accounts. No upsells.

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

I wanted to set my work and rest times, press Start and put my phone down. I should be able to tell when to stop and when to go again just by listening.

Most of the timers I tried were either clunky to use or buried the basics under a pile of workout features I didn't need. I wanted something simple that still felt like someone had put some care into it.

So I made my own with Claude Opus 5.6. I spent a lot of time getting the little things right, especially the chimes. When you hear them every thirty seconds, it matters how they sound.

## How it works

1. **Set your intervals**, such as 1 minute of skipping and 30 seconds of rest.
2. Set **Stop after** for a timed session, or switch it off to keep repeating.
3. **Tap Start.** The timer repeats your intervals and chimes at every change.

Need a break? Tap **Pause**, then **Resume** to pick up where you left off or **Stop** to end the session.

## Features

- **Any number of intervals**, each with its own name and length
- **Big, colourful countdown** you can read from across the room
- **Four sound sets**, so you always know what's next without looking
- **Runs in the background**, even with the screen off
- **Optional cues** include a starting countdown, 3-2-1 beeps and vibration

You can also pause, resume and stop from the notification.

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

Simple Intervals works offline and saves your intervals and settings on your phone. Notification permission is optional. The timer works without it.

## For developers

<details>
<summary><b>Build it yourself</b></summary>

<br>

The app is plain Java, with no libraries and no Gradle. You need Windows, PowerShell 7, JDK 17, and the Android SDK with platform 35 and build-tools 35.0.0.

```powershell
./build.ps1 -Jdk "C:\path\to\jdk-17" -Sdk "C:\path\to\android-sdk"
```

You can also set `JAVA_HOME` and `ANDROID_HOME` and run `./build.ps1`. The script runs the timing and sound tests, builds `Intervals.apk` and verifies the signature. It creates a local test key on the first run. Keep that key private. A local build signed with your own key can't update the published APK.

</details>

Found a bug or have an idea? [Open an issue](https://github.com/jordyvang61/simple-intervals/issues).

For a fasting timer with a guide to each stage, try [Simple Fasting](https://github.com/jordyvang61/simple-fasting).

## Licence

Free to use, change and share under the [MIT licence](LICENSE).

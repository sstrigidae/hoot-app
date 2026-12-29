<div align="center">

# 🦉 Hoot

**A fast workout tracker and an addiction recovery tracker in one offline Android app.**

![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![No internet permission](https://img.shields.io/badge/internet-not%20used-c0392b)

[**Download APK**](../../releases/latest) · [Українською](README.uk.md)

<img src="screenshots/today.png" width="240" alt="Today: body map and sets">
<img src="screenshots/addiction.png" width="240" alt="Addiction: current streak and statistics">
<img src="screenshots/urge.png" width="240" alt="Urge timer with triggers">

</div>

## Why

Log a set in a few taps. When an urge hits, open the app, wait it out and do a set instead. No account, no ads, no analytics.

## Workouts

- **186 exercises** with animated figures, grip and stance drawings and the muscles each one works
- **Body map** that colours what you trained in the last 1, 3, 7, 14 or 30 days
- Weight, reps and timed holds, with personal records
- Your own exercises, calendar, weekly streak and charts
- A feed of past workouts

<div align="center">
<img src="screenshots/picker.png" width="190" alt="Exercise picker">
<img src="screenshots/exercise.png" width="190" alt="Pull-up: figure, muscles and grip">
<img src="screenshots/muscles.png" width="190" alt="Muscle close-up">
<img src="screenshots/calendar.png" width="190" alt="Workout calendar">
<br>
<img src="screenshots/workouts.png" width="190" alt="Past workouts">
<img src="screenshots/charts.png" width="190" alt="Sets per week">
</div>

## Addiction recovery

- Current and best streak, clean days, relapses over 7 and 30 days
- **"I feel an urge"**: a 10 minute timer, triggers, then one answer: it passed or I relapsed
- Built-in and your own triggers
- Relapse calendar, period lengths and simple conclusions such as the most common trigger and time
- Ready presets, each with its own pixel owl, or your own name

<div align="center">
<img src="screenshots/relapse-charts.png" width="240" alt="Relapse charts">
</div>

## How to use

1. **Add a set:** tap *Add set*, pick an exercise, set weight and reps, save. Long-press an exercise to see how to do it.
2. **Track an addiction:** switch to the *Addiction* tab and add one from the list.
3. **When an urge hits:** tap *I feel an urge*. Afterwards choose *It passed* or *I relapsed*.
4. **Keep a copy:** *Settings → Data* saves a JSON backup. CSV import and export are there too.

English and Ukrainian, switchable in Settings.

## Install

1. Download the APK from [Releases](../../releases/latest) on your phone (Android 12 or newer).
2. Open it and allow installing from this source.

## Your data

- Stored on the phone. The app has no internet permission.
- Android's own backup may copy it to your Google account, if you have that turned on.
- A backup file you export is **not encrypted** and contains your whole history.

## Build

Needs JDK 17 and the Android SDK.

```bash
./gradlew assembleDebug            # app/build/outputs/apk/debug/
./gradlew testDebugUnitTest lintDebug
```

Kotlin, Jetpack Compose, Material 3, Room, DataStore.

---

Hoot is a personal project. It is not medical advice; if an addiction is hurting you, talk to a professional.

[MIT license](LICENSE)

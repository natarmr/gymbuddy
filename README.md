# Ascend

**Ascend** is a native Android workout app that coaches your form from the camera or a video, and counts your sets hands-free by voice. Everything runs on your phone — no video leaves the device.

- **Trainer:** pick one of 16 basic workouts, film a set (or upload a clip), and get on-device pose tracking, a **Correct / Wrong** verdict, and one short spoken correction after each rep.
- **Spotter:** say *"Squats, 2 sets, 30 reps, 25kg"*, hear a 3-second countdown, say *"Go"*, and get counted out loud through every set, with your reps and weight saved to a daily log.

## Install on Android

**[Download Ascend APK](https://github.com/natarmr/gymbuddy/releases/download/v0.1.0/ascend-debug.apk)** (Android 9+, ~141 MB) — or browse [all releases](https://github.com/natarmr/gymbuddy/releases). Open the downloaded file on your phone and allow installation from your browser/files app. Grant camera/microphone permissions when prompted.

See the **[User Guide](docs/USER_GUIDE.md)** for [Trainer](docs/USER_GUIDE.md#trainer), [Spotter](docs/USER_GUIDE.md#spotter), [Language & voice settings](docs/USER_GUIDE.md#language--voice-settings), and [Privacy & safety](docs/USER_GUIDE.md#privacy--safety).

## How Sarvam products are used

| Sarvam product | What Ascend does with it |
|---|---|
| **Bulbul v4 Pro** (TTS) | Speaks short form corrections, Spotter rep counts, and "Go"/"Set done". Voice, language, and pace are selectable; WAVs are cached so most cues play offline. |
| **Saaras v4** (STT) | Transcribes Spotter voice setup and "Go"/"Stop" commands. Audio is transcribed on demand and not stored. |
| **Token Factory — `deepseekv4.1-flash-1214`** | Optionally verifies a completed rep from local angles only (e.g. elbow/body-line/head height for push-ups, knee/hip/torso lean for squats) and returns structured JSON with what was right, what was wrong, and one correction. Never receives frames or video, and never blocks the rep counter. |

Your Sarvam key is kept in `.env` locally (gitignored) and stored encrypted on-device; it is never committed or printed in diagnostics. See [Powered by Sarvam](docs/USER_GUIDE.md#language--voice-settings).

## Build (dev)

Requires JDK 21 and the Android SDK (`local.properties`):

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

For model/query details see [docs/ML_MODELS.md](docs/ML_MODELS.md); for the full specification see [docs/HERACLES_ANDROID_PLAN.md](docs/HERACLES_ANDROID_PLAN.md).

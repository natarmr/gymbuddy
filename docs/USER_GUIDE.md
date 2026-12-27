# Ascend — User Guide

Ascend is a native Android workout app with two ways to train: **Trainer** (camera or video form coaching) and **Spotter** (hands-free voice rep counting).

## Getting started

Open the app to the Welcome screen and choose **Trainer** or **Spotter**. The gear icon in the top-right opens [Language & voice settings](#language--voice-settings).

## Trainer

1. Pick one of the 16 basic workouts (Squat, Bicep Curl, Push-up, Overhead Press, Plank, Lunge, Deadlift, Hip Thrust, Calf Raise, Pull-up, Tricep Dip, Bent-over Row, Side Plank, Sit-up, Shoulder Press, Front Raise).
2. Choose **Record form** to use your camera, or **Upload video** to analyze a clip from your gallery.
3. For camera: stand side-on inside the dashed guide so your full body fits. For floor exercises, fit shoulders to heels.
4. As you finish reps, Ascend shows your rep count, phase, and a **Correct / Wrong** verdict with one short correction spoken aloud.
5. **Diagnostics** in the top bar shows frame rate and performance details; redacted diagnostics can be exported from the Progress tab.

Video uploads are analyzed on-device: a progress bar shows how far along the analysis is, and leaving mid-analysis asks for confirmation before cancelling. **No video ever leaves your phone.**

## Spotter

1. Tap the **mic** button and say your workout, sets, reps and weight — for example: **"Squats, 2 sets, 30 reps, 25kg"**.
2. Ascend counts down **3, 2, 1**, then asks you to say **"Go"** (or tap GO).
3. It counts reps out loud up to your target and says **"Set done"**. Rest, say **"Go"** again for the next set.
4. Say **"Stop"** anytime during a set to finish early; Ascend records the reps completed. You can also use **Pause**, **Finish set**, or **Finish workout** buttons.
5. When all sets are done, **Today's log** and the session summary show every set, reps, weight, and any early stops.

Voice commands work in your selected language (English "go"/"stop", Hindi "जाओ"/"रुको", and equivalents in the other supported languages).

## Language & voice settings

Available from the gear on the Welcome screen:

- **Speech language:** all 11 Sarvam languages (English, Hindi, Bengali, Gujarati, Kannada, Malayalam, Marathi, Odia, Punjabi, Tamil, Telugu).
- **Bulbul model:** `bulbul:v4-pro`, `bulbul:v4-flash`, or `bulbul:v3`.
- **Voice:** pick from the voices Sarvam provides for that model, or enter a custom voice tag.
- **Test voice** plays a localized sample so you can confirm the chosen language and voice before a workout.

The selected language and voice apply across Trainer cues, Spotter counts, and voice commands. Speech pace is set for workout pacing and can be adjusted in the advanced Settings page under Progress.

## Privacy & safety

- **Camera and video stay on-device.** Whole-body pose detection and form rules run locally; no frames or video are uploaded.
- **Microphone is used only when you start a Spotter voice command.** Spoken commands are transcribed by Sarvam Saaras and are not stored; your set history is saved only on your phone.
- Only rep numbers and exercise-relevant angles are sent to the cloud form verifier — never frames, video, or audio.
- Feedback is general form guidance only — not diagnosis, treatment, or injury prevention.
- **Spotter is a voice counter, not a physical spotter.** Use safety rails or a human spotter for heavy sets.

*Powered by Sarvam.*

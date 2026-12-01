---
paths:
  - "app/**"
---

# Android code rules

## Layout

| Path | What goes there |
|---|---|
| `app/src/main/java/com/orcun/tercuman/` | Activity, pipeline stages (`Listener`, `Asr`, `Translator`, `NeuralVoice`, `Speaker`), `ModelStore` |
| `app/src/test/java/com/orcun/tercuman/` | JVM unit tests for pure logic (no Android classes) |
| `app/src/main/res/layout/activity_main.xml` | Split screen: `trHalf`, control bar, `arHalf` |
| `app/src/main/res/values/strings.xml` | Turkish UI strings (move hard-coded strings here when you touch them) |

## Standards

- Kotlin, plain Views, no Compose and no AppCompat unless an issue decides otherwise.
- Every pipeline stage keeps a fallback or a timeout (`withTimeoutOrNull`). A new stage without one fails review.
- Heavy work off the main thread: ASR on `asrThread`, TTS generation on its own dispatcher, downloads on IO.
- Pure decisions (language routing, text cleanup, prompt building, number and price formatting) live in Kotlin
  `object`s without Android imports and get a test in `app/src/test`.
- `MainActivity` is already 460 lines. New features go in their own class; do not grow the Activity.
- Debug-only behaviour goes behind `BuildConfig.DEBUG` (see `debugHook`). Add a hook for every new feature that the
  `device-verifier` agent must drive without touching the screen.
- Log pipeline events with tag `Tercuman` in the existing format (`heard`, `translated`, `neural tts`), because
  `tools/phone_test.sh` and `tools/eval/run_eval.sh` parse them.
- Keep `-Xlambdas=class` in `app/build.gradle.kts` (sherpa-onnx JNI callback).

## Verification

`./gradlew testDebugUnitTest assembleDebug`, install on the phone, then the `device-verifier` agent. Desktop and
emulator numbers do not count as evidence.

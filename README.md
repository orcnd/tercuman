# Tercüman TR-AR

[![ci](https://github.com/orcnd/tercuman/actions/workflows/ci.yml/badge.svg)](https://github.com/orcnd/tercuman/actions/workflows/ci.yml)

An offline conversation translator for Android, built for a trip to Dubai: Turkish ⇄ Arabic and Turkish ⇄ English.

The screen is split in two: Turkish on top, the other person's language (Arabic or English) at the bottom. Speak or
type and the app writes what it heard on that language's half, writes the translation on the other half, and reads the
translation aloud. The bottom half follows the other person: when they speak English it switches to English, when they
speak Arabic it switches to Arabic (tap its title to switch by hand). After a one-time setup everything runs on the
phone with no internet.

## How it works

```
hold to talk → GTCRN noise filter → Whisper small int8 (speech → text, detects TR/AR/EN)
    → Arabic only: Moonshine base ar (re-transcribes, better on Gulf phrasing)
    → ML Kit on-device translation (TR ⇄ AR, TR ⇄ EN)
    → Supertonic 3 neural TTS (TR/AR/EN, streamed) or Google TTS → speaker
```

- **Language detection:** Whisper detects the language. If it guesses another language (Azerbaijani for Turkish,
  Persian or Urdu for Arabic), the text decides (Arabic script → AR, Turkish letters → TR, otherwise the other
  person's language) and the audio is decoded again with that language forced (`LangRouting.route`). The `Dil`
  button forces TR, AR or EN when detection misbehaves.
- **Voice (`🔈` button):** Supertonic 3 female or male voice, or Google's offline voices. Supertonic is warmed up in
  the background when the app starts; on a Galaxy S20 FE speech starts about 1 s after translation.
- **Push to talk:** hold the big button at the bottom while speaking, let go to translate. Pressing it stops the
  phone's voice, so the app never hears itself.
- **Noise filter:** GTCRN cleans the clip; it is mixed with the raw audio, which recognised better than the
  filtered audio alone in our tests.
- **Face-to-face mode (`⇅`):** turns the Turkish half 180°, so with the phone flat on a table each
  person reads their own half.
- **Arabic is Modern Standard Arabic,** not the Emirati dialect. MSA is understood everywhere in the Gulf; a
  dialect model is a possible later step (see below).

## Setup on the phone (once, on Wi-Fi)

1. Install the APK (`app/build/outputs/apk/release/app-release.apk`). Allow "install unknown apps" for the file
   manager or browser you open it with.
2. Open the app and tap **Hazırla**. It downloads the speech and voice models (~660 MB) and the translation packs
   (~90 MB).
3. Only if you choose the Google voice: the app opens the TTS settings to download the Turkish, Arabic and English
   voices.
4. Turn on airplane mode and test: the status line should say "Hazır".

## Build

```
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
./gradlew testDebugUnitTest assembleRelease
```

The release build is signed with the debug key so it can be sideloaded.

## Parts

| File | Role |
|---|---|
| `PushToTalk.kt` | Records 16 kHz audio while the talk button is held |
| `CleanAudio.kt` | GTCRN noise filter and a Silero VAD speech check (sherpa-onnx) |
| `Asr.kt` | Whisper small int8 (sherpa-onnx 2.0.3) with TR/AR/EN detection; Moonshine for Arabic |
| `Translator.kt` | ML Kit translate, TR ⇄ AR and TR ⇄ EN |
| `NeuralVoice.kt` | Supertonic 3 TTS (sherpa-onnx), streamed to AudioTrack |
| `Speaker.kt` | Android TTS fallback, picks an installed offline voice |
| `ModelStore.kt` | Downloads Whisper, Moonshine and Supertonic files from Hugging Face (with retries) |
| `Conversation.kt` | Queue of clips and typed text: recognise, translate, speak |
| `MainActivity.kt` | Split screen and the talk button |

## Later: a natural Gulf Arabic model

The translator is one class, so it can be swapped for a fine-tuned small LLM (Gemma 4 E2B with LoRA, trained on
Kaggle TPU v5e-8 with Tunix) once there is TR ⇄ Gulf Arabic data and a native speaker to check the output.

## License

The app's code is under the [MIT License](LICENSE). The models it downloads have their own licences:

| Model | Licence | Free software? |
|---|---|---|
| Whisper small | MIT | yes |
| Silero VAD | MIT | yes |
| GTCRN noise filter | MIT | yes |
| Supertonic 3 | code MIT, weights probably OpenRAIL-M (being checked) | weights: no |
| Moonshine base ar | Moonshine Community License, non-commercial | no |
| ML Kit translation | Google terms, closed source | no |

The F-Droid build will only use free parts by default and will ask before downloading a non-free model.
See [the distribution plan](.claude/skills/tercuman/references/distribution.md).

## Status and contributing

Work is tracked in [GitHub issues](https://github.com/orcnd/tercuman/issues): milestone `v0.2-dubai` (now) and
`v1.0-product` (F-Droid release). The code is written with Claude Code; the project's process lives in `.claude/`.

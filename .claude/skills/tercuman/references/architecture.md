# Architecture

Native Android, Kotlin, plain Views (no Compose, no AppCompat), minSdk 26, targetSdk 35, arm64 only.
Package `com.orcun.tercuman`. Inference through **sherpa-onnx 2.0.3** (AAR in `app/libs`, fetched by
`tools/fetch_deps.sh`), translation through **ML Kit** (`com.google.mlkit:translate:17.0.3`).

## Pipeline

```
Talk button held ─▶ AudioRecord 16 kHz ─▶ whole clip (+300 ms tail) ─▶ jobs Channel (one at a time)
   PushToTalk.kt       (press stops any speech)                    │
                                                                   ▼
                     CleanAudio.kt: GTCRN noise filter, 50/50 mix with raw; Silero VAD only checks "any speech?"
                                                                   ▼
                     Asr.kt: Whisper small int8, language = auto ─▶ LangRouting.route
                       TR/EN → Whisper text;  AR → Moonshine base ar re-transcribes
                                                                   ▼
                     Translator.kt: ML Kit (TR⇄AR, TR⇄EN)          │
                                                                   ▼
                     speak(): NeuralVoice (Supertonic 3, streamed AudioTrack)  ── fail/timeout ─▶ Speaker (Google TTS)
                       skipped if the button is already held again; 🔊 replays
```

Why push-to-talk (#24, 2026-12-01): with continuous listening the mic was muted while the phone spoke and for 250 ms
after, and a reply that started in that window lost its first word. Desktop checks showed the VAD and Whisper keep
the first word in quiet audio. The owner chose push-to-talk: the clip is never cut, there is no mute window, and
the owner decides when the phone listens. Continuous listening would need echo cancellation (WebRTC AEC3); notes in
issue #24.

Noise filter, larger check (round 9, 28 sentences, street and babble at 0 to 30 dB, 280 clips, mean CER): raw
0.324, mix 0.3 0.319, mix 0.5 0.322, mix 0.7 0.320. The mix matters little on average; the 7 sentence result below
overstated it. The app now picks the mix per clip from an SNR estimate (`Clip.snrDb`): 0.7 under 15 dB, 0.3 above,
CER 0.311 on the same clips (fitted on them, so treat it as a default to re-check on phone recordings).

Noise filter: GTCRN alone made Whisper worse on the desktop check (CER at 5 dB street noise 0.39 → 0.71), a 50/50
mix with the raw clip made it better in street noise (0.39 → 0.28) and about equal in babble. 38 ms per second of
audio on the Mac. Debug builds dump `u-<t>-raw.wav` and `u-<t>-mix50.wav` per clip and accept `--ef denoise 0..1`,
so the mix can be tuned on real recordings.

## Files

| File | Role |
|---|---|
| `MainActivity.kt` | Split-screen UI only: buttons, partner-language labels, permission, debug hooks; implements `Conversation.Ui` |
| `Conversation.kt` | Job queue (clips and typed text, one at a time), noise filter, ASR, translation, speaking, replay; pressing talk stops speech |
| `TranslationEngine.kt` | `TranslationEngine` interface and `TranslationChain` (engines in order, 3 s timeout each except the last, fallback on error/blank/timeout) |
| `MlKitEngine.kt` | ML Kit engine (proprietary; `full` flavour only once flavours exist) |
| `VoiceOutput.kt` | Supertonic neural voice with Google/system TTS fallback, time limits, warm-up, voice mode |
| `Setup.kt` | What is missing (models, translation packs, system voices) and the one-time download |
| `Transcript.kt` | Renders one half's log (labels, bold translations, direction marks) |
| `Wav.kt` | 16-bit PCM WAV reader for the debug WAV hook (pure, unit-tested) |
| `PushToTalk.kt` | Records while the button is held, plus a 300 ms tail; a press during the tail continues the clip |
| `Clip.kt` | Pure clip rules: max 28 s, tail, too-short taps, filter mix (unit-tested) |
| `CleanAudio.kt` | GTCRN noise filter (sherpa-onnx `OfflineSpeechDenoiser`) mixed with raw, Silero VAD speech check; raw on failure |
| `Asr.kt` | Whisper (auto language, re-decode forced when the guess is not TR/AR/EN) + Moonshine for Arabic |
| `Lang.kt` | `Lang` enum (TR/AR/EN, locale, rtl) and `LangRouting` (pure: route, junk filter), unit-tested |
| `NeuralVoice.kt` | Supertonic 3 via `OfflineTts`, `generateWithConfigAndCallback` streamed to `AudioTrack`, warm-up |
| `Speaker.kt` | Android TTS (prefers `com.google.android.tts`), picks an installed offline voice |
| `ModelStore.kt` | Model files: names, exact byte sizes, Hugging Face URLs, download with 3 retries |
| `res/layout/activity_main.xml` | Split screen: `trHalf` (top), control bar, `arHalf` (bottom, reused for AR and EN) |

Log lines: `translated A->B: <text>` (parsed by scripts, keep the format) and `translation engine=<name> ms=<n>
fallback=<bool>`.

## Models (downloaded on first run into `filesDir`)

| Model | Size | Source | Licence | Why |
|---|---|---|---|---|
| Whisper small int8 (sherpa) | ~375 MB | `csukuangfj/sherpa-onnx-whisper-small` | MIT | Good Turkish, language ID for tr/ar/en; base/tiny too weak, turbo too slow on SD865 |
| Moonshine base ar quantized (2026-02-27) | ~141 MB | `csukuangfj2/sherpa-onnx-moonshine-base-ar-quantized-2026-02-27` | Moonshine Community (non-commercial) | ~0.1 s, better on Gulf phrasing than Whisper small |
| Supertonic 3 int8 (2026-05-11) | ~145 MB | `csukuangfj2/sherpa-onnx-supertonic-3-tts-int8-2026-05-11` | MIT | One natural voice model for TR, AR, EN (31 languages), 10 voices; sid 5 = F1, 0 = M1 |
| GTCRN (`gtcrn_simple.onnx`) | 0.5 MB | bundled in `assets/` (sha256 in `tools/fetch_deps.sh`) | MIT | Noise filter for push-to-talk clips, mixed 50/50 with raw (see above) |
| Silero VAD v6.3 | 2 MB | bundled in `assets/` (sha256 in `tools/fetch_deps.sh`) | MIT | Checks a clip holds speech before Whisper (no cutting since push-to-talk); same onset timing as v5 on the desktop check, newer model is tuned for phone audio |
| ML Kit TR, AR (+EN built in) | ~30 MB each | Google Play services | Google terms | Fast, free, offline; quality only fair |

## Measured on the phone (S20 FE, 2026-12-01)

- Whisper + routing per sentence: 0.8-3.6 s (2-4 s audio). Model load 2.8 s.
- Language detection: 8/8 on synthetic test sentences, live English also detected.
- ML Kit translation: 0.1-0.3 s.
- Supertonic 3, 4 steps, warm: first audio after 0.75-1.8 s, generation ≈ 1× real time. Cold first call 16-23 s, so
  the app warms it up in the background at start (warm-up of three languages took 23 s).
- Desktop (M2) reference: Supertonic RTF 0.25 with 8 steps; Whisper small ~1 s per sentence.

## Decisions and why

- **Whisper decides the language, not a separate LID model:** one pass gives text and language; a second forced pass
  only when the guess is outside TR/AR/EN.
- **Latin text without Turkish letters goes to the partner language** (EN when the partner is English, else TR), so
  Azerbaijani/Dutch guesses land correctly.
- **Moonshine for Arabic:** on the same samples it fixed "وين تبي تروح" where Whisper small failed; costs ~0.1 s.
- **ML Kit for v0.1:** shipped in hours; fair quality ("How much discount of this dress is?"). Planned swap to an
  on-device LLM.
- **Supertonic 3 over Google voices:** more natural; Google kept as fallback and as a choice. Kizagan-TTS (VoxCPM2
  fine-tune, 2B params, ~5 GB, PyTorch/GPU) cannot run on the phone. Nabra-82M, Kokoro and Piper produced no audio
  with the sherpa-onnx 2.0.3 Python wheel (espeak lexicon errors) and were not pursued.
- **`-Xlambdas=class`** in `app/build.gradle.kts` is required: sherpa-onnx's JNI calls the TTS callback as
  `invoke([F)Ljava/lang/Integer;`, which Kotlin 2 invokedynamic lambdas do not have (crash: `NoSuchMethodError … ExternalSyntheticLambda0.invoke`).
- **Theme `Theme.Material.Light.NoActionBar` + `fitsSystemWindows`:** the dark theme made hints invisible; Android 15
  edge-to-edge put content under the system bars.
- **`launchMode="singleTop"`** so debug intents reach the running activity (`onNewIntent`).

## Gotchas

- `refreshReadiness()` must not overwrite status while setup runs (`settingUp` flag).
- Google voices are only checked when the Google voice mode is selected.
- `adb shell am start --es text '…'`: quote for the device shell; apostrophes break it.
- The phone's media volume drives the neural voice (`USAGE_MEDIA`); a muted phone sounds like a bug.

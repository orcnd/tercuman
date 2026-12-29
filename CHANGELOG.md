# Changelog

## v0.2.0-beta.1 (2026-12-29)

Pre-release from branch `round-18-factory-method`, not merged to `main`. Signed with the debug key (sideload only).

- One push-to-talk button per speaker with a GTCRN noise filter, level meter and haptics.
- Long sentences kept whole; spoken prices with a lira estimate and a dirham rate setting.
- Show big, clear, phrasebook, one-tap answers and a price pad for the other person, address cards for taxis.
- Saved history and share as text, low volume warning, first-run guide, text size, sunlight mode.
- Offline self-test, per-turn timing line, correct the last recognised sentence, Dubai place name repair.
- Translation warm-up and an answer cache; about screen with privacy note and model licences.
- Warnings when the phone is short of memory or recognition runs far slower than normal.

## v0.1 (2026-12-01)

- Offline loop on the phone: Silero VAD, Whisper small (TR/AR/EN detection), Moonshine for Arabic, ML Kit
  translation, Supertonic 3 voice with Google TTS fallback, mic muted while speaking.
- Split screen with automatic partner language (AR/EN), face-to-face mode, typing on both halves, replay.
- One-tap setup with download retries.

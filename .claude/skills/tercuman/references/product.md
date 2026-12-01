# Product

## Why it exists

The project started for a trip to Dubai. The owner wants to talk with an
Arab, and in practice with the many English-speaking workers there, without a shared language and without relying
on mobile data. Phone translators exist, but they need the network for good quality, show text in one direction at a
time, and make the other person reach for the phone. Tercüman is built for one person and one phone, and for the
moment of a real conversation.

## Users

- **Speaker (owner):** Turkish only, holds the phone, wants to talk hands-free and read what the other person said.
- **Counterpart:** Arabic (Gulf dialect or MSA) or English speaker, never installs anything, reads the bottom half or
  listens to the phone.

## Situations to design for

| Situation | What matters |
|---|---|
| Taxi | Destination names (Burj Khalifa, Dubai Mall, Deira), prices in dirhams, noise from the road |
| Shop / souk | Prices, numbers, bargaining, short back-and-forth turns |
| Restaurant | Menu words, allergies, the bill |
| Hotel | Check-in, room problems, times |
| Directions on the street | Left/right/straight, landmarks, metro stations |
| Pharmacy / emergency | Symptoms, medicine names; correctness over speed |

## Principles

1. **Two people, one phone.** The screen is shared: Turkish on top for the owner, the other language at the bottom
   for the counterpart; face-to-face mode turns the owner's half so the phone can lie flat on a table.
2. **Push to talk.** Hold the big button at the bottom while speaking, let go to translate; the language is
   detected. Pressing stops whatever the phone is saying. (Changed from continuous listening on 2026-12-01: it lost
   first words while the phone spoke, #24.) Other buttons only override (forced language, typing, replay).
3. **Say what was understood.** Always show the recognised text next to the translation, so a wrong recognition is
   visible before it causes a wrong translation.
4. **Natural voice, fast.** Speech should start within about 1-2 s after the translation; a robotic but instant
   fallback beats silence.
5. **Offline, private.** Nothing leaves the phone during a conversation.
6. **Readable at arm's length.** Translations are large and bold; labels are small and grey.

## Features

| Area | Have (v0.1) | Next |
|---|---|---|
| Input | Push-to-talk (one big button), noise filter, typing on both halves | Hands-free mode with echo cancellation (AEC3) as an option |
| Recognition | Whisper small (TR/EN, language ID), Moonshine (AR) | Gulf-Arabic fine-tune; number/price post-processing |
| Translation | ML Kit TR⇄AR, TR⇄EN | On-device LLM (Gemma 4 E2B) for natural phrasing, ML Kit as fallback |
| Voice | Supertonic 3 female/male, Google fallback | Per-language voice choice, speed control |
| Screen | Split screen, auto partner language, ⇅ face-to-face | "Show big" mode (one sentence full screen), clear conversation |
| Help |: | Offline phrasebook for Dubai (taxi, prices, food, pharmacy), tap to speak |
| Setup | One-tap download with progress and retries | Airplane-mode self-test, media-volume warning |

## Roadmap

- **v0.1 (done, 2026-12-01):** the full offline loop on the phone, three languages, neural voice.
- **v0.2 (before the trip, ~1 week of work):** better translation (on-device LLM with ML Kit fallback), phrasebook,
  clear/"show big" mode, volume warning, airplane-mode self-test, field log to review after the trip.
- **v0.3 (after the trip):** Gulf-Arabic translation fine-tuned on Kaggle TPU v5e-8 (Gemma 4 E2B + LoRA with Tunix,
  synthetic TR⇄Gulf data) and Gulf-accent ASR fine-tune; both only after a native speaker checks 100-200 samples.

## Success measures

- End-to-end time from end of speech to start of voice: target ≤ 4 s (now about 2.5-5 s).
- Recognition: the owner's Turkish is almost always right; Arabic and English mistakes visible on screen.
- Translation: the counterpart understands without a second try in most turns (log and review after the trip).
- Zero crashes or hangs during a conversation; every failure falls back.

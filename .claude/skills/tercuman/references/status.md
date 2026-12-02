# Status and handoff (2026-12-01)

## Factory (set up 2026-12-01)

- The demo is now run as a product through the factory in `factory.md`: GitHub repo `orcnd/tercuman` (private),
  issues in milestones `v0.2-dubai` (before the trip, first) and `v1.0-product` (F-Droid, after the trip),
  `/issue-start` and `/issue-stop`, `tools/gate.sh`, `tools/status.sh`, CI on every PR.
- Owner decisions: trip first, product after; GitHub Issues + PR; languages stay TR ⇄ AR/EN.
- 2026-12-01 (later): repo is public, MIT licence, distribution through F-Droid instead of Play Store. See
  `distribution.md` for what that rules out (ML Kit, prebuilt AARs, LiteRT-LM binaries) and the anti-features.
- The backlog below is mirrored as issues; the issues are the source of truth for order and scope from now on.

## In progress

- **#1 (branch `issue-1-extract-conversation-engine`, worktree `../tercuman-wt/issue-1`):** `MainActivity` split into
  `Conversation`, `Setup`, `VoiceOutput`, `Transcript`, `Wav`, and `TranslationEngine` / `TranslationChain` with
  `MlKitEngine` as the first engine. Debug extra `--es engine <name>`. 20 unit tests pass, debug APK builds.
  **Not yet checked on the phone**; next: device-verifier run, then gate, commit approval, PR.

- **#24 first word lost (branch `issue-24-continuous-listening`, stacked on #1):** the owner chose push-to-talk
  (2026-12-01): a big button at the bottom, held while speaking, 300 ms tail after release, press stops any speech.
  Continuous listening, the mute window and the VAD cutting are gone (`Listener`, `MicTimeline`, `AudioRing`
  removed). Clips go through `CleanAudio`: GTCRN noise filter mixed 50/50 with raw (desktop CER check in
  architecture.md), Silero VAD v6.3 only to reject clips with no speech. 28 unit tests pass, debug APK builds,
  **not committed, not yet checked on the phone**. Next: install, owner holds and talks in TR/AR/EN, pull
  `files/utterances` raw/mix pairs, tune `--ef denoise`; then device-verifier, gate, commit approval, PR.

## Improvement rounds (2026-12-02, owner asked for a 5 hour loop; branches `round-<n>-<slug>`, stacked)

- **Round 1 `round-1-two-buttons`:** two push-to-talk buttons at the bottom, 🎤 Türkçe and 🎤 عربي/English. The
  owner's button forces Turkish, the partner's limits detection to AR/EN (`LangRouting.forcedFor`, `routePartner`),
  so a partner clip can never be read as Turkish and the Azerbaijani/Persian guess plus re-decode is gone. Level
  meter above the buttons, haptic tick on press and release. Debug hook `--es side owner|partner`. 32 tests.
  Desktop: forced TR decode 2.33 s vs auto 2.51 s for three sentences; the gain is fewer misdetections, not speed.

- **Round 2 `round-2-full-sentences-prices`:** #25 fixed: Whisper streams get `max_tokens_per_second=15`
  (sherpa-onnx default 6 cut the end off 3 of 3 fast Turkish sentences on the desktop check; 15 gave all 3 whole).
  #9 first cut: pure `Numbers` finds prices in digits (Western or Arabic-Indic, 1.250 / 12,50) and number words
  (TR, EN, AR incl. و/ب prefixes) next to dirham/AED/TL/USD/EUR; after each translation a large 💰 line on the
  Turkish half shows e.g. "40 AED ≈ 480 TL". 💱 button sets the lira rate (prefs, offline). 41 tests.

- **Round 3 `round-3-show-and-phrases`:** #5: ⛶ on each half shows its latest translation full screen (white on
  black, auto-sized, RTL for Arabic, ⇅ to turn it, 🔊 replay); 🗑 clears both halves. #4: 📖 phrasebook, 42 phrases in
  8 situations (`assets/phrasebook.tsv`, TR/AR/EN, Arabic checked by the translation-reviewer agent, 8 rows reworded;
  native check still open); a tap shows it on both halves and speaks it in the partner language. Review fixes for
  rounds 1-2: each clip keeps the side it was pressed with (a quick switch of speaker mislabelled clips), the
  second talk button is ignored while one is held, prices: "5 bin dirhem" = 5.000, "İki yüz elli" = 250, spoken
  ranges ("beş on lira") keep the last value, "AED on arrival" is not a price. 47 tests.

- **Round 4 `round-4-history-share-volume`:** the conversation is saved on the phone (`files/history.tsv`, newest
  200 entries, escaped TSV) and restored on start; 🗑 now opens a menu: share as text (Android share sheet) or
  clear screen and saved history. #6 first half: a warning in the status line when media volume is off or under a
  fifth of max, at start and each time the phone speaks (the airplane self-test is still open). 52 tests.

- **Round 5 `round-5-self-test`:** #6 second half: one ⋯ menu (share, clear, dirham rate, self-test) replaces the
  clear and rate buttons. "Kendini sına" speaks one TR, AR and EN sentence with Supertonic into memory, resamples to 16 kHz, hears
  it through the noise filter and Whisper (auto language) and translates it; report per language with times,
  similarity and whether the phone was really offline. Debug hook `--ez selftest true` logs `selftest report`.
  Desktop round trip: language right 3/3, TR and EN text exact, AR one letter off (Moonshine runs on the phone).
  57 tests.

- **Round 6 `round-6-guide-text-size`:** six step first-run guide (again from ⋯), text size choice for both
  halves (4 sizes, saved). Review fixes for rounds 3-5: a speak call queued before a talk press never plays
  (`VoiceOutput` epoch, `NeuralVoice` cancelled check), phrases go through the job queue, a neural timeout no
  longer cuts other speech, capital English words ("FIFTY SIX DIRHAMS") and Turkish ("KIRK ALTI") parse, big view
  shrinks to 12 sp for long text, 🔊 works for restored history, history trims without rewriting on every add and
  escapes carriage returns, self-test passes cancellation through. 60 tests.

- **Round 7 `round-7-dubai-glossary`:** pure `Glossary` repairs Dubai names Whisper mishears, fuzzy over 1 to 4
  glued words, keeping Turkish endings ("Burj Kalifane" -> "Burj Khalifa ne", "Abud Habib'e" -> "Abu Dhabi'ye",
  "Noel kartı" -> "Nol kartı"), 24 places, TR and EN only, applied after recognition and logged (`glossary:`).
  Desktop: 18 place sentences read by macOS voices, Whisper got 14 names wrong, the glossary fixes 10; misses:
  "Molov dej mi rejc", "Gord Solca", Sharjah heard as Arabic script, "gold su kindera". No change to any of 100+
  eval and phrasebook sentences (unit test). 65 tests.

- **Round 8 `round-8-partner-quick-replies`:** a row of one-tap answers on the other person's half, in their
  language (yes, no, OK, one moment, I don't know, not available, follow me, thank you): the Turkish meaning is
  shown and read to the owner at once, no recognition or translation. A price pad lets a seller type the price;
  the owner sees and hears "Fiyat: 45 dirhem." with the lira line. Answers and their Turkish are hand written
  (`QuickReplies`). 67 tests.

- **Round 9 `round-9-adaptive-filter`:** noise filter mix chosen per clip from an SNR estimate (0.7 in heavy noise,
  0.3 in quiet); 280 clip desktop sweep in architecture.md (adaptive CER 0.311 vs fixed 0.5 at 0.322, a small gain).
  Debug `--ef denoise -1` returns to adaptive. Review fixes for rounds 6-8: the glossary no longer turns "şarj aleti"
  into Sharjah, "no card" into "Nol card" or "Dera" into Deira (names under 6 letters must match exactly), keeps
  written endings on correctly heard names, never spans a comma; the price pad reads "1,500" as 1500. 70 tests.

- **Round 10 `round-10-timing-a11y`:** after each turn the status shows a timing line (recognition, translation,
  time until the voice starts; also logged as `timing`), so slow steps are visible in the field. Every emoji-only
  control has a Turkish TalkBack description. Android lint: 0 errors, 51 warnings (styling, hardcoded strings;
  backup is already off, so history never goes to a cloud backup). 72 tests.

- **Round 11 `round-11-correct-and-repeats`:** "✎ Son duyulanı düzelt" (first item in ⋯) opens the newest
  recognised sentence for editing and translates the corrected text, for when Whisper gets a word wrong. Whisper
  loops ("Teşekkürler. Teşekkürler. Teşekkürler.", a phrase three or more times in a row) are cut to one copy
  before translation (`Repeats`), a guard for the higher token limit of round 2; no eval or phrasebook sentence
  changes. 76 tests.

- **Round 12 `round-12-screen-contrast`:** the screen stays on for 3 minutes after the last talk, translation or tap,
  then may sleep; "Güneş modu" in ⋯ switches both halves to black on white for sunlight (saved). Review fixes for
  rounds 9-11: the loop cleanup no longer touches digits or number words ("beş sıfır sıfır sıfır" stayed 5000 only
  after the fix), needs 5 copies of a word or 4 of a phrase so emphasis stays, keeps the last punctuation; the
  timing line says "toplam" (until the translation is ready, synthesis not included); TalkBack reads the live
  language and voice settings; the price pad accepts "5." and ".5". 78 tests.

- **Round 13 `round-13-address-cards`:** "🚕 Adres kartları" (first item in ⋯): the owner saves places (name and
  address, e.g. from the hotel's card); a tap shows a full screen card for the driver: "من فضلك خذني إلى: / Please
  take me to:" and the place. Saved in preferences, offline, newest first, same name replaces. 81 tests.

- **Round 14 `round-14-polish`:** last review (rounds 12-13) found no real bug; its three notes are fixed: loop
  cleanup treats a phrase as a number only when every word is one ("bir şey bir şey ..." is cut again), the price
  pad reads ".500" as 0.5, saved places are compared after cleaning. The comparison page of all rounds is in
  `docs/rounds/index.html`. 81 tests. Next: install round 14 on the phone, run the self-test in airplane mode,
  real conversations with both buttons, then the owner decides what goes to `main`.

- **Round 15 `round-15-warm-cache`:** all four translation directions are run once in the background when the app
  is ready (logged as `translation warm-up`), so the first real sentence does not pay ML Kit's model load. The
  chain keeps the newest 200 answers by (first engine, direction, text): a repeated question or phrase is answered
  at once (`Translated.cached`); failures are not cached and `prefer` bypasses old entries. Release APK builds
  (55.5 MB, debug-key signed for sideloading). 86 tests.

- **Round 16 `round-16-about-licences`:** "ℹ Hakkında ve lisanslar" in ⋯: version, the privacy promise (nothing
  leaves the phone during a conversation, history stays local) and every model with its role and licence, marked
  when not free; a unit test keeps it in step with the README licence table. versionName 0.1 -> 0.2-dev. 88 tests.

- **Round 17 `round-17-review-rate-age`:** review fixes for rounds 14-16: the self-test always asks the engines
  (`useCache = false`), so a second run cannot pass on a cached answer; fallback answers are not cached; the
  engine log line says `cached=`. The 💰 line reminds when the dirham rate is 3 or more days old (rate date saved
  with it). 91 tests.

## Done (v0.1, verified on the phone)

- Offline loop works end to end on the S20 FE: continuous listening, TR/AR/EN detection, ML Kit translation,
  Supertonic 3 voice with Google fallback, mic muted while speaking.
- Split screen with automatic partner language (AR/EN), ⇅ face-to-face, typing on both halves, replay, voice switch.
- One-tap setup: Whisper + Moonshine + Supertonic (~660 MB) with retries, ML Kit packs; all installed on the phone.
- 9 unit tests (`LangRoutingTest`) pass. Debug APK with hooks is installed on the phone; release APK builds.
- The owner tested live English speech: "How can I go to Abdabi?" → "Abdabi'ye nasıl gidebilirim?", Turkish voice
  started 0.75 s after translation.

## Not done / known problems

1. **Translation quality is the weakest link** (ML Kit): e.g. "Bu elbisenin fiyatı ne kadar, indirim yapar
   mısınız?" → "How much discount of this dress is?". Highest-value next step.
2. Arabic recognition is imperfect on synthetic speech ("كم سعر" → "كي لو متر سعر"); Gulf dialect only partly covered.
3. Supertonic cold start 16-23 s (hidden by background warm-up, but a sentence spoken in the first ~20 s after launch
   falls back to slow speech or Google). Under load the first chunk can take ~5 s.
4. No phrasebook, no "show big" mode, no clear-conversation button, no volume warning, no airplane-mode self-test.
5. `app/libs/*.aar` is git-ignored and fetched by `tools/fetch_deps.sh` (also in CI).

## Next actions (in order)

1. **On-device LLM translation:** Gemma 4 E2B (Apache 2.0) through LiteRT-LM / MediaPipe LLM Inference on the S20 FE
   (8 GB). Prompt for natural, short, spoken MSA/English; keep ML Kit as fallback and on timeout (> ~3 s). Measure
   tokens/s on the phone before committing to it; compare 20 travel sentences side by side with ML Kit.
2. Phrasebook (offline list of ~40 Dubai phrases by situation, tap to speak in AR or EN).
3. "Show big" mode, clear button, media-volume check before speaking, airplane-mode self-test in setup.
4. Field log: store heard/translated pairs locally (opt-in) to review after the trip.
5. After the trip: Gulf Arabic fine-tune on Kaggle TPU v5e-8 (see `product.md` roadmap v0.3).

## Owner's preferences (from the conversation)

- Talks to the agent in Turkish; wants quality TTS and STT ("kaliteli olsun") and natural translation ("doğal").
- Asked for English as a third language; asked to look for the newest models and research before choosing.
- Asked whether Kaggle TPU (20 h/week v5e-8) can train a natural translation model: yes in principle, but the
  bottleneck is TR⇄Gulf-Arabic data and a native-speaker check; no native speaker is available now.
- Wants the APK installed directly on the phone; enables wireless debugging and gives IP/port/pairing code when asked.

## Open questions for the owner

- Exact travel date (kept out of the public repo; the milestone due date is the planning date).
- Should conversations be logged on the phone for later review?

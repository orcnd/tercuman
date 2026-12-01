---
name: tercuman
description: Use for any work on Tercüman, the offline Android conversation translator in this repo (Turkish ⇄ Arabic and Turkish ⇄ English, voice in, voice out, split screen). Covers the product (who it is for, principles, roadmap), the on-device model pipeline (Silero VAD, Whisper, Moonshine, ML Kit, Supertonic 3), why each choice was made, measured speeds on the target phone, known problems, how to build, install on the phone over wireless adb and test. Read it before changing features, swapping models, planning the next version or picking up the work from another session.
---

# Tercüman

An offline voice translator for one Turkish traveller in Dubai. The phone sits between two people; each speaks their
own language; the app writes what it heard, writes the translation on the other person's half of the screen and reads
it aloud. No internet after a one-time setup.

**Start here when picking up the work:** read `references/status.md` (what is done, what is next, open questions),
then the reference that matches the task.

| Read | When |
|---|---|
| `references/product.md` | Deciding what to build: users, situations, principles, feature list, roadmap, success measures |
| `references/architecture.md` | Changing code or models: pipeline, files, model choices and why, measured numbers, gotchas |
| `references/operations.md` | Building, installing on the phone, debug hooks, test scripts, desktop model checks |
| `references/status.md` | Handoff: current state, next actions, open questions, the owner's preferences |
| `references/factory.md` | Process: issues, worktrees, checklist and evidence, gate, agents, CI, release |
| `references/distribution.md` | Open source and F-Droid: what is allowed, flavours, anti-features, submission |

Related project skills and agents: `tercuman-status` (where things stand), `translation-eval` (measure translation),
`release` (ship a build); agents `device-verifier` (phone check) and `translation-reviewer` (grade translations);
commands `/issue-start <n>` and `/issue-stop`.

## Product in one screen

- **User:** a Turkish speaker (the owner) on a trip to Dubai, who speaks neither Arabic nor much English. The other
  person is a taxi driver, shop keeper, waiter, hotel clerk or passer-by who speaks Arabic or English.
- **Promise:** say a sentence, hear it in the other language within about 4 seconds, with no network and no setup on
  the other person's side.
- **Screen:** top half Turkish, bottom half the other person's language (Arabic or English, follows whoever spoke last;
  tap its title to switch). Each half shows what was heard (🎤), typed (✍️) and translated (↪). Control bar: language
  mode (Oto/TR/AR/EN), voice (Kadın/Erkek/Google), ⇅ face-to-face (turns the Turkish half 180°). A big push-to-talk button at the very bottom: hold, speak,
  let go.
- **Pipeline:** held mic clip → GTCRN noise filter (50/50 with raw) → Silero VAD speech check → Whisper small
  (detects TR/AR/EN) → Moonshine Arabic for Arabic → ML Kit translation → Supertonic 3 neural voice (Google TTS
  fallback) → speaker. Pressing the button stops speech.

## Rules that hold across sessions

1. **Offline first.** Every step of a conversation runs on the phone. Network is allowed only in the one-time setup
   (model downloads). Never add a cloud API to the conversation path.
2. **Never block the conversation.** Each stage has a fallback or a time limit: neural voice → Google voice; a stuck
   voice engine times out; failed downloads retry. A slow model is worse than a slightly worse fast one.
3. **Measure on the real phone** (Galaxy S20 FE, SM-G780G, Snapdragon 865, 8 GB, Android 13). Desktop and emulator
   numbers do not transfer; the emulator is unusable on the owner's 8 GB Mac.
4. **Arabic output is Modern Standard Arabic** until a Gulf-dialect model is validated by a native speaker. Do not
   claim dialect output without that check.
5. **Language:** code, comments and repo docs in English; UI strings and chat with the owner in Turkish (Arabic and
   English strings on the bottom half).
6. **Model licences:** prefer MIT/Apache. The Arabic Moonshine model is non-commercial (fine for personal use); flag it
   if the app is ever distributed.
7. Keep `LangRouting` pure and unit-tested; run `./gradlew testDebugUnitTest` before installing.
8. **Two milestones.** `v0.2-dubai` (trip, personal, sideload) comes first; `v1.0-product` (Play Store, TR ⇄ AR/EN)
   after the trip. Product-only work (keystore, store listing, licence swaps) waits unless the owner moves it.
9. **Work through the factory** (`references/factory.md`): one GitHub issue, one worktree, a checklist with evidence,
   `tools/gate.sh` before a PR.

# Distribution: open source and F-Droid

Decided 2026-12-01: the repo is public under MIT and v1.0 ships on the **F-Droid main repo**. Until then, signed APKs
go to GitHub releases (users can follow them with Obtainium). Research notes below were gathered on 2026-12-01 from
F-Droid docs and fdroiddata recipes; re-check before the merge request.

## What F-Droid rules out

| Current part | Problem for F-Droid | Plan |
|---|---|---|
| ML Kit translate | Proprietary Google binary, flagged NonFreeDep + Tracking; rejected | `fdroid` flavour without it. Bergamot (Firefox Translations models, MPL-2.0) for TR⇄EN and AR⇄EN, TR⇄AR by pivot through EN, as Firefox does. Precedent: Offline Translator (`dev.davidv.translator`), GPL-3.0, builds bergamot from source |
| sherpa-onnx AAR from GitHub releases | Libraries must be built from source or come from a trusted Maven repo | `sherpa_onnx` srclib, build the AAR in the recipe (precedent: Anti-Vocale `com.antivocale.app`); build onnxruntime from its srclib and point `SHERPA_ONNXRUNTIME_LIB_DIR` / `_INCLUDE_DIR` at it to be safe |
| LiteRT-LM / MediaPipe for Gemma | Google Maven binaries; LiteRT-LM repo ships closed `.so` files | **llama.cpp** as a git submodule with a Gemma 4 E2B GGUF (`ggml-org/gemma-4-E2B-it-GGUF`). Precedents: Ramblr, TypeAssist, Agora |
| Moonshine base ar weights | Moonshine Community licence (non-commercial): not free | Optional, opt-in download with consent text and the `NonFreeAssets` anti-feature, or replace (issue #10) |
| Supertonic 3 weights | Weights are probably OpenRAIL-M (use restrictions); only sample code is MIT. Verify | Same as Moonshine, or a free TTS (Piper, MMS, Kokoro via sherpa-onnx) |
| Model downloads from Hugging Face | Usually tagged `NonFreeNet` (SherpaTTS, Whisper apps) | Accept the tag, or host models on our own GitHub release assets (issue #13) |
| Android system TTS fallback | Fine as a fallback | Keep |

Free and fine: Whisper (MIT), Silero VAD (MIT), GTCRN noise filter (MIT), Gemma 4 (Apache 2.0, released 2026-04-02), Bergamot models (MPL-2.0),
kotlinx-coroutines (Apache 2.0).

## Flavours

- `full`: what the owner uses in Dubai (ML Kit fallback allowed). Sideload and GitHub releases.
- `fdroid`: only free parts, built from source. This is the only flavour F-Droid sees.

`TranslationEngine` (issue #1) is the seam: ML Kit lives only in `src/full/`, Bergamot and llama.cpp in `src/main/`.

## Submission checklist (v1.0)

1. Fastlane metadata in this repo: `fastlane/metadata/android/{en-US,tr-TR}/` with `title.txt`,
   `short_description.txt` (≤ 80 chars), `full_description.txt`, `images/icon.png`, `images/phoneScreenshots/`,
   `changelogs/<versionCode>.txt`.
2. Tags match `versionName` (`v1.0`), `versionCode` increases every release.
3. Decide reproducible builds before the first release (`AllowedAPKSigningKeys` + `binary:` URL). Without them
   F-Droid signs with its own key and users cannot cross-update from GitHub APKs.
4. Recipe in a fork of fdroiddata: `metadata/com.orcun.tercuman.yml` with srclibs (sherpa_onnx, onnxruntime),
   NDK version, `scandelete` for vendored binaries, `AutoUpdateMode: Version`, `UpdateCheckMode: Tags`.
5. Local check with the fdroidserver container: `fdroid readmeta`, `rewritemeta`, `lint`, `build`.
6. Merge request with the "New App" template. Expect a review queue of a month or more; native-heavy recipes
   take longer. Anti-features to declare honestly: `NonFreeNet`, and `NonFreeAssets` while Moonshine or
   Supertonic are offered.

## IzzyOnDroid

Not an option: its inclusion policy rejects apps written fully or partly with generative AI tools and apps that
integrate LLMs, and caps APKs around 30 MB.

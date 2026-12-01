---
paths:
  - "tools/**"
  - "app/src/main/java/com/orcun/tercuman/ModelStore.kt"
  - "app/src/main/java/com/orcun/tercuman/Asr.kt"
  - "app/src/main/java/com/orcun/tercuman/NeuralVoice.kt"
  - "app/src/main/java/com/orcun/tercuman/Translator.kt"
---

# Model rules

- A new or swapped model needs four facts in `references/architecture.md` before it merges: size on disk, source
  URL, licence, and a speed measured on the S20 FE (load time and per-sentence time).
- Licence gate: MIT, Apache 2.0, MPL 2.0 or BSD is fine everywhere. A non-free model (non-commercial, OpenRAIL-M,
  Moonshine Community, Supertonic weights) is allowed in `v0.2-dubai`; for F-Droid it must be optional, opt-in with
  consent text, and listed as the `NonFreeAssets` anti-feature, or replaced. See `references/distribution.md`.
- Libraries: the `fdroid` flavour may only use free libraries built from source or from Maven Central with a free
  licence. No Google ML Kit, Play Services, Firebase, MediaPipe or LiteRT-LM prebuilt binaries there.
- `ModelStore` keeps exact byte sizes; a size mismatch means a re-download, so update the size with the URL.
- Translation changes are compared with `translation-eval` (same sentence set, old vs new) and the result table is
  posted on the issue. One good sentence is not evidence.
- Desktop checks (`tools/*.py`) are for screening candidates only. Run Python with
  `uv run --no-project --with sherpa-onnx --with numpy python -I tools/<script>`.
- Large files (models, WAVs, eval outputs) never go in git. Put them in `/models/` or the scratchpad.

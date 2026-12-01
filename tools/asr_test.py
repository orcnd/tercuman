# Desktop check of the speech-to-text path (mirror of Asr.kt).
# uv run --no-project --with sherpa-onnx --with numpy python -I tools/asr_test.py <whisper-small dir> <wav dir>
"""Mirror of Asr.kt: Whisper small int8, auto language, re-decode when not tr/ar."""
import sys, time, wave, re
import numpy as np
import sherpa_onnx

M = sys.argv[1]; W = sys.argv[2]

def rec(lang):
    return sherpa_onnx.OfflineRecognizer.from_whisper(
        encoder=f"{M}/small-encoder.int8.onnx", decoder=f"{M}/small-decoder.int8.onnx",
        tokens=f"{M}/small-tokens.txt", language=lang, task="transcribe", num_threads=4)

recs = {"": rec(""), "tr": rec("tr"), "ar": rec("ar")}
arabic = re.compile(r"[؀-ۿݐ-ݿﭐ-﷿ﹰ-﻿]")

def run(r, samples):
    s = r.create_stream(); s.accept_waveform(16000, samples); r.decode_stream(s)
    return s.result.text.strip(), getattr(s.result, "lang", "")

for line in open(f"{W}/index.txt"):
    name, voice, ref = line.strip().split("|")
    with wave.open(f"{W}/{name}.wav") as w:
        samples = np.frombuffer(w.readframes(w.getnframes()), dtype=np.int16).astype(np.float32) / 32768
    t = time.time()
    text, lang = run(recs[""], samples)
    l = lang.strip("<|>").lower()
    redo = l not in ("tr", "ar")
    if redo:
        l = "ar" if arabic.search(text) else "tr"
        text, _ = run(recs[l], samples)
    print(f"{name} ({len(samples)/16000:.1f}s audio, {time.time()-t:.2f}s) detected={lang!r} -> {l}{' (redo)' if redo else ''}\n   ref: {ref}\n   got: {text}")

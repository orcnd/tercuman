# Desktop comparison of TTS candidates (Supertonic 3 works; espeak-based ones fail with the 2.0.3 wheel).
# uv run --no-project --with sherpa-onnx --with numpy --with soundfile python -I tools/tts_compare.py <models dir> <out dir>
"""Generate the same sentences with each candidate TTS, report speed (RTF) and save WAVs."""
import sys, time, os
import numpy as np, soundfile as sf, sherpa_onnx as so

T = sys.argv[1]; OUT = sys.argv[2]; os.makedirs(OUT, exist_ok=True)
S = {
    "tr": "Merhaba, en yakın metro istasyonu nerede? Burj Khalifa'ya gitmek istiyorum.",
    "ar": "مرحباً، كم سعر هذا القميص؟ المحطة قريبة، امشِ مستقيماً ثم انعطف يميناً.",
    "en": "Hello, where is the nearest metro station? I want to go to the Burj Khalifa.",
}

def run(name, tts, text, gen=None):
    t = time.time()
    if gen is None:
        a = tts.generate(text, sid=0, speed=1.0)
    else:
        a = tts.generate(text, gen)
    dt = time.time() - t
    dur = len(a.samples) / a.sample_rate
    sf.write(f"{OUT}/{name}.wav", np.array(a.samples), a.sample_rate)
    print(f"{name:32s} audio {dur:4.1f}s  gen {dt:4.2f}s  RTF {dt/max(dur,1e-3):.2f}")

def cfg(model, threads=4):
    return so.OfflineTtsConfig(model=so.OfflineTtsModelConfig(**model, num_threads=threads))

# Supertonic 3: one model, three languages
st = f"{T}/sherpa-onnx-supertonic-3-tts-int8-2026-05-11"
sup = so.OfflineTts(cfg({"supertonic": so.OfflineTtsSupertonicModelConfig(
    duration_predictor=f"{st}/duration_predictor.int8.onnx", text_encoder=f"{st}/text_encoder.int8.onnx",
    vector_estimator=f"{st}/vector_estimator.int8.onnx", vocoder=f"{st}/vocoder.int8.onnx",
    tts_json=f"{st}/tts.json", unicode_indexer=f"{st}/unicode_indexer.bin", voice_style=f"{st}/voice.bin")}))
print("supertonic speakers:", sup.num_speakers)
for lang, text in ([] if '--skip-sup' in sys.argv else S.items()):
    for sid, tag in [(0, "M1"), (5, "F1")]:
        g = so.GenerationConfig(); g.sid = sid; g.speed = 1.0; g.num_steps = 8; g.extra = {"lang": lang}
        run(f"supertonic3-{lang}-{tag}", sup, text, g)

# Nabra (Arabic, Kokoro-based)
nb = f"{T}/nabra-82m-arabic-int8"
nab = so.OfflineTts(cfg({"kokoro": so.OfflineTtsKokoroModelConfig(model=f"{nb}/model.int8.onnx", voices=f"{nb}/voices.bin",
    tokens=f"{nb}/tokens.txt", data_dir=f"{nb}/espeak-ng-data", lang="ar")}))
try:
    run("nabra-ar", nab, S["ar"])
except ZeroDivisionError:
    print("nabra-ar failed")

# Kokoro English
kk = f"{T}/kokoro-int8-en-v0_19"
kok = so.OfflineTts(cfg({"kokoro": so.OfflineTtsKokoroModelConfig(model=f"{kk}/model.int8.onnx", voices=f"{kk}/voices.bin",
    tokens=f"{kk}/tokens.txt", data_dir=f"{kk}/espeak-ng-data", lang="en-us")}))
try:
    run("kokoro-en", kok, S["en"])
except ZeroDivisionError:
    print("kokoro-en failed")

# Piper Turkish
for v in ["fahrettin", "fettah"]:
    d = f"{T}/vits-piper-tr_TR-{v}-medium"
    pt = so.OfflineTts(cfg({"vits": so.OfflineTtsVitsModelConfig(model=f"{d}/tr_TR-{v}-medium.onnx",
        tokens=f"{d}/tokens.txt", data_dir=f"{d}/espeak-ng-data")}))
    run(f"piper-tr-{v}", pt, S["tr"])

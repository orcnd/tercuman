# Desktop check of the Arabic Moonshine model.
# uv run --no-project --with sherpa-onnx --with numpy python -I tools/moonshine_test.py <moonshine dir> <wav dir>
import sys, time, wave
import numpy as np, sherpa_onnx
D, W = sys.argv[1], sys.argv[2]
r = sherpa_onnx.OfflineRecognizer.from_moonshine_v2(encoder=f"{D}/encoder_model.ort", decoder=f"{D}/decoder_model_merged.ort", tokens=f"{D}/tokens.txt", num_threads=4)
for line in open(f"{W}/index.txt"):
    name, voice, ref = line.strip().split("|")
    if voice != "Majed": continue
    with wave.open(f"{W}/{name}.wav") as w:
        x = np.frombuffer(w.readframes(w.getnframes()), dtype=np.int16).astype(np.float32)/32768
    t=time.time(); s=r.create_stream(); s.accept_waveform(16000,x); r.decode_stream(s)
    print(f"{name} {time.time()-t:.2f}s\n   ref: {ref}\n   got: {s.result.text.strip()}")

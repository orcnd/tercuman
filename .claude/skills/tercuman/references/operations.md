# Operations

## Build

```bash
tools/fetch_deps.sh                       # sherpa-onnx AAR (not in git) and Silero VAD
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
./gradlew testDebugUnitTest assembleDebug # debug build has the test hooks
./gradlew assembleRelease                 # app/build/outputs/apk/release/app-release.apk, signed with the debug key
```

Android SDK: `~/Library/Android/sdk` (platform 35, build-tools 35/36). Gradle 8.11.1 wrapper, AGP 8.7.3, Kotlin 2.0.21.
Kotlin compiles inside the Gradle daemon (`kotlin.compiler.execution.strategy=in-process` in `gradle.properties`),
because a separate Kotlin daemon fails to start on the 8 GB Mac. If Gradle's daemon itself dies, close the emulator
and re-run. `tools/fetch_deps.sh` caches the AAR in `~/.cache/tercuman`, so new worktrees copy it instead of
downloading 50 MB.

## Install on the phone (wireless debugging)

The owner's phone: Galaxy S20 FE (SM-G780G). IP and ports change each time wireless debugging is turned on; the
owner reads them from Settings › Developer options › Wireless debugging.

```bash
ADB=~/Library/Android/sdk/platform-tools/adb
$ADB pair <ip>:<pairing-port> <pairing-code>   # only when the Mac is not paired yet
$ADB connect <ip>:<connect-port>               # the port on the main Wireless debugging screen, not the pairing one
$ADB -s <ip>:<port> install -r -g app/build/outputs/apk/debug/app-debug.apk
```

mDNS discovery did not work on this network; ask the owner for the connect port.

## Debug hooks (debug builds only, `MainActivity.debugHook`)

```bash
# put a translation engine first (names: mlkit; more come with #3 and #20)
$ADB -s $P shell "am start -n com.orcun.tercuman/.MainActivity --es engine mlkit"
# run setup (downloads models)
$ADB -s $P shell "am start -n com.orcun.tercuman/.MainActivity --ez setup true"
# translate typed text as if typed on a half (lang = tr | ar | en)
$ADB -s $P shell "am start -n com.orcun.tercuman/.MainActivity --es lang tr --es text 'Merhaba, nasılsınız?'"
# feed a 16 kHz mono WAV as if it came from the microphone (file must be in the app's files dir)
$ADB -s $P shell "am start -n com.orcun.tercuman/.MainActivity --es wav /data/user/0/com.orcun.tercuman/files/wavs/s1.wav"
# watch the pipeline
$ADB -s $P logcat -d | grep -E ' Tercuman: (heard|translated|neural|TTS)|tts failed|setup failed'
```

Log lines: `heard <LANG> in <ms>: <text>`, `translated A->B: <text>`, `neural tts <lang>: <audio> ms audio, first
chunk <ms>, generated in <ms>`, `neural tts warm-up <ms>`, `TTS timed out`, `setup failed`.

## Test scripts (`tools/`)

| Script | Use |
|---|---|
| `make_test_wavs.sh <dir>` | Synthetic TR/AR/EN test sentences with macOS voices + `index.txt` |
| `phone_test.sh <serial> <dir>` | Pushes the WAVs to the phone, runs them through the app, prints the log lines |
| `asr_test.py` / `moonshine_test.py` | Desktop check of the recognition models (download model files first) |
| `tts_compare.py` | Desktop comparison of TTS candidates; writes WAVs to listen to |

Run Python with `uv run --no-project --with sherpa-onnx --with numpy [--with soundfile] python -I tools/<script>`.
Model archives: `https://github.com/k2-fsa/sherpa-onnx/releases/tag/asr-models` and `…/tag/tts-models`.

Synthetic voices are cleaner than real speech, so they overrate recognition; always also try live speech on the phone.
The emulator (Medium_Phone_API_36) boots but is too slow on an 8 GB Mac (model load 114 s, Google TTS ANRs).

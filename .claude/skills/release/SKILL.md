---
name: release
description: Use when the owner wants a Tercüman build to keep or share - "sürüm çıkar", "release", "APK ver", "telefona son sürümü kur", "Dubai sürümü", "F-Droid'e hazırla". Covers version bump, release APK, tag, GitHub release and, for v1.0, the F-Droid checklist.
---

# Release

Every step that publishes (tag push, GitHub release, fdroiddata merge request) needs the owner's approval in this session.

## v0.x (sideload, milestone v0.2-dubai)

1. On `main`, clean, CI green (`gh run list --branch main --limit 1`).
2. Bump `versionCode` (+1) and `versionName` in `app/build.gradle.kts`; add a section to `CHANGELOG.md` listing the
   merged issues (`gh issue list --state closed --milestone <m>`).
3. `JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew testDebugUnitTest assembleRelease`.
   The APK is signed with the debug key on purpose (sideload only).
4. Install on the S20 FE and have the `device-verifier` agent check the release build (no debug hooks: it checks
   launch, readiness and one manual sentence the owner speaks).
5. Commit "Release v<x>", tag `v<x>`, push, then
   `gh release create v<x> app/build/outputs/apk/release/app-release.apk --notes-file <changelog section>`.
6. Update `references/status.md` (installed version on the phone).

## Pre-trip build (once, before leaving)

All `v0.2-dubai` issues closed or explicitly moved. On the phone, in airplane mode: setup says "Hazır", one TR, one
AR and one EN sentence work, phrasebook opens, volume warning shows when muted. Keep the previous release APK on the
phone as a fallback.

## v1.0 (F-Droid, milestone v1.0-product)

Follow `references/distribution.md`. Blocked until: `fdroid` flavour builds with no Google binaries, sherpa-onnx
built from source, licence audit done (Moonshine/Supertonic opt-in or replaced), fastlane metadata in TR and EN,
reproducible-build decision. Then tag, GitHub release, and the fdroiddata merge request. Do not open the merge
request without the owner.

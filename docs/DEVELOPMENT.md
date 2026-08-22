# Development

## Prerequisites

- JDK 17+ (a JDK 21 works fine too — this was developed and tested against the JBR
  bundled with Android Studio). Android Studio itself is optional; this is a plain
  Gradle project.
- Android SDK, with `platforms;android-35` and a recent build-tools version.
  `sdkmanager` can install both, or install Android Studio and use its SDK Manager.
- No physical Rokid glasses needed for any of the above.

## First-time setup

1. Clone the repo.
2. Create `local.properties` in the repo root pointing at your Android SDK:
   ```
   sdk.dir=/path/to/Android/Sdk
   ```
   (Android Studio does this for you automatically if you open the project there.)
3. (Optional, only for signed release builds) See [SIGNING.md](SIGNING.md) to set up
   `keystore.properties`. Debug builds work without it.
4. (Optional, only to test the real assistant locally instead of `FakeAssistantEngine`)
   Set `ANTHROPIC_API_KEY` in your shell before building: `export ANTHROPIC_API_KEY=sk-ant-...`
   (or the PowerShell equivalent). Never commit this anywhere; it's read from the
   environment at build time only. See `AI_HANDOFF.md` → "LLM backend called directly
   from the phone" for why there's no proxy server.

## Build / test / run

```
./gradlew assembleDebug          # unsigned debug APK
./gradlew testDebugUnitTest      # unit tests
./gradlew lintDebug              # static analysis
./gradlew assembleRelease        # signed release APK (needs keystore.properties)
```

Install on a device/emulator:

```
./gradlew installDebug
```

Or just copy `app/build/outputs/apk/debug/app-debug.apk` anywhere and install it — the
debug build has no runtime dependency on Hi Rokid, Rokid glasses, or network access, so
it runs on any Android 9+ (API 28+) phone or emulator.

## What the app does right now

Launching it shows a single screen: a simulated Rokid HUD (a small monochrome-green
rectangle standing in for the RV101's display) plus buttons that exercise the whole
stack without any hardware:

- **Connect Glasses (simulated)** — drives `MockGlassesBridge` through its connect
  sequence.
- **Show HUD Message** / **Update Message In Place** — demonstrates opening vs.
  in-place-updating HUD content (`GlassesBridge.showHud` / `updateHud`).
- **Ask Assistant** — runs a canned response through `FakeAssistantEngine`, streamed
  word-by-word into the HUD, standing in for where a real LLM's token stream will go.
- **Show Home Status on HUD** / **Toggle Lights** — a mock Home Assistant room status
  (`MockHomeAssistantClient`), also pushed to the HUD.

## Architecture in one paragraph

Everything outside the `glasses/` package talks only to the `GlassesBridge` interface,
never to Rokid's SDK directly. `MockGlassesBridge` is a full simulation (no hardware);
`RokidGlassesBridge` wraps the real CXR-L SDK. `GlassesBridgeProvider` decides which one
the app gets, and defaults to the mock until hardware has been validated (see
[HARDWARE_ARRIVAL_CHECKLIST.md](HARDWARE_ARRIVAL_CHECKLIST.md)). Same pattern for
`AssistantEngine` (fake today, real LLM later) and `HomeAssistantClient` (mock today,
real REST/WebSocket client later). See [AI_HANDOFF.md](AI_HANDOFF.md) for the full
picture.

## CI

- Every PR and push to `dev`/`main`/`master` runs `.github/workflows/ci.yml`: compile,
  unit tests, lint, and an unsigned debug APK build (uploaded as a workflow artifact).
- Every push to `main` runs `.github/workflows/release.yml`: unit tests, a signed
  release APK, a GitHub Release with the APK attached, and (once configured) a Firebase
  App Distribution push. See [DISTRIBUTION.md](DISTRIBUTION.md).

## Branch strategy

`dev` for day-to-day work (feature/fix branches merge into it), `main` for releases
(triggers the release workflow), `master` kept as a synced mirror of `main`.

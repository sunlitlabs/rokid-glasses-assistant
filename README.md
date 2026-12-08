# Glint

Glint (repository `rokid-glasses-assistant`) is an Android phone app that will run a custom AI-assistant/HUD experience on Rokid
Display glasses (Rokid Glasses / RV101), built before the hardware itself arrives.

The phone does the thinking (assistant orchestration, speech, LLM access, Home
Assistant, notifications); the glasses are a lightweight wearable interface (HUD,
mic/camera, physical controls). See [docs/AI_HANDOFF.md](docs/AI_HANDOFF.md) for the
full architecture and current status.

## Status

Hardware testing. The Glasses Shell spike is under way (docs/SHELL_SPIKE_CHECKLIST.md).
See [docs/AI_HANDOFF.md](docs/AI_HANDOFF.md) for what's done and what's next, and
[docs/HARDWARE_ARRIVAL_CHECKLIST.md](docs/HARDWARE_ARRIVAL_CHECKLIST.md) for the day the
RV101 shows up.

## Quick start

```
git clone <this repo>
cd rokid-glasses-assistant
./gradlew assembleDebug
```

Install `app/build/outputs/apk/debug/app-debug.apk` on any Android 9+ (API 28+) phone —
no glasses, no Hi Rokid app, nothing else required. You'll get the HUD simulator screen;
see [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) for the full setup (JDK, Android SDK) and
what the demo buttons do.

## Repo layout

```
app/src/main/kotlin/com/sunlitlabs/rokidassistant/
  glasses/          GlassesBridge interface + MockGlassesBridge + RokidGlassesBridge
  assistant/         Claude backend (your own API key, entered in the app) plus a fake engine
  integrations/
    homeassistant/    Mock Home Assistant client
  ui/                Compose UI, including the HUD simulator
docs/                Architecture, setup, Rokid research, signing, hardware checklist
```

## Documentation index

- [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md) — local setup, build, run, test
- [docs/AI_HANDOFF.md](docs/AI_HANDOFF.md) — architecture, decisions, status, next tasks
  (written for a future AI/developer picking this up cold)
- [docs/ROKID_RESEARCH.md](docs/ROKID_RESEARCH.md) — everything discovered about the
  RV101 dev ecosystem, including ground truth pulled from decompiling the real SDK
- [docs/SIGNING.md](docs/SIGNING.md) — release signing identity, where secrets live,
  recovery
- [docs/VERSIONING.md](docs/VERSIONING.md) — how versionCode/versionName are generated
- [docs/DISTRIBUTION.md](docs/DISTRIBUTION.md) — how builds reach your phone, and why
- [docs/HARDWARE_ARRIVAL_CHECKLIST.md](docs/HARDWARE_ARRIVAL_CHECKLIST.md) — the day the
  glasses show up

## License

No license is granted. The source is public to read; all rights reserved.

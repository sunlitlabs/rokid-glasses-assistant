# AI Handoff

Written for whichever AI or developer picks this project up next, possibly with zero
prior context. Read this first; it links to everything else.

## What this project is

An Android phone app for Rokid Display glasses (Rokid Glasses / model RV101 — a
display-equipped, phone-paired AI glasses product, ~$699, launched ~IFA 2025 — not the
screenless "Rokid AI Glasses Style" and not the passive-AR "Rokid Max" line). The phone
runs the actual intelligence (assistant orchestration, speech, LLM calls, Home
Assistant, notifications); the glasses are treated as a lightweight wearable HUD +
mic/camera + physical-controls peripheral. Started 2026-08-21, before the physical
glasses arrived, specifically so development wouldn't stall waiting on hardware.

## Architecture pivot (2026-09-08)

The direction changed once real hardware arrived: instead of the phone only pushing HUD
JSON through Hi Rokid, the target is a **Phone Companion + Glasses Shell** platform —
the glasses behave like a Wear-OS-style companion device, with a real app running on the
glasses' own YodaOS-Sprite runtime instead of only a Hi-Rokid-rendered overlay. Full
rationale, assessment of what changes, and the phased plan live in the project memory /
planning doc from that session; the durable artifacts are:

- `docs/ROKID_RESEARCH.md` Part C — confirms `SessionType.CUSTOM_APP` needs no new SDK
  surface; it's the same `create()`/`connect()` flow as `CUSTOM_VIEW`, just a different
  `SessionConfig`.
- `docs/SHELL_SPIKE_CHECKLIST.md` — the gating feasibility questions (does CUSTOM_APP
  install+launch work, can the installed app claim HOME, can it reach the phone directly
  bypassing Hi Rokid, does it receive raw input events) that must be answered on real
  hardware before the real module split (`:protocol`, `:glasses-shell`) begins.
- The `:spike-shell` Gradle module — a throwaway probe for those questions, bundled into
  the Companion app's assets at build time (`app/build.gradle.kts`'s `copySpikeShellApk`
  task) and triggered via `RokidGlassesBridge.sideloadAndLaunch()` from a button in
  `MainScreen`.
- `assistant/AssistantConfig.kt` — the AI backend is now genuinely provider-configurable
  (`ASSISTANT_PROVIDER` build-time switch) rather than a single hardcoded fallback chain,
  per the new direction's "configurable AI provider" requirement.

`RokidGlassesBridge`'s existing `CUSTOM_VIEW`/Hi-Rokid-mediated path is **not abandoned**
— it becomes a permanent fallback tier (Hi Rokid must stay installed regardless, per the
hard constraint against ever replacing YodaOS or flashing firmware) and the bootstrap
mechanism the sideload spike itself uses.

## Update (2026-12-07)

- The repo is public and the app updates itself from GitHub Releases (`update/`).
- The Anthropic API key is entered in the app, never built in. Release builds are not
  shrunk.
- `GlassesBridgeProvider` uses the real Rokid bridge. Authorize and spike sideload work
  on hardware; see `SHELL_SPIKE_CHECKLIST.md`.

The section below is the earlier snapshot.

## Status at scaffolding (2026-08-21)

Foundation phase, freshly scaffolded, builds green, nothing hardware-tested yet:

- Repo created, private, on GitHub under the `sunlitlabs` org.
- Android project builds clean from a fresh checkout (`./gradlew assembleDebug`
  verified locally against JDK 21 + Android SDK, no IDE needed).
- `GlassesBridge` abstraction exists with a working `MockGlassesBridge` (8 passing unit
  tests) and a `RokidGlassesBridge` that's real code compiled against the real
  `com.rokid.cxr:client-l:1.1.1` SDK (verified by decompiling the actual AAR — see
  `docs/ROKID_RESEARCH.md` Part B) but has never run against hardware.
- Vertical slice works end-to-end in the simulator: launch → simulated HUD → connect →
  push a HUD message → update it in place → stream a fake assistant response onto it →
  show a mock Home Assistant status card.
- CI (`.github/workflows/ci.yml`) builds, tests, lints on every PR/push.
- Release pipeline (`.github/workflows/release.yml`) builds a signed release APK on
  every push to `main`, tags it, publishes a GitHub Release with the APK attached, and
  will also push to Firebase App Distribution once its two secrets are added (not yet
  done — needs the repo owner's Google account; see `docs/DISTRIBUTION.md`).
- Release signing key generated and stored only as GitHub Actions secrets, never
  committed. **This needs a durable backup outside GitHub — see `docs/SIGNING.md`,
  it is not automatically safe.**
- Phone install path: GitHub Releases + Obtainium, chosen over Firebase-only because it
  needed zero external account setup. See `docs/DISTRIBUTION.md` for the reasoning and
  the one-time phone-side setup.
- `AssistantEngine` has a real backend now: `ClaudeAssistantEngine` calls the Anthropic
  API directly from the phone (Haiku 4.5, streaming). API key is baked in at build time
  from a GitHub secret, same pattern as the signing secrets; falls back to
  `FakeAssistantEngine` automatically if the key's blank. See "LLM backend" below for
  why it's called directly from the phone rather than through a backend server.

## Architecture

```
app/src/main/kotlin/com/sunlitlabs/rokidassistant/
  RokidAssistantApp.kt      Application class; manual DI (3 lazy singletons, no framework)
  MainActivity.kt
  glasses/
    GlassesBridge.kt        The interface. Everything else in the app depends on this,
                             never on RokidGlassesBridge directly.
    MockGlassesBridge.kt    Full working simulation, default until hardware is validated
    RokidGlassesBridge.kt   Real CXR-L integration, untested against hardware
    GlassesBridgeProvider.kt  Picks Mock vs Rokid (currently hardcoded to Mock)
  assistant/
    AssistantEngine.kt      Interface + FakeAssistantEngine (canned, word-by-word stream)
  integrations/homeassistant/
    HomeAssistantClient.kt  Interface + MockHomeAssistantClient
  ui/
    theme/                  Compose theme (dark, HUD-green accent)
    hud/HudSimulator.kt     Renders whatever HudCard is "on screen" as a phone-sized
                             approximation of the RV101's monochrome HUD
    screens/                MainScreen (Compose) + MainViewModel
```

No DI framework (Hilt/Koin) — three lazily-created singletons in `RokidAssistantApp`
didn't justify one. No multi-module Gradle split — package-level separation inside a
single `app` module was simpler to set up and build, and the user explicitly asked to
avoid "enterprise architecture astronautics." Revisit both if the project outgrows this.

## Important decisions and why

- **GlassesBridge abstraction, Mock-first.** The whole point of starting before hardware
  arrives. Every glasses-touching feature must be added to the interface and implemented
  in both `MockGlassesBridge` and `RokidGlassesBridge`, never bolted onto UI/ViewModel
  code directly.
- **CXR-L over CXR-M.** CXR-L is confirmed self-serve (its Maven artifact is public,
  requires no special access); CXR-M may be business/enterprise-gated (unconfirmed). CXR-L
  is mediated through the Hi Rokid app rather than talking to the glasses directly —
  that's an accepted architectural dependency, not an oversight (see
  `docs/ROKID_RESEARCH.md`).
- **CUSTOMVIEW over CUSTOMAPP.** This project wants a lightweight HUD pushed from the
  phone, not a resident on-glasses app. `SessionType.CUSTOM_VIEW` is the right fit;
  `SessionType.CUSTOM_APP` (sideloading a real APK onto the glasses) is a real option the
  SDK supports if a future feature needs it, but nothing here uses it yet.
- **GitHub Releases over Firebase-only.** See `docs/DISTRIBUTION.md`. Both
  paths are wired; Firebase just needs account-level setup only the repo owner can do.
- **RokidGlassesBridge built from a decompiled AAR, not from secondhand docs.** The
  official portal (`open.rokid.com`) is a JS SPA that resisted automated research, and
  community docs, while useful, are reverse-engineered guesses. Downloading the real
  `client-l-1.1.1.aar` from `maven.rokid.com` and inspecting it with `javap` gave real
  class/method signatures, which is what `RokidGlassesBridge` actually compiles against.
  This resolved several of the community docs' open questions but not all — see
  `docs/ROKID_RESEARCH.md` Part B for exactly what's confirmed vs. still guessed.
- **LLM backend called directly from the phone, no proxy server.** Each user supplies
  their own API key, entered in the app and stored only on the phone, so there is no
  shared secret for a server to protect. Give the key a spend cap in the Anthropic
  Console in case the phone is lost. Also considered and rejected: authenticating
  via a Claude Pro/Max subscription login (OAuth, via Claude Code/Agent SDK) instead of
  a metered API key — technically possible and would draw from subscription quota
  instead of pay-per-token billing, but it still requires an always-on backend server
  (the Agent SDK isn't embeddable in an APK), brings a coding-agent tool harness that
  has to be locked down for a conversational use case, and the actual API cost for
  HUD-sized queries is low enough (fractions of a cent per query on Haiku 4.5) that the
  added infrastructure wasn't worth it for this use case. Photo/vision queries will cost
  meaningfully more per call than text (image tokens are heavier) — worth re-checking
  actual spend once that feature exists, rather than assuming it stays negligible.

## How to build

See `docs/DEVELOPMENT.md`. Short version: JDK 17+, Android SDK with `platforms;android-35`,
`./gradlew assembleDebug`. No physical glasses, no Hi Rokid app, no network access needed
for any of that.

## How releases work

See `docs/VERSIONING.md`, `docs/SIGNING.md`, `docs/DISTRIBUTION.md`. Short version: push
to `main` → CI builds + signs + tags + publishes a GitHub Release → Obtainium on the
phone notices and offers the update.

## Rokid SDK facts discovered (short version — full detail in ROKID_RESEARCH.md)

- Real Maven repo: `https://maven.rokid.com/repository/maven-public/`, artifact
  `com.rokid.cxr:client-l` (phone SDK, what this app uses). Also hosts `client-m`
  (possibly business-gated, more direct BLE/Wi-Fi connection, not used here).
- The SDK has two API surfaces in one AAR: a legacy callback-based `CXRLink`/
  `ExternalAppClient`, and a modern `CxrSessionManager`/`CxrSession` surface (coroutine/
  StateFlow-friendly). `RokidGlassesBridge` uses the modern one.
- CXR-L talks to the Hi Rokid app via AIDL, not to the glasses directly — Hi Rokid must
  be installed, logged in, and paired for any of this to work.
- `SessionType.CUSTOM_VIEW` pushes JSON HUD content; `SessionType.CUSTOM_APP` sideloads
  a real APK onto the glasses' own AOSP-based OS (YodaOS-Sprite).
- Camera access via CXR-L is snapshot-only (`takePhoto`) — no continuous video stream
  API was found at this layer.
- No documented/found API for the physical capture button or touch-bar gestures —
  `IGlassesEventListener` only has app-lifecycle-ish events (resumed/paused, wearing
  status, screen on/off, AI wake). `GlassesButton` in this codebase is a placeholder.

## Hardware assumptions baked into the code right now

- `minSdk 28` (CXR-L's own stated minimum).
- HUD is monochrome-green, small, text/line-oriented (`HudCard`: title + lines +
  footer) — matches the RV101's documented "glanceable data layer" character, but the
  exact CUSTOMVIEW JSON schema is unconfirmed (see
  `HudViewJson.kt`).
- `SessionConfig.glassesPackageName` is set to this app's own applicationId — a guess,
  flagged with `TODO(hardware)` in the code, because nothing in the SDK reveals the
  correct value for a CUSTOM_VIEW-only session with no on-glasses component.

## Outstanding unknowns that require physical hardware

All tracked with `TODO(hardware)` comments in `RokidGlassesBridge.kt`, and as a checklist
in `docs/HARDWARE_ARRIVAL_CHECKLIST.md`. Highlights:

1. Does `RokidGlassesBridge` actually connect end-to-end (auth → session → HUD render)?
2. What's the real CUSTOMVIEW JSON schema? (`HudViewJson.kt` follows CXR-M examples; unconfirmed.)
3. What's the correct `glassesPackageName` for a CUSTOM_VIEW session?
4. Is there any way to receive physical button/gesture events, or is that a hard limit?
5. Real display resolution — use `CxrSession.queryGlassesInfo()` rather than trusting
   either figure cited in research.
6. Battery/background-operation behavior with the phone screen locked.

## Next recommended tasks

1. Run `docs/HARDWARE_ARRIVAL_CHECKLIST.md` section 2 (authorize) and
   `docs/SHELL_SPIKE_CHECKLIST.md` (Glasses Shell feasibility spike) on real hardware —
   this session cannot self-verify hardware behavior; report results back so the module
   split (Phase 2 of the architecture pivot) can be scored go/amber/no-go.
2. Once the spike verdict is in: stand up `:protocol` and `:glasses-shell` modules, build
   the first functional milestone (notification listener + media session on the phone,
   connection status + notification card + media controls on the glasses).
3. Replace `MockHomeAssistantClient` with a real Home Assistant REST/WebSocket client
   (long-lived access token, entity queries/controls).
4. If/when photo→vision queries get built, measure real per-call cost before assuming
   it's negligible (see the LLM backend note above) — resize/compress images before
   sending, and consider capping query frequency if cost turns out to matter.

## Also worth doing when there's room

- Back up the release keystore outside of GitHub Actions secrets if that hasn't
  happened yet — see the top of `docs/SIGNING.md`, this is not automatic.
- Decide whether to enable Firebase App Distribution alongside GitHub Releases (needs
  the repo owner's Google account — see `docs/DISTRIBUTION.md`).
- Wake-word activation, streaming transcription, notification mirroring, calendar,
  navigation, camera→vision queries — all listed in the original project brief as
  future ideas, none started. Design so they layer on top of the existing interfaces
  (`GlassesBridge`, `AssistantEngine`) rather than requiring a rewrite.

## Claude bridge

Questions can go to `bridge/` (Claude Code with claude.ai connectors, read-only tools)
instead of the API. See `bridge/README.md`. Where it is hosted is not decided yet.

## Home app

Decided 2026-12-08: Rokid's launcher stays the default home app for now. What was learned,
for a possible future Hi Rokid replacement, is in [HI_ROKID_REPLACEMENT.md](HI_ROKID_REPLACEMENT.md).

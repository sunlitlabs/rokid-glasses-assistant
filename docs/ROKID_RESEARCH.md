# Rokid RV101 / Rokid Glasses — Developer Ecosystem Research

Research date: 2026-08-21. The physical glasses had not arrived when this was written.
Everything here should be spot-checked against real hardware once it's in hand — see
[HARDWARE_ARRIVAL_CHECKLIST.md](HARDWARE_ARRIVAL_CHECKLIST.md).

This document has two parts:

1. **Part A** — a broad web research pass (official docs, community repos, product specs).
2. **Part B** — ground truth pulled by decompiling the real `com.rokid.cxr:client-l:1.1.1`
   AAR from Rokid's own Maven repo. This is more reliable than Part A wherever the two
   disagree, and is what `RokidGlassesBridge` is actually built against.

---

## Part B: verified from the real SDK (decompiled, 2026-08-21)

The app depends on `com.rokid.cxr:client-l:1.1.1`, resolved from
`https://maven.rokid.com/repository/maven-public/` (this repo is real and live — see
`settings.gradle.kts`). Rather than trust secondhand descriptions of its API, we
downloaded the AAR directly and inspected `classes.jar` with `javap`. Two distinct API
surfaces live in that one artifact:

**1. Legacy/callback surface** — `com.rokid.sprite.aiapp.externalapp.example.ExternalAppClient`
(base class of `com.rokid.cxr.link.CXRLink`). Matches what community docs describe:
`connect(token)`, `customViewOpen/Update/Close`, `startAudioStream(codec)`, `takePhoto(w,h,q)`,
`appUploadAndInstall(...)` for CUSTOMAPP sideloading, all via registered `I*Cbk` callback
interfaces bound to an AIDL service (`IMediaStreamService`) inside the Hi Rokid app.

**2. Modern session surface** — `com.rokid.cxr.session.*`. This is what
`RokidGlassesBridge` actually uses; it's a cleaner fit for coroutines/StateFlow and is
presumably the current recommended API (v1.1.1 is a recent release as of this writing).

Key types, with real signatures:

```kotlin
CxrSessionManager.getInstance(context: Context): CxrSessionManager

interface CxrSessionManager {
    fun create(config: SessionConfig): CxrSession
    fun getSession(): CxrSession
    fun requestAuthorization(activity: Activity, permissions: List<GlassPermission>, callback: (AuthResult) -> Unit)
    fun parseAuthorizationResult(requestCode: Int, intent: Intent): AuthResult
    fun isRokidAppInstalled(context: Context): Boolean
    fun checkRokidAppCompatibility(context: Context): RokidAppStatus
    fun isGlassesBtConnected(): Boolean
}

interface CxrSession {
    val state: SessionState                 // Idle, Starting, Started, Paused, Terminating
    val stateFlow: StateFlow<SessionState>
    val config: SessionConfig
    fun connect(token: String)
    fun close()
    fun startAudioStream(): SessionResult<Unit>
    fun stopAudioStream(): SessionResult<Unit>
    fun customViewUpdate(json: String): SessionResult<Unit>
    fun takePhoto(width: Int, height: Int, quality: Int): SessionResult<Unit>   // async result via IImageCallback
    fun sendCustomCmd(cmd: String, caps: Caps, extra: ByteArray): SessionResult<Unit>
    fun setGlassBrightness(level: Int): SessionResult<Unit>
    fun setGlassVolume(level: Int): SessionResult<Unit>
    fun queryGlassesInfo(): SessionResult<GlassesInfo>
    fun addLifecycleCallback(cbk: ISessionLifecycleCbk)
    fun addAudioCallback(cbk: IAudioCallback)
    fun addImageCallback(cbk: IImageCallback)
    fun addCustomCmdCallback(cbk: ICustomCmdSessionCallback)
    fun addGlassesEventListener(listener: IGlassesEventListener)
    // ...and matching remove* variants
}

enum class SessionType { CUSTOM_VIEW, CUSTOM_APP }   // confirms the CUSTOMVIEW/CUSTOMAPP split
enum class GlassPermission { CAMERA, MICROPHONE, MEDIA, DEVICE_MANAGE }
enum class AiInterceptMode { ALLOW_WITH_PAUSE, BLOCK_AI }

data class SessionConfig(
    val sessionType: SessionType,
    val glassesPackageName: String,   // see open question below
    val aiInterceptMode: AiInterceptMode,
    val terminatingGracePeriodMs: Long,
    val timeouts: SessionTimeouts,
    val viewData: String,             // initial CUSTOMVIEW JSON payload
    val viewIconData: String,
    val glassesActivityName: String,  // CUSTOM_APP only
    val glassesApkPath: String,       // CUSTOM_APP only
)

data class GlassesInfo(
    val osVersion: String, val batteryPercent: Int, val freeMemoryMb: Long,
    val isCharging: Boolean, val displayWidth: Int, val displayHeight: Int, val screenOn: Boolean,
)

interface IGlassesEventListener {
    fun onGlassesAppResumed(); fun onGlassesAppPaused()
    fun onWearingStatusChanged(isWearing: Boolean)
    fun onDeviceInfoChanged(info: GlassesInfo)
    fun onScreenOff(); fun onScreenOn()
    fun onLauncherResumed()
    fun onAiWake(); fun onAiInterruptChanged(interrupted: Boolean)
}
```

### What this resolves from Part A's open questions

- **Display resolution**: don't hardcode it — `CxrSession.queryGlassesInfo()` returns the
  real `displayWidth`/`displayHeight` at runtime. `RokidGlassesBridge` doesn't call this
  yet (not needed for CUSTOMVIEW JSON push), but it's there when needed.
- **Physical button/gesture events**: confirmed still a real gap. `IGlassesEventListener`
  only exposes app-lifecycle/device events (resumed/paused, wearing status, screen
  on/off, AI wake) — nothing for the capture button or touch-bar gestures. `GlassesEvent`
  / `GlassesButton` in the app's `glasses/` package are therefore best-effort placeholders
  until we can observe real hardware behavior.
- **Auth flow**: cleaner than Part A suggested — `CxrSessionManager.requestAuthorization`
  takes a plain callback lambda, not an Activity-result-code round-trip. `RokidGlassesBridge.authorize()`
  uses this directly.
- **The AAR ships native code**: `libcxr-bridge-jni.so`, `libcxr-sock-proto-jni.so`,
  `libcaps.so`, `libflora-cli.so`, `libmutils.so` are bundled and get packaged straight
  into the APK. This SDK is doing real IPC/socket work under the hood, not just AIDL —
  worth knowing when debugging connection issues later.

### Still open / unverified (needs real hardware or official docs)

- **`SessionConfig.glassesPackageName`**: required even for a `CUSTOM_VIEW` session, but
  nothing in the SDK reveals what value is correct for an app with no on-glasses
  component. `RokidGlassesBridge` currently passes our own applicationId
  (`com.sunlitlabs.rokidassistant`) as a guess — it may actually need to be an identifier
  issued when registering the app on `open.rokid.com`. **Correct this once confirmed.**
- **CUSTOMVIEW JSON schema**: no schema is published anywhere. `RokidGlassesBridge`
  serializes its own guessed shape (a flat title/lines/footer object, since replaced by `HudViewJson.kt`) — this
  will almost certainly need to change once we can see what Hi Rokid actually expects,
  or find real docs/traffic to confirm against.
- **`open.rokid.com` developer registration**: is it truly self-serve, or is there an
  approval/NDA step? The portal is a JS SPA that resisted automated inspection — revisit
  in an actual browser.
- **CXR-M** (a separate, possibly more direct BLE/Wi-Fi client, not mediated by Hi Rokid)
  exists as `com.rokid.cxr:client-m` on the same Maven repo, but whether it's open
  self-serve or gated behind a business relationship is unconfirmed. Not used by this
  project; CXR-L was sufficient for the CUSTOMVIEW use case.

---

## Part C: `SessionType.CUSTOM_APP` install/launch path (decompiled 2026-09-08)

Researched for the Glasses Shell feasibility spike (see `docs/SHELL_SPIKE_CHECKLIST.md`) —
the question was whether sideloading a real APK onto the glasses via CXR-L needs a new,
undiscovered public API call. It doesn't.

**Key finding: `CUSTOM_APP` reuses the exact same `create()`/`connect()` flow as
`CUSTOM_VIEW`.** There is no separate public "install" method on `CxrSession` or
`CxrSessionManager` — both interfaces expose the identical method set regardless of
`SessionType`. The install/launch behavior is entirely internal to `CxrSessionImpl`,
driven by which fields `SessionConfig` was constructed with:

```kotlin
sessionManager.create(SessionConfig(
    SessionType.CUSTOM_APP,
    glassesPackageName = "com.sunlitlabs.rokidassistant.shell", // the Shell's applicationId
    aiInterceptMode, terminatingGracePeriodMs, timeouts,
    viewData = "", viewIconData = "",           // unused for CUSTOM_APP
    glassesActivityName = "<Shell's launcher Activity, fully-qualified>",
    glassesApkPath = "<local filesystem path to the Shell APK, on the phone>",
))
session.connect(token)  // same call as CUSTOM_VIEW
```

**How this was confirmed:** `CxrSessionImpl` (the class behind `CxrSession`) holds a
private `ExternalAppClient` instance (the *legacy* surface) and delegates to it
internally. Decompiling both classes together shows the real mechanism:

- `ExternalAppClient` (legacy surface, `com.rokid.sprite.aiapp.externalapp.example`) has
  the actual sideload primitives: `appIsInstalled(cbk)`, `appUploadAndInstall(apkPath:
  String, cbk)`, `appStart(activityOrPackage: String, cbk)` (plus a
  `appStart(String, Boolean, cbk)` overload), `appStop(cbk)`, `appUninstall(cbk)`.
- The callback interface for all of these, `IGlassAppCbk`, has exactly the methods
  you'd expect for that lifecycle: `onQueryAppResult`, `onInstallAppResult`,
  `onOpenAppResult`, `onGlassAppResume`, `onStopAppResult`, `onUnInstallAppResult`
  (all `(Boolean) -> Unit`).
- `CxrSessionImpl` has private helpers `createInstallChainCallback(apkPath: String):
  IGlassAppCbk` and `createGlassAppCallback(): IGlassAppCbk`, plus a volatile
  `installInProgress` flag — i.e. `connect()` on a `CUSTOM_APP` session internally
  drives: query-installed → (if needed) upload+install → start the activity → wait for
  `onGlassAppResume`/`onOpenAppResult` → transition the session to `Started`, firing the
  same `ISessionLifecycleCbk`/`onConnectResult` callbacks `RokidGlassesBridge` already
  listens to for `CUSTOM_VIEW`.

**What this means for `RokidGlassesBridge`:** no new SDK surface to bind against — only
a second `SessionConfig` factory (`CUSTOM_APP` instead of `CUSTOM_VIEW`) and a way to get
the built Shell APK onto the phone's local filesystem at a path `ExternalAppClient` can
read (a plain `String` path — a `content://` URI is unconfirmed to work, since the legacy
API predates scoped storage; ship the APK as an app asset/resource, or download it to app
-private storage, and pass that file's absolute path). See `RokidGlassesBridge.sideloadAndLaunch()`.

**Still unverified (needs real hardware — tracked in `docs/SHELL_SPIKE_CHECKLIST.md`):**
whether this actually installs+launches on real YodaOS-Sprite hardware, whether the
launched app can register as `HOME`, whether it can reach the phone directly over plain
Android BLE/socket APIs once running (bypassing Hi Rokid for message traffic), and
whether it receives real `KeyEvent`/`MotionEvent` input the way no CXR-L-mediated code
ever could.

---

## Part A: web research (context and things the AAR can't tell you)

**Disambiguation**: "Rokid Glasses RV101" and "Rokid Glasses" (the ~$699 consumer
product launched around IFA 2025) are the same physical device — RV101/RV102 is the
internal/security-center model code. This is distinct from the screenless "Rokid AI
Glasses Style" (RV203). ([VR Expert](https://vrx.vr-expert.com/rokid-consumer-glasses-vs-rokid-enterprise-rv101/))

### Official docs

- Portal: `https://open.rokid.com/` (bilingual, but a JS SPA — content mostly
  unverifiable by automated fetch; revisit in a browser). SDK listing at
  `https://open.rokid.com/sdk?lang=en`.
- `https://ar.rokid.com/sprite?lang=en` describes YodaOS-Sprite, the glasses' OS.
- Community-reported (unconfirmed): ~30,000+ registered developers, self-serve
  registration, no NDA mentioned. Expect the deepest docs to be Chinese-first/only.

### CXR-L / CXR-M / CXR-S, and CUSTOMVIEW vs CUSTOMAPP

- **CXR-L** (what this app uses): phone-side client, does not talk to the glasses
  directly — binds via AIDL to a service inside the **Hi Rokid** app
  (`com.rokid.sprite.global.aiapp`), which owns the actual BLE/Wi-Fi session to the
  hardware. Hi Rokid must be installed, logged in, and paired for CXR-L to work at all.
- **CXR-M**: described in secondary sources as a more direct BLE/Wi-Fi client that may
  not require Hi Rokid as an intermediary — possibly gated to business/enterprise
  access. Unconfirmed; not used here.
- **CXR-S**: SDK for apps that run natively and independently on the glasses
  (YodaOS-Sprite/AOSP), talking back to the phone via CXR-M. Separate from the
  phone-companion path this project uses.
- **CUSTOMVIEW** = `SessionType.CUSTOM_VIEW`: push JSON content into a Hi-Rokid-rendered
  HUD overlay. No install step. This is what a lightweight HUD app wants, and what this
  project uses.
- **CUSTOMAPP** = `SessionType.CUSTOM_APP`: sideload and run a real APK on the glasses'
  own Android runtime, installed via Hi Rokid + the native `PackageInstaller`. Heavier;
  not used by this project, but the abstraction (`GlassesBridge`) doesn't preclude
  adding it later if we ever want a resident on-glasses app.

### Hardware (official marketing specs — confirmed)

- **Camera**: 12MP Sony IMX681, f/2.25, stills up to 3024×4032, video up to 60fps /
  "stable 3K", 109° FOV, capture button on right temple, privacy LED.
  CXR-L's camera API is snapshot-only (`takePhoto`) — **no continuous video stream API**
  was found at this SDK layer.
- **Display**: binocular monochrome green Micro-LED + diffractive waveguide, reported as
  ~480×398 per eye (one source says 480×640 — treat as unconfirmed, use
  `queryGlassesInfo()` at runtime instead of hardcoding), ~23° FOV, up to ~1500 nits.
  Explicitly a glanceable text/data layer, not a photo/video display — matches the
  "lightweight HUD" framing this project uses.
- **Battery**: ~210mAh on-glasses, ~8h typical use officially claimed; optional 3000mAh
  charging case (~10 recharges). Continuous audio/video streaming will hit this hard.
- **Chipset**: Snapdragon AR1 Gen 1 (shared with the screenless Style variant).
- **OS**: YodaOS-Sprite, a fork of YodaOS on AOSP (~Android 12) — a real independent
  Android runtime, not a dumb peripheral.

### On-glasses apps / sideloading

Multiple paths exist, per community sources: CXR-M direct install, CXR-L's CUSTOMAPP
session (routes through Hi Rokid), ADB (after enabling a Developer Mode toggle inside
Hi Rokid; may need a data-capable cable, not just the charging cable), and unofficial
community tooling (Bluetooth SPP / Wi-Fi LAN). There is **no app-store/review channel for
native APKs** — sideloading is the only distribution path for that format. Separately,
Rokid has a JS-based on-device framework ("AIUI"/"Ink", `.ink` components, a "JSAR"
runtime) with an official CLI and its own "Agent Store" — this looks like Rokid's
blessed path for on-glasses agents specifically, distinct from raw native APK sideload.
Source (Apache-2.0, confirmed to exist): [jsar-project/AIUI](https://github.com/jsar-project/AIUI).

### Hi Rokid / auth / transport

- **Hi Rokid** is the mandatory companion app (Google Play: `com.rokid.sprite.global.aiapp`;
  also on the App Store) — pairing, settings, firmware, AI backend selection, and the
  AIDL service CXR-L binds to. Consumer pairing: register/log in to Hi Rokid, fold the
  right temple, triple-press the function button, pair when the LED blinks blue.
- Transport is Bluetooth (BLE, plus possibly classic/SPP) for control, with Wi-Fi
  (Direct or a glasses-hosted hotspot) layered on top for higher-bandwidth transfers —
  brought up only when needed. For CXR-L specifically, all of this is opaque to us: our
  "transport" is really "the Hi Rokid app's in-process IPC," not raw BLE/GATT.
- Multiple consumer reviews describe Hi Rokid as needing to stay running in the
  background and being a real battery drain on the *phone* — worth remembering for any
  "phone screen locked / background operation" design goals.

### Community projects (unofficial — useful for undocumented behavior only)

- [buildwithfenna/rokid-docs](https://github.com/buildwithfenna/rokid-docs) — explicitly
  self-labeled community/reverse-engineered docs; the most useful secondary source found,
  and consistent with what we found by decompiling the AAR ourselves (Part B).
- [Anezium/awesome-rokid](https://github.com/Anezium/awesome-rokid) — curated list of
  community apps/tools for the glasses (launchers, AI assistants, Home Assistant
  bridges, a community APK catalog/installer).
- [Anezium/Rokid-APKs](https://github.com/Anezium/Rokid-APKs) — sideloading tool
  covering 4 transport modes (CXR-M, Hi Rokid CUSTOMAPP, Bluetooth SPP, Wi-Fi LAN).
- Two archived orgs (`github.com/RokidGlass`, last updated 2021-2023) document an older
  enterprise "RokidGlass 2" product — **do not assume this applies to RV101**, it looks
  like a different hardware generation.

### Biggest remaining unknowns

1. Whether CXR-L accepts the custom view JSON in `HudViewJson.kt`. Community CXR-M examples
   (e.g. https://bbs.huaweicloud.com/blogs/472720) use a type/props/children tree, and
   update with a list of `{action: "update", id, props}`.
2. Correct value for `SessionConfig.glassesPackageName` on a CUSTOM_VIEW session.
3. Whether any 3rd-party API surfaces the physical button/touch-bar gestures at all.
4. Exact display pixel resolution (query at runtime rather than trust either cited figure).
5. Real content of `open.rokid.com/sdk?lang=en` and whether registration needs approval.
6. Whether CXR-M is genuinely self-serve or business-gated.

See [HARDWARE_ARRIVAL_CHECKLIST.md](HARDWARE_ARRIVAL_CHECKLIST.md) for how to resolve
these once the glasses arrive.

## Debugging without a cable (researched 2026-12-07, not yet tried here)

- The cable in the box only charges. USB adb needs Rokid's 5-pin developer cable
  ([write-up](https://note.com/kotauchisunsun/n/nc1dc3286798b?hl=en)).
- Android's wireless debugging has been used on these glasses (Android 12) with no cable:
  [KangChansoo/rokid-glasses-dev, docs/ADB.md](https://github.com/KangChansoo/rokid-glasses-dev/blob/main/docs/ADB.md).
  Glasses on Wi-Fi; Settings > About, tap Build number seven times; Developer options >
  Wireless debugging > Pair device with pairing code; then on a PC on the same network,
  `adb pair <ip:port>` and `adb connect <ip:port>` (the two ports differ).

# Glasses Shell Feasibility Spike

Sibling to [HARDWARE_ARRIVAL_CHECKLIST.md](HARDWARE_ARRIVAL_CHECKLIST.md), for the
architecture pivot described in `docs/AI_HANDOFF.md` (Phone Companion + Glasses Shell).
Before investing in a real module split, notification/media bridging, and a transport
protocol, these four questions need real-hardware answers. See `docs/ROKID_RESEARCH.md`
Part C for the desk research behind why this is testable with no new SDK surface.

**Prerequisite:** `docs/HARDWARE_ARRIVAL_CHECKLIST.md` section 2 (authorize) must already
work -- this spike reuses the same `authToken`.

## How to run it

1. Build/install the Companion app's debug APK as usual (it now bundles the spike-shell
   APK as an asset automatically -- `app/build.gradle.kts`'s `copySpikeShellApk` task
   builds `:spike-shell` and copies its output in before packaging).
2. Tap **Authorize Glasses** first if you haven't this session.
3. Tap **Sideload Spike Shell**. Watch the on-screen status text on the *phone* for
   success/failure, and watch the *glasses* display directly -- the spike app draws
   every lifecycle/input event straight onto its screen (no logcat/adb needed on either
   device, since this project's two-machine dev setup doesn't have that access).

## Questions to answer, in order

- [x] **1. Does CXR-L actually install and launch the spike APK on the glasses at all?**
      Look for "SPIKE SHELL" / `Build.MODEL=...` / `onCreate` appearing on the glasses
      display after tapping the button. If the phone reports failure, note the
      `SessionErrorCode` shown in the status text.
      **Result (2026-12-07): sideload works** on a retry. The first attempt failed with
      `GLASSES_APP_INSTALL_FAILED`; the cause was not confirmed.
- [ ] **2. Does it register as YodaOS-Sprite's HOME?** The spike's manifest declares
      both `LAUNCHER` and `HOME`/`DEFAULT` intent-filter categories
      (`spike-shell/src/main/AndroidManifest.xml`). After it launches once, try: press
      the glasses' physical button (or whatever normally returns to the stock launcher)
      and see if the spike app reappears instead of Nexus, or if YodaOS offers a
      chooser. Note the exact behavior either way.
- [ ] **3. Can it reach the phone directly, bypassing Hi Rokid?** Not wired into the
      spike app yet -- deferred until questions 1-2 give a clear "yes." If they do, the
      next step is adding a minimal `android.bluetooth` BLE/GATT (or socket) round-trip
      to `SpikeActivity` and re-testing. Record whatever quick manual test was actually
      done here, or "not attempted, gated on Q1/Q2."
- [x] **4. Does it receive raw touchpad/button input?** `SpikeActivity` overrides
      `dispatchKeyEvent`/`dispatchTouchEvent`/`dispatchGenericMotionEvent` and prints
      every one it sees. Try: tap the touchpad, swipe forward/back, double-tap, long
      -press, and the capture button -- for each, note what appeared on screen (exact
      `keyCode`/`action` values, or "nothing" if silent). This is the answer to the
      standing "no button API" gap noted throughout `docs/ROKID_RESEARCH.md`.

## Results (2026-12-07, on the real glasses)

| Gesture | Spike app | What the system does |
|---|---|---|
| Swipe forward / back | receives it | nothing observed |
| Single tap | receives it | nothing observed |
| Double tap | not usable | leaves the app |
| Press and hold | not usable | starts the assistant |
| Capture button | not usable | built-in camera |

Verdict: **go** for a glasses app driven by swipe and tap. The key codes were not noted.
Q2: no sign the app takes over HOME; not separately tested. Q3 (talking to the phone) is
still untested and is the next thing to prove.

## After running

- [ ] Update `docs/ROKID_RESEARCH.md` Part C's "Still unverified" list with the actual
      answers.
- [ ] Report back so `docs/AI_HANDOFF.md`'s Phase 2 gate (module split into
      `:protocol`/`:glasses-shell`) can be scored go/amber/no-go.
- [ ] If Q1 is a hard "no," the fallback research directions are CXR-M (unconfirmed
      self-serve status) and ADB-based direct sideload via the Developer Mode toggle in
      Hi Rokid you already found -- not solved here, just noted as the next thing to try.

## Second round: messaging, assistant, home app, buttons

Run from the app (`GlassesLab.kt`); **Connect** replaces the old
Sideload button. The glasses app installs under `com.sunlitlabs.rokidassistant.shell2`.
CXR-L launches an installed app without updating it, so change that id whenever the
glasses app changes, until updating it is solved.

- [x] Phone to glasses, and glasses to phone, messages arrive (2026-12-07), including
      while the glasses app is behind another screen. The session itself ends when the
      app leaves the front (`GLASSES_APP_EXIT`).
- [ ] Repeating messages continue with the phone locked.
- [ ] Press and hold reports `ASSISTANT WOKE`; with "Blocking Rokid Assistant", does the
      built-in assistant stay quiet?
- [ ] Can the app become the default home app (role request or home settings)?
- [ ] Can the key watcher accessibility service be enabled, and does it see the capture
      button?

## Installing: wait for the glasses link (2026-12-07)

`CxrSession` with `CUSTOM_APP` failed with `GLASSES_APP_INSTALL_FAILED` repeatedly, with
phone Wi-Fi on and both devices rebooted. It starts as soon as the Hi Rokid service binds.
Community installers (github.com/Anezium/RokidBrew, `CxrLHiRokidSession.kt`) use `CXRLink`
and wait for both `onCXRLConnected` and `onGlassBtConnected`; `GlassesLab.kt` now does the
same. That this was the cause is a hypothesis until confirmed on hardware.

## Installing needs phone Wi-Fi (2026-12-08)

A fresh Glint install failed three times within 1-2 s with phone Wi-Fi off. The APK travels
over a direct Wi-Fi link (also stated by Rokid-Nexus and Rokid-APKs). Glint now shows the system Wi-Fi switch and waits for it.
The install succeeded with Wi-Fi on while the touchpad was tapped to keep the glasses'
display awake; whether that is required is untested. Rokid's firmware forces a 5 s screen
timeout (per Rokid-Nexus), and the CXR-L SDK has no call to wake or hold the display.
Updating over an installed copy has also failed with Wi-Fi on, so that is a separate problem.

## After that (2026-12-07)

- [x] With the glasses awake, `CXRLink` connect and install work.
- [ ] Connect wakes sleeping glasses (the glasses app takes a wake lock; the phone pokes
      a launch if the glasses don't report in).
- [ ] Repeating messages continue with the phone app in the background (`LinkService`).
- [ ] The glasses app updates in place on the next release. It is now
      `com.sunlitlabs.rokidassistant.glasses`, signed with the release key; no more
      renaming it per change.

## Results (2026-12-07, later)

- [x] The glasses app can be the home app, and the glasses boot straight into it.
- [x] Messages keep flowing with the phone locked (about 10 minutes observed).
- [x] The accessibility service can be turned on. Not yet checked: does it see the
      capture button?
- [ ] Connect still does not wake sleeping glasses.

## Updating over an installed copy still fails (2026-12-08)

Fails with phone Wi-Fi on and the glasses kept awake. The SDK gives no reason. Rokid-Nexus
updates its glasses app with the same `appUploadAndInstall`, so the cause is probably
specific to our setup; reading it needs `adb logcat` over wireless debugging. Meanwhile
Setup has **Remove and Reinstall** (`appUninstall`, then install), not yet tried.

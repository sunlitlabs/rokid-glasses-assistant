# Hardware Arrival Checklist

For the day the RV101 shows up. Practical, not exhaustive — check things off, note
surprises inline or as new TODOs in `RokidGlassesBridge.kt` / `docs/ROKID_RESEARCH.md`.

Once section 2 (authorize) below works, see
[SHELL_SPIKE_CHECKLIST.md](SHELL_SPIKE_CHECKLIST.md) for the Glasses Shell feasibility
spike — a separate, higher-priority set of questions for the Phone Companion + Glasses
Shell architecture pivot described in `docs/AI_HANDOFF.md`. Sections 3+ below (CUSTOM_VIEW
HUD rendering, mic, camera, etc.) now describe the *fallback tier*, not the primary path.

## 0. Before touching code

- [ ] Charge the glasses and the (optional) charging case.
- [ ] Install **Hi Rokid** on the test phone (Google Play: `com.rokid.sprite.global.aiapp`).
- [ ] Create/sign in to a Hi Rokid account.

## 1. Consumer-level setup (via Hi Rokid, no dev involvement yet)

- [ ] Pair the glasses: fold right temple, triple-press the function button, pair when
      the LED blinks blue (per `docs/ROKID_RESEARCH.md` — confirm this is still accurate).
- [ ] Confirm firmware is current (Hi Rokid should prompt if not).
- [ ] Walk through Hi Rokid's own settings once: display brightness, volume, AI backend
      selection — just to see what "normal" looks like before our app touches anything.
- [ ] Note the real out-of-box battery life and charging-case behavior.

## 2. Developer mode / CXR-L authorization

- [ ] Look for a Developer Mode toggle inside Hi Rokid (referenced in community sources
      — confirm it exists and where).
- [ ] Install this project's debug APK (`./gradlew installDebug`, or grab it from the
      latest CI run / GitHub Release).
- [ ] Flip `GlassesBridgeProvider.useRealGlasses` to `true`, rebuild, reinstall.
- [ ] Call `RokidGlassesBridge.authorize(activity)` from somewhere reachable in the UI
      (it's not currently wired into `MainActivity`/`MainScreen` — add a button) and
      confirm the Hi Rokid consent handoff actually appears and completes.
- [ ] Confirm `CxrSessionManager.isRokidAppInstalled()` / `checkRokidAppCompatibility()`
      report what you'd expect.

## 3. Core functionality

- [ ] `connect()` — does the session actually reach `SessionState.Started`, and does
      `ISessionLifecycleCbk.onConnectResult` fire the way `RokidGlassesBridge` assumes?
- [ ] `showHud()` / `updateHud()` — does a `HudWirePayload` JSON blob render as *anything*
      on the glasses? If not, capture what Hi Rokid actually expects (proxy/logging on
      the phone, or ask Rokid support) and fix `HudWirePayload`/`toWirePayload()`.
- [ ] Confirm what `SessionConfig.glassesPackageName` needs to be — try the current guess
      (this app's applicationId) first; if that fails, check whether registering the app
      on `open.rokid.com` issues an identifier to use instead.
- [ ] `closeHud()` — confirm pushing an empty `HudCard` is an acceptable stand-in for a
      real "close" (see the `TODO(hardware)` in `RokidGlassesBridge.closeHud`).
- [ ] Test the full vertical slice from `docs/DEVELOPMENT.md` against real hardware:
      connect → show → update → streamed assistant text → HA status card.

## 4. Microphone / audio

- [ ] `startAudioStream()` / `stopAudioStream()` — do bytes actually arrive via
      `IAudioCallback.onAudioReceived`? What codec/format/sample rate?
- [ ] Does starting our audio stream interfere with Hi Rokid's own assistant (`AiWake`
      etc.)? Test with `AiInterceptMode.ALLOW_WITH_PAUSE` (current default) vs
      `BLOCK_AI`.

## 5. Camera

- [ ] `takePhoto()` — confirm a `IImageCallback.onImageReceived` actually fires with
      real JPEG/PNG bytes, and note real latency.
- [ ] Confirm (or refute) that there's truly no continuous video stream API at the CXR-L
      layer — check CXR-M/CXR-S if accessible.

## 6. Physical controls / gestures

- [ ] Confirm there is genuinely no button/gesture event API reachable from CXR-L
      (`IGlassesEventListener` only exposes lifecycle-ish events as of this writing).
      If there's some other mechanism (custom cmd? intents?), document it and wire up
      `GlassesBridge.events` / `GlassesButton` properly.

## 7. Display characteristics

- [ ] Call `queryGlassesInfo()` and record the real `displayWidth`/`displayHeight` —
      update `HudSimulator`'s aspect ratio to match instead of the placeholder guess.
- [ ] Note real color/contrast/legibility in different lighting — does monochrome green
      read as intended, does anything need higher contrast or larger text?

## 8. Background / lifecycle / power

- [ ] Test app behavior with the phone screen locked — does the HUD session survive?
- [ ] Test backgrounding our app (home button, switch apps) — does the glasses session
      stay alive, pause, or die? What does `onSessionPaused`/`onSessionResumed` actually
      report?
- [ ] Measure connection/reconnection behavior — walk out of BLE range and back, kill
      Hi Rokid and relaunch it, reboot the phone.
- [ ] Rough battery-impact measurement: phone battery drain with our app + Hi Rokid both
      running vs. baseline, glasses battery drain during an active HUD session.
- [ ] Confirm whether Hi Rokid needs to be foregrounded/kept alive, or truly just
      installed-and-running-in-background, for CXR-L to keep working.

## 9. Wrap-up

- [ ] Update `docs/ROKID_RESEARCH.md` Part B with anything that turned out different
      from what the decompiled SDK signatures implied.
- [ ] Resolve every `TODO(hardware)` in `RokidGlassesBridge.kt` — either fix the code or
      turn it into a tracked GitHub issue if it needs more work than a quick fix.
- [ ] Update `docs/AI_HANDOFF.md`'s "Outstanding unknowns" section.
- [ ] Once `RokidGlassesBridge` is confirmed working end-to-end, flip
      `GlassesBridgeProvider.useRealGlasses` to `true` for real and remove this
      checklist item's caveats from the handoff doc.

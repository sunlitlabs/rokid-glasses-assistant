# Notes toward replacing Hi Rokid

A possible future project, not current work. Recorded 2026-12-08 from testing on RV101
glasses (Android 12 / API 32).

**Current decision:** Rokid's launcher stays the default home app. Our glasses app runs
on top of it, opened from the phone, and Hi Rokid keeps managing the glasses.

## Seen on our hardware

### With our app as the default home app

- It worked as home: the glasses booted straight into it.
- Hi Rokid could not load the list of nearby Wi-Fi networks and did not connect. Opening
  Rokid's launcher was not enough. Making `com.rokid.os.sprite.launcher` the default
  again did it: the glasses said "Powered Up" and Hi Rokid connected.
- The capture button and press-and-hold did nothing: no camera, no assistant, no key
  event to our accessibility service, no `onGlassAiAssistStart` on the phone.
- Through CXR-L, `appIsInstalled` sometimes went unanswered, or apparently answered "no",
  while our app was running and replying to messages. A reinstall then failed.

The first of these suggests that Rokid's launcher does system jobs that depend on it
being the default. That the others have the same cause is a guess.

### Before replacing the launcher

- Swipe forward, swipe back and single tap reach a normal app. Double tap leaves it.
- The capture button opened the camera and press-and-hold started the assistant.
  Neither reached our app as a key event.

### The phone link (CXR-L, through Hi Rokid)

- Wait for both `onCXRLConnected` and `onGlassBtConnected` before installing or
  launching. Installing earlier fails with `GLASSES_APP_INSTALL_FAILED`.
- Installing worked only with the glasses awake. Connecting did not wake them.
- Messages work both ways, and kept flowing with the phone locked for about 10 minutes
  while a foreground service ran.
- A running glasses app answers a message at once, much faster than the install query.
- Installing over the installed glasses app failed (2026-12-08, Rokid launcher as
  default, after about 18 s, no reason given). In-place update has never succeeded.
- Our app receives messages meant for other apps' channels (seen with Rokid Nexus).

## What a replacement would have to do

Hi Rokid is the phone side. Everything we built goes through it, so replacing it means
talking to the glasses directly. The launcher is the glasses side, and is a separate
replacement.

| Job | What we know |
|---|---|
| Pair and stay connected over Bluetooth | Not investigated. Rokid's CXR-M SDK is its phone-side SDK for this; we have not used it |
| Install and update glasses apps | Done through Hi Rokid today. [RokidApkUploader](https://github.com/Miniontoby/RokidApkUploader) does it with CXR-M, and its author warns it can be hard to get working |
| Set up glasses Wi-Fi | Depends on Rokid's launcher being default, as above |
| Volume, brightness | Likely possible from our own glasses app (untested) |
| System updates | Not investigated |
| Camera, photo sync | Not investigated |
| Assistant, buttons, wake from sleep | Signals unknown; see below |

## Next things to learn

With wireless adb (see [ROKID_RESEARCH.md](ROKID_RESEARCH.md)):

1. Which services and broadcasts the sprite launcher runs, and what happens when Hi
   Rokid connects.
2. What the capture button and press-and-hold emit.
3. What "Powered Up" is announcing.
4. The reason Android gives when an app install fails.

Other places to look: [Rokid-Nexus](https://github.com/Anezium/Rokid-Nexus) runs beside
the stock launcher, using an accessibility service and overlays, and
[awesome-rokid](https://github.com/Anezium/awesome-rokid) lists community projects.

## Limits

Replacing YodaOS or flashing firmware stays out of scope.

# glasses/

This package is the only place in **the Companion app (`:app`)** allowed to know that
Rokid glasses exist. (A separate `:glasses-shell`/`:spike-shell` module runs actual code
on the glasses themselves as part of the architecture pivot in `docs/AI_HANDOFF.md` —
that module necessarily knows about Rokid/YodaOS too; this rule scopes to `:app`.)

- **`GlassesBridge`** — the interface everything else in the app codes against.
- **`MockGlassesBridge`** — fully working simulation, no hardware or Hi Rokid required.
  This is the default (see `GlassesBridgeProvider`) until hardware has been through
  [docs/HARDWARE_ARRIVAL_CHECKLIST.md](../../../../../../../../docs/HARDWARE_ARRIVAL_CHECKLIST.md).
- **`RokidGlassesBridge`** — CXR-L (`com.rokid.cxr:client-l`) implementation, mediated
  through Hi Rokid. Under the architecture pivot this is a **fallback tier** (Hi Rokid
  stays installed regardless, per the hard constraint against ever replacing YodaOS), not
  the primary path — the primary path is a real on-glasses Shell app. It's also the
  bootstrap mechanism for getting that Shell installed in the first place: see
  `sideloadAndLaunch()` and `docs/ROKID_RESEARCH.md` Part C. See the class kdoc for
  what's verified vs. guessed.
- **`GlassesBridgeProvider`** — the one place that picks which implementation the rest of
  the app gets.

If you're adding a feature that touches the glasses, add it to `GlassesBridge` first,
implement it in both `MockGlassesBridge` and `RokidGlassesBridge`, and keep everything
else (ViewModels, UI) talking only to the interface.

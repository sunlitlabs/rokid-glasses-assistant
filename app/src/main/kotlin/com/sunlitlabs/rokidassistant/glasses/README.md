# glasses/

This package is the only place in the app allowed to know that Rokid glasses exist.

- **`GlassesBridge`** — the interface everything else in the app codes against.
- **`MockGlassesBridge`** — fully working simulation, no hardware or Hi Rokid required.
  This is the default (see `GlassesBridgeProvider`) until hardware has been through
  [docs/HARDWARE_ARRIVAL_CHECKLIST.md](../../../../../../../../docs/HARDWARE_ARRIVAL_CHECKLIST.md).
- **`RokidGlassesBridge`** — real implementation on top of Rokid's CXR-L SDK
  (`com.rokid.cxr:client-l`). Written against the real SDK (it compiles), but untested
  against hardware — see the class kdoc and `docs/ROKID_RESEARCH.md` for what's verified
  vs. guessed.
- **`GlassesBridgeProvider`** — the one place that picks which implementation the rest of
  the app gets.

If you're adding a feature that touches the glasses, add it to `GlassesBridge` first,
implement it in both `MockGlassesBridge` and `RokidGlassesBridge`, and keep everything
else (ViewModels, UI) talking only to the interface.

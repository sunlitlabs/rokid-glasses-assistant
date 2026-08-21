# Release signing

## Facts

- **Package/application ID**: `com.sunlitlabs.rokidassistant` (debug builds append
  `.debug` and can install side-by-side with release).
- **Key**: a single self-signed RSA-4096 key, alias `rokid-release`, valid until 2056,
  generated once on 2026-08-21 and never regenerated. Every release build, forever, must
  be signed with this same key — Android refuses to install an update signed with a
  different key over an app already installed with this one, so losing this key means
  every future release breaks updates for anyone who already has the app installed
  (they'd have to uninstall and reinstall).
- **Where it lives**: GitHub Actions repository secrets on this repo —
  `KEYSTORE_BASE64` (the whole `.jks` file, base64-encoded), `KEYSTORE_PASSWORD`,
  `KEY_ALIAS`, `KEY_PASSWORD`. The release workflow decodes it into `signing/release.jks`
  at build time and deletes it again immediately after building. **The keystore file
  itself is never committed to git** (`.gitignore` excludes `*.jks` and
  `keystore.properties`).

## What absolutely must not be lost

GitHub Actions secrets are **write-only** — once set, nobody (including the person who
set them) can read them back through the GitHub UI or API. That means:

- The four secrets above exist in exactly one place that can be *read*: wherever they
  were generated, at generation time. After that, GitHub can only *use* them, not
  reveal them.
- **The `.jks` keystore file and its passwords must be backed up somewhere outside of
  GitHub Actions** — a password manager, an encrypted archive in cloud storage,
  wherever you keep durable secrets. If this machine disappears before that backup
  happens, the signing identity is gone for good, and every future release would need a
  new key (breaking update continuity for this app on any phone that already has it).
- If you don't already have that backup: pull the keystore down while you still can.
  Locally it's at `signing/rokid-glasses-assistant-release.jks` in the working tree that
  generated it (gitignored, so it only exists on disk, not in the repo). Store it plus
  the store/key passwords (they're identical — PKCS12 keystores require store and key
  password to match) somewhere durable.

## How CI signs a release

`app/build.gradle.kts` reads a `keystore.properties` file (never committed) for release
signing config, falling back to unsigned if it's absent — so `assembleDebug` and even
`assembleRelease` still work with a clean checkout and no secrets, they just produce an
unsigned APK. `.github/workflows/release.yml` generates that file at build time from the
four repo secrets, decoding `KEYSTORE_BASE64` back into a `.jks`, and deletes both the
decoded keystore and `keystore.properties` immediately after the build step, win or
lose.

## Local release builds

Copy `keystore.properties.example` to `keystore.properties` (gitignored) and fill in the
real values, or point `storeFile` at wherever you keep the keystore locally:

```
storeFile=/absolute/or/relative/path/to/release.jks
storePassword=...
keyAlias=rokid-release
keyPassword=...
```

Then `./gradlew assembleRelease`.

## Recovery on a fresh machine

1. Clone the repo. `assembleDebug`/tests/CI all work immediately — no signing secrets
   needed for anything except a *release* build with the *original* signing identity.
2. To cut a release build locally: recover the keystore + passwords from wherever they
   were backed up (see above), write `keystore.properties` pointing at it, done.
3. GitHub Actions doesn't need anything from this machine — the four secrets already
   live on the repo (Settings → Secrets and variables → Actions) and keep working
   regardless of what happens to any development machine, as long as nobody deletes
   them from GitHub.
4. If the keystore is well and truly lost (no backup existed, and it's gone): there is
   no way to produce an update recognized by Android as coming from the same app. The
   only path forward is a new key, a new signing identity, and telling anyone with the
   app installed to uninstall/reinstall. Avoid this by doing the backup in the first
   bullet under "What absolutely must not be lost."

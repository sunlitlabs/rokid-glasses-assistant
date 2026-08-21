# Versioning

- **`VERSION`** (repo root) holds a human-controlled `MAJOR.MINOR` string, e.g. `0.1`.
  Bump it by hand for meaningful milestones.
- **`versionCode`** = the GitHub Actions run number of the release workflow
  (`github.run_number`), passed in via the `APP_VERSION_CODE` env var. Monotonically
  increasing for as long as the release workflow exists under its current name, which is
  exactly what Android requires for updates to be recognized as newer.
- **`versionName`** = `"${VERSION}.${run_number}"`, e.g. `0.1.42`, passed in via
  `APP_VERSION_NAME`.
- Local builds (no CI env vars set) default to `versionCode = 1`, `versionName =
  "0.1.0-dev"` — see `app/build.gradle.kts`. Good enough for local testing; only CI
  builds are meant to be installed as "the app" on a phone long-term.
- Each release build gets tagged `v<versionName>` and published as a GitHub Release —
  see [DISTRIBUTION.md](DISTRIBUTION.md).

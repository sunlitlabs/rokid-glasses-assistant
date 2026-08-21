# Getting builds onto your phone

## Decision

**Primary path: GitHub Releases + Obtainium.** Every push to `main` builds a signed
release APK and publishes it as a GitHub Release (`.github/workflows/release.yml`) —
this works today, with the GitHub auth already set up for this repo, and needs no
additional account/project setup at all. **Firebase App Distribution is wired in as a
secondary path** that activates automatically once its secrets are added (see below) —
useful mainly if you want push-style install notifications instead of checking
Obtainium.

This is a deliberate deviation from the original "Firebase is my preferred solution"
default, made because Firebase requires a real external-account step (a Firebase
project + a service account) that I can't do for you, while GitHub Releases needed zero
extra setup and gets you the same "new build → tap update → install" experience.

### Comparison

| | one-time setup | ongoing friction | private-repo support | CI automation | reliability |
|---|---|---|---|---|---|
| **GitHub Releases + Obtainium** | Install Obtainium, add this repo once with a GitHub PAT | Obtainium checks in the background, notifies, tap to install | Yes (PAT) | `softprops/action-gh-release`, already wired | GitHub's own release infra; very high |
| Firebase App Distribution | Create Firebase project, add Android app, create a service account, add testers group, install Firebase App Tester on phone | Push notification/email per build, tap to install | Yes | `wzieba/Firebase-Distribution-Github-Action`, wired but inactive until secrets exist | Google-hosted; very high |
| Google Play internal testing | Play Console account/fees, app listing, internal track setup | Auto-updates like any Play app | Yes (internal track) | Needs Play publishing API + service account | Highest, but heaviest one-time setup |
| Manual APK transfer | None | You, manually, every time | N/A | N/A | Exactly what this project exists to avoid |

## Your phone setup (do this once)

1. Install [Obtainium](https://github.com/ImranR98/Obtainium) from its own GitHub
   Releases (it's not on the Play Store) — it's the app that turns "new GitHub Release"
   into "tap to update" on your Galaxy S24 FE.
2. Generate a GitHub **fine-grained personal access token** scoped to just this repo,
   read-only on Contents (Settings → Developer settings → Personal access tokens →
   Fine-grained tokens). This is what lets Obtainium see releases on a private repo.
3. In Obtainium: Add App → paste this repo's URL → when prompted for a source, give it
   the PAT from step 2. Obtainium will pick up the current release immediately and check
   for new ones automatically afterward.
4. Install the APK Obtainium offers you the first time (Android will ask you to allow
   installs from Obtainium — allow it, once).

From then on: new build lands on `main` → release workflow runs → Obtainium notices →
you tap update → done.

## Optional: also enabling Firebase App Distribution

Everything on the CI/repo side is already in place — `release.yml`'s Firebase step is
gated on two secrets and silently skips itself if they're absent. To turn it on, **you**
need to (this requires your Google account, so I can't do it for you):

1. Create a Firebase project at [console.firebase.google.com](https://console.firebase.google.com)
   (any name; doesn't need to be public).
2. Add an Android app to it with application ID `com.sunlitlabs.rokidassistant`. Note
   the **App ID** it gives you (looks like `1:1234567890:android:abcdef...`).
3. Enable **App Distribution** for that app in the Firebase console.
4. Create a Google Cloud service account with the **Firebase App Distribution Admin**
   role on that project, and download its JSON key
   (console.cloud.google.com → IAM & Admin → Service Accounts, on the same GCP project
   Firebase created).
5. In App Distribution, create a tester group named `testers` and add your own email —
   this matches the `groups: testers` in `release.yml`; rename both together if you'd
   rather call it something else.
6. Add two repo secrets (Settings → Secrets and variables → Actions on GitHub):
   - `FIREBASE_APP_ID` — the App ID from step 2.
   - `FIREBASE_SERVICE_ACCOUNT_JSON` — the entire contents of the JSON key from step 4.
7. Install the **Firebase App Tester** app on your phone (or just watch for the
   distribution email) and accept the tester invite.

The next push to `main` will then distribute through Firebase too, in addition to the
GitHub Release.

## Fallback

Every release is also just sitting on the repo's Releases page as a normal APK download
— if Obtainium and Firebase are both ever unavailable, that's always there as a manual
fallback.

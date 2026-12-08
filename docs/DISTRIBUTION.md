# Getting builds onto your phone

## How it works

Every push to `main` builds a signed release APK and publishes it as a GitHub Release
(`.github/workflows/release.yml`). The repo is public, and the app updates itself from
those releases (`update/`): it asks GitHub for the latest release on opening, on
returning to it (at most every 10 minutes) and on **Check Now** under Setup. A newer one
shows an **Install update** button. No token, Obtainium or other account is needed.

- Android always asks you to confirm an install; updates are never silent.
- Pre-releases are ignored.
- Debug builds never offer updates (different application id and signing key).
- The release APK must keep being signed with the same key — see [SIGNING.md](SIGNING.md).

## First install (once)

1. On the phone, open the repo's latest release on GitHub and download the APK.
2. Open it and allow your browser to install unknown apps.
3. The first time you tap **Install** inside the app, Android asks you to allow installs
   from the app itself. Allow it, then tap **Install** again.

## Because the repo is public

Never build a secret into the APK. The Anthropic API key is entered in the app and
stored only on the phone.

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
— if the in-app updater and Firebase are both ever unavailable, that's always there as a manual
fallback.

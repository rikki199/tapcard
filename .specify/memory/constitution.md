# Tap Card Constitution

## Core Principles

### I. Private by Design
- The card's details MUST travel inside the shared link (`#c=…`), the NFC message or the QR code.
  There is no server, account or database, and the app MUST NOT upload anything a person types.
- Only files the card owner chooses to publish (for example a photo or logo in `web/media/`) MAY be
  hosted, and only on the owner's own GitHub Pages site.
- New features that would need a server or collect data about customers MUST say so in their spec
  and need the owner's explicit approval.

Rationale: a business card is personal data; keeping it in the link keeps it under the owner's control.

### II. Works on Every Phone
- The person receiving a card MUST NOT need to install anything. Every share path MUST work with a
  current iPhone and a current Android phone, or the spec MUST name the phones it does not reach.
- Every tap feature MUST have a fallback that works everywhere: the QR code, the card link, or an
  NFC sticker.
- Known device limits (for example Xiaomi phones that cannot send by tap) MUST be shown to the user
  in plain words, with the fallback to use instead.

Rationale: a card that fails in front of a customer is worse than a paper card.

### III. One Card, Two Shells
- `web/index.html` is the single user interface. The Android app MUST show these same screens and
  add native code only for what a web page cannot do: NFC card emulation, system bars, contacts,
  sharing, the Quick Settings tile and updates.
- The JavaScript ↔ Android contract is the `TapCardNative` bridge. Any change to it MUST update both
  sides in the same change, and the page MUST keep working when the bridge is absent (the website).
- NFC tag logic lives in `android/nfc-core` as pure Kotlin with no Android dependency.

Rationale: one design to maintain; the website and the app can never drift apart.

### IV. The Customer's Language
- Everything a customer sees or receives (card page, saved contact, QR screen text, lead form) MUST
  exist in Slovak and English, chosen by the "Customer's language" switch.
- Translatable card fields come in pairs (for example `t`/`ts`, `b`/`bs`, `a`/`as`, `h`/`hs`); an
  empty field MUST fall back to the other language rather than show nothing.
- Links shared before a change MUST keep opening (unknown or missing fields are ignored; no `l`
  means English).

Rationale: the owner sells to Slovak and international customers.

### V. Proven Before Release (NON-NEGOTIABLE)
- NFC message bytes and tag emulation MUST be covered by `nfc-core` unit tests, checked against an
  independent NDEF library when the format changes.
- UI changes MUST be checked in a browser at phone widths 280–430 px, with normal and enlarged
  text, in light and dark mode, with no sideways scrolling.
- Kotlin changes MUST compile against the Android SDK (GitHub Actions) before a release is announced.
- Behaviour that only real phones can prove (tap between phones, installing updates) MUST be
  reported as untested until the owner confirms it on a device.

Rationale: the owner tests on real phones; everything that can be checked before that, is.

## Technical Constraints

- Website: static files in `web/`, published to GitHub Pages; works offline through `sw.js`.
- Android: Kotlin, minSdk 24, targetSdk 35, no third-party libraries in the app module.
- NFC: NFC Forum Type 4 tag emulation (AID `D2760000850101`), NDEF messages; contact as vCard 3.0.
- Card links SHOULD stay under ~490 bytes so they fit an NTAG215 sticker; the editor warns above it.
- Releases are signed with the permanent key protected by the `TAPCARD_KEY_PASSWORD` repository
  secret, so every version installs over the previous one.

## Release Workflow

- Releases happen only when the owner says "ok". Until then, changes are prepared, tested and shown
  to the owner (screenshots or a short list), then published together as one version, so the app
  updates once per batch.
- Every user-visible change bumps `versionCode` and `versionName` in `android/app/build.gradle.kts`
  and the cache name in `web/sw.js`.
- Pushing to `main` builds the app, publishes `tapcard.apk` and `version.json` as the latest GitHub
  release (which the in-app updater reads) and publishes the website.
- After a release, the downloaded `.apk` is checked: signed with the permanent key, bundled
  `index.html` identical to `web/index.html`.
- Commit messages explain why, and end with the attribution lines the project uses.

## Governance

- This constitution overrides other practices in this repository. Specs, plans and task lists
  produced with Spec Kit MUST state how they meet each principle, or justify an exception.
- Amendments are made with `/speckit-constitution`, recorded with a version bump:
  MAJOR for removing or redefining a principle, MINOR for a new principle or section,
  PATCH for wording only.
- Every release review checks Principle V before the release is announced to the owner.

**Version**: 1.1.0 | **Ratified**: 2026-11-30 | **Last Amended**: 2026-11-30

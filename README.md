<p align="center">
  <img src="docs/media/glisscall-logo.png" width="96" height="96" alt="Glisscall app icon">
</p>

<h1 align="center">Glisscall</h1>

<p align="center">
  <strong>Android calling in liquid glass.</strong><br>
  Fast, private, FOSS phone and dialer with live refraction, switchable glass styles, and fluid motion — part of <strong>Glissuite</strong>.
</p>

<p align="center">
  <a href="#features">Features</a> ·
  <a href="#privacy-by-design">Privacy</a> ·
  <a href="#glissuite">Glissuite</a> ·
  <a href="#getting-started">Getting started</a> ·
  <a href="docs/development.md">Development</a> ·
  <a href="UNLICENSE">Unlicense</a>
</p>

<p align="center">
  <a href="docs/media/recents-light.webp"><img src="docs/media/recents-light.webp" width="43%" alt="Glisscall light-mode recents screen with All and Missed glass pill filter, fictional call history, and floating refractive glass bottom dock"></a>
  <a href="docs/media/caller-dark.webp"><img src="docs/media/caller-dark.webp" width="43%" alt="Glisscall dark-mode liquid glass active caller menu with breathing halo, sculpted control deck, and End button"></a>
</p>

<p align="center"><sub>Light-mode recents and dark-mode liquid glass caller menu, captured on an Android 16 emulator with fictional calls.</sub></p>

## Features

- **Floating refractive glass dock.** Move between **Recents**, **Contacts**, **Settings**, and **Keypad** inside a floating capsule matching Glissend — live list refraction, velocity-stretched drag-scrubbing with haptic detents, and a detached expanding **Search** orb right after the keypad.
- **Liquid & Frosted glass styles.** Switch in place under **Settings → Appearance** between clear refractive **Liquid glass** and satin **Frosted glass**, or toggle between **Glisscall green** and Android’s dynamic **Wallpaper theme** with ambient glows and Inter Variable typography.
- **Recents with smart grouping & actions.** Filter instantly between **All** and **Missed** calls via the refractive segmented pill bar. Tap a row to call back, tap the info button for full chronological call history, **Message** (hands off to Glissend via `sms:`), **Copy**, **Block / Unblock**, or **Delete**. Long-press any entry for a liquid glass action overlay.
- **One-tap Contacts calling.** Browse Android contacts alphabetically in the second dock tab with crisp contact photos and tap any entry to place a call immediately.
- **Luminous liquid glass keypad with T9 search.** Tap the **Keypad** tab in the dock for a smooth 3×4 luminous glass dialer with live T9 contact chips, instant touch bloom, formatted tabular readout, **Add number** shortcut, voicemail button (or long-press `1`), long-press `0` for `+`, optional DTMF tones/haptics, and a glowing emerald filled call orb.
- **Aesthetic liquid glass caller menu.** Full-screen `InCallService` UI for incoming, outgoing, and active calls with breathing glass halo rings, quick-reply SMS decline menu, silence control, multi-call swap/merge banner, audio route picker (Earpiece, Speaker, Bluetooth, Headset), and an inline DTMF keypad inside the glass deck.

<p align="center">
  <a href="docs/media/keypad-dark.webp"><img src="docs/media/keypad-dark.webp" width="43%" alt="Glisscall dark-mode liquid glass keypad tab with formatted readout, T9 contact chips, luminous emerald call orb, and 4-tab floating dock"></a>
  <a href="docs/media/contacts-light.webp"><img src="docs/media/contacts-light.webp" width="43%" alt="Glisscall light-mode contacts directory tab with quick-call icons and floating glass bottom dock"></a>
</p>

<p align="center"><sub>Liquid glass dialer keypad with T9 matching and light-mode contacts directory tab, captured on an Android 16 emulator.</sub></p>

## Privacy by design

- **No account, analytics, or internet permission.** Glisscall never phones home, never logs phone numbers, caller identities, call history, or DTMF digits, and keeps Android backup and device transfer disabled for app-private data.
- **System telephony & minimal exports.** Android’s `CallLog` and `TelecomManager` remain the single source of truth. Only `MainActivity` and the `BIND_INCALL_SERVICE`-protected `GlisscallInCallService` are exported.
- **Private ongoing notifications.** Ongoing call notifications use `VISIBILITY_PRIVATE`, while incoming full-screen alerts expose Answer/Decline controls under `VISIBILITY_PUBLIC`.

## Glissuite

Glisscall is part of **Glissuite** — a suite of fast, privacy-respecting FOSS Android apps with a unified liquid glass aesthetic — alongside [Glissend](https://worktree.ca/charged/glissend) ([GitHub mirror](https://github.com/chargedcs/glissend)) and [Glisscalc](https://worktree.ca/charged/glisscalc) ([GitHub mirror](https://github.com/chargedcs/glisscalc)). All three apps share the [GlissUI](https://worktree.ca/charged/glissui) design-system backbone ([GitHub mirror](https://github.com/chargedcs/glissui), `dev.gliss:glissui:0.1.0`) for theme tokens, Inter Variable typography, Haze Glass 2.1.0 optics, floating dock physics, shared vector glyphs, contacts directory UI, and the Settings layout.

## Getting started

Glisscall supports **Android 13 or later**.

Install a signed APK, open Glisscall, and choose **Set as default phone app**. Android asks you to confirm the switch.

To build from source on x86-64 Linux with Nix (with [GlissUI](https://worktree.ca/charged/glissui) checked out beside this repository as `../glissui`, or published via `mavenLocal()`):

```sh
nix develop
./gradlew :app:assembleRelease :app:lintRelease
bash scripts/verify-release.sh
```

See the [development guide](docs/development.md) for SDK, emulator, smoke test, and signing details.

## Project links

- **Source Code**: [worktree.ca/charged/glisscall](https://worktree.ca/charged/glisscall)
- **Source Code (Mirror)**: [github.com/chargedcs/glisscall](https://github.com/chargedcs/glisscall)
- **Shared UI Library (GlissUI)**: [worktree.ca/charged/glissui](https://worktree.ca/charged/glissui) ([GitHub mirror](https://github.com/chargedcs/glissui))
- **Companion App (Glissend)**: [worktree.ca/charged/glissend](https://worktree.ca/charged/glissend) ([GitHub mirror](https://github.com/chargedcs/glissend))
- **Companion App (Glisscalc)**: [worktree.ca/charged/glisscalc](https://worktree.ca/charged/glisscalc) ([GitHub mirror](https://github.com/chargedcs/glisscalc))

## Licence

Glisscall’s original code is dedicated to the public domain under the [Unlicense](UNLICENSE). Haze Glass 2.1.0 and the Gradle wrapper use [Apache 2.0](app/src/main/assets/licenses/Apache-2.0.txt). Inter uses the [SIL Open Font License](app/src/main/assets/licenses/Inter-OFL.txt). The APK includes the project licence and [third-party notices](app/src/main/assets/licenses/Third-party.txt).

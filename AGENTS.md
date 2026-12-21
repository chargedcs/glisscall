# Glisscall

Glisscall is an original, privacy-first Android phone app with live refractive controls, built as the second app in the Gliss suite alongside [Glissend](https://worktree.ca/charged/glissend). Both apps share the [GlissUI](https://worktree.ca/charged/glissui) design-system library ([GitHub mirror](https://github.com/chargedcs/glissui)). Start with [the development guide](docs/development.md).

- Work on `master`. Commit only verified features, with both author and committer set to `Gemini <200291788+gemini-code-assist@users.noreply.github.com>` for the commit. Leave global Git identity alone.
- Keep SDKs, Gradle caches, emulator state, samples, and traces local. Run `nix develop` from the Git checkout so ignored local artifacts stay out of the flake input.
- Keep release signing keys and passwords outside the repository. The local personal release keystore lives at `~/.local/share/glisscall/signing/` (`glisscall-release.p12` and `password`); use `bash scripts/sign-release.sh [out.apk] [--install <serial>]` from `nix develop`.
- When asked for a release template, always provide both uploadable files with clickable paths—`work/releases/glisscall-<version>.apk` and `work/releases/glisscall-<version>.apk.sha256` (using the bare APK filename inside `.sha256` so `sha256sum -c` works directly; keep `.idsig` outside `work/releases/`)—along with tag `v<version>`, title `Glisscall <version>`, and copy-pasteable Canadian English release notes matching the Gliss suite format:
  1. Opening paragraph: `<Tagline> — **version <version>** (\`versionCode <N>\`) <concise summary of the release>.`
  2. `### What’s new` (bulleted list using `- **Feature**: Description.`).
  3. `### Requirements & privacy` (Android version/device requirements plus privacy guarantees).
  4. `### Verification` (`Download both \`glisscall-<version>.apk\` and \`glisscall-<version>.apk.sha256\` into the same directory and run:`, a fenced `sh` block with `sha256sum -c glisscall-<version>.apk.sha256`, and three bullets: `**APK SHA-256**`, `**Signing certificate**`, `**Certificate SHA-256**`).
- Whenever the app’s appearance, layout, or user-facing features change, update `README.md` and recapture the emulator screenshots in `docs/media/` (using fictional calls on a disposable emulator, encoded to WebP and visually verified) before releasing or handing off so documentation never shows outdated branding or UI.
- **Brand and trademark neutrality.** Never reference proprietary third-party operating systems, platform brands, vendor design talks, proprietary UI frameworks, or proprietary system fonts in source code, identifiers, comments, documentation, commit messages, or release notes. Describe the app purely in terms of Glisscall, GlissUI, and Android.
- Use only disposable emulators and synthetic call entries for testing. Every ADB command must use an explicit emulator serial. Never connect or access a physical phone unless the user explicitly asks to try the app and authorizes that session.
- Shared liquid-glass UI components, Inter Variable font, Haze Glass 2.1.0 optics, floating dock physics, contacts directory UI, and settings layout live in the sibling `../glissui` repository (`dev.gliss:glissui:0.1.0`, wired via composite build with `mavenLocal()` fallback).
- Debug and release use the same protected Telecom `InCallService` binding (`BIND_INCALL_SERVICE`). Keep demo mode debug-only (`BuildConfig.DEMO_ALLOWED`) and rerun `scripts/verify-release.sh` after manifest or role changes.
- Keep the Android app small. Never log phone numbers, caller names, call history, or DTMF digits. No analytics, accounts, network access, or app cloud backup.
- Original code uses the [Unlicense](UNLICENSE). Preserve third-party licences and notices in source and in the APK.

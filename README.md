<p align="center">
  <img src="docs/logo.jpg" width="130" alt="KHStudio Code" />
</p>

<h1 align="center">KHStudio Code</h1>

<p align="center">
  Customized Android IDE for on-device Android app development with an embedded Linux terminal, Git &amp; GitHub workflow, and multi-format release signing.
</p>

---

## Key Features

### Embedded Terminal & Linux Environment
- Built-in **PTY terminal** (`terminal-view` + `terminal-emulator`) running natively inside **KHStudio Code** — no external Termux app required.
- Quick **extra keys bar**: `ESC`, `TAB`, `CTRL`, `ALT`, arrow keys (`↑ ↓ ← →`), `/`, `-`, `|`, `HOME`, and `END`.
- Automated **Linux bootstrap installer** (`KhStudioBootstrapManager`) for `aarch64`, `arm`, `x86_64`, and `i686`:
  - Extracts into the internal `files/usr` sandbox with automatic Termux path rewriting.
  - Auto-generates `khstudio-apt.conf` and configures `APT_CONFIG`, `PREFIX`, `LD_LIBRARY_PATH`, and `TMPDIR`.
  - Upgrades the shell session automatically from `/system/bin/sh` to `bash`.
- Accessible both **inside projects** (`KHStudio Shell`) and **globally** from the main navigation drawer (`KHStudio Terminal`).

### Git & GitHub Integration
- Integrated **Git & GitHub** option inside the project options bottom sheet.
- Theme-aware card UI that adapts to **Light & Dark mode** with native `ic_github` icon and chevron styling.
- Configure default branch and access token via **Settings → Tools & Integration → Git & GitHub**.

### Build & Release Tools
- Multi-format **keystore selector** (`.jks`, `.bks`, `.p12`, `.pfx`).
- Integrated `KeystoreSelector` inside **Build Settings** for direct keystore switching in Release mode.
- Themed **Light/Dark splash overlay** with live status reporting.

## Technical Specifications

| Setting | Value |
| --- | --- |
| `compileSdk` | `37` |
| `targetSdk` | `28` *(enables direct binary execution from `files/usr`)* |
| `minSdk` | `26` |
| Active Branch | `feat/v8-khstudio` |

## Building

Build with **Gradle** or run the included **Android CI** workflow (`android.yml`) on GitHub Actions:

```bash
./gradlew assembleDebug
```

## License & Attribution

KHStudio Code is a fork/derivative build based on Sketchware Pro. The original base code remains under the terms in [LICENSE.md](LICENSE.md). All KHStudio Code modifications and enhancements are maintained separately by KHStudio.

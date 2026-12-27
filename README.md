# YamuziSU

<div align="center">
  <img src=".github/assets/yamuzisu-banner.svg" alt="YamuziSU banner" width="100%" />
  <br/>
  <b>Custom kernel-root manager built from scratch • Maintained by SANE HYUKE</b>
</div>

---

## About

**YamuziSU** is an independent Android manager app (built from scratch) with a neon cyan/violet UI.
It is designed to work with **KernelSU-family** kernels already installed on the device (compatibility via the standard `su` / `ksud` backend).

> This repository contains the YamuziSU Manager source (no forked KernelSU-Next codebase).

## Features

- Neon dark UI (YamuziSU identity)
- Kernel/backend status detection
- Module listing (via `ksud`/system module path)
- Built with Kotlin + Jetpack Compose + Material 3

## Build

```bash
cd manager
gradle :app:assembleDebug
```

CI builds run via GitHub Actions (`.github/workflows/build-manager.yml`).

## Maintainer

**SANE HYUKE**  
GitHub: https://github.com/SaneHyuke/YamuziSU

## License

Source in this repository is provided under the GPL-3.0 license (see `LICENSE` if present). YamuziSU name and branding assets belong to the maintainer.

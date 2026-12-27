# YamuziSU

<div align="center">
  <img src=".github/assets/yamuzisu-banner.svg" alt="YamuziSU banner" width="100%" />
  <br/>
  <b>Custom kernel-root manager built from scratch • Maintained by SANE HYUKE</b>
</div>

---

## About

**YamuziSU** is an independent Android manager app + kernel module (built from scratch) with a neon cyan/violet UI.

- **Manager:** Kotlin + Jetpack Compose (from scratch)
- **Kernel module:** from-scratch YamuziSU root module (`kernel/`) with sucompat + supercall
- **Targets:** GKI & non-GKI, Linux **5.10 / 5.15 / 6.1 / 6.6 / 6.12** (+ nearby 5.x/6.x)

> This repository is built from scratch (no forked KernelSU-Next codebase).

## Features

- Neon dark UI (YamuziSU identity)
- Kernel/backend status detection
- Module listing (via `ksud`/system module path)
- Built with Kotlin + Jetpack Compose + Material 3

## Kernel integration (GKI / non-GKI)

```bash
# GKI
cd <kernel-source>
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- --gki

# non-GKI
cd <kernel-source>
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- --nongki
```

Add to defconfig:
```
CONFIG_KPROBES=y
CONFIG_YAMUZISU=y
CONFIG_YAMUZISU_SUCOMPAT=y
```

## Build Manager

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

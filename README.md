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
- **susfs4ksu (opcional):** integração via `--susfs` (aplica patches upstream do susfs4ksu para o kernel detectado)

> This repository is built from scratch (no forked KernelSU-Next codebase).

## Features

- Neon dark UI (YamuziSU identity)
- Kernel/backend status detection
- Module listing (via `ksud`/system module path)
- Built with Kotlin + Jetpack Compose + Material 3

## Kernel integration (GKI / non-GKI)

Supports **5.10 / 5.15 / 6.1 / 6.6 / 6.12** (arm64). Works for GKI and non-GKI kernels.

```bash
# GKI (ex.: android13-5.15)
cd <kernel-source>
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- --gki

# GKI + susfs (upstream susfs4ksu, auto-mapped by kernel version)
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- --gki --susfs

# non-GKI (vendor/Samsung tree)
cd <kernel-source>
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- --nongki
```

Add to defconfig:
```conf
CONFIG_KPROBES=y
CONFIG_HAVE_KPROBES=y
CONFIG_KPROBE_EVENTS=y
CONFIG_YAMUZISU=y
CONFIG_YAMUZISU_SUCOMPAT=y
```

### Example: SM-A146M (Galaxy A14 5G) — Android 13, kernel 5.15.197 (GKI arm64)
1. Integrate with `--gki --susfs` (or `--nongki --susfs` if using Samsung vendor source).
2. Build boot image with your android13-5.15 toolchain and flash (unlocked bootloader).
3. Install YamuziSU Manager APK (Releases).
4. Verify:
   ```bash
   adb shell su -c id
   adb shell cat /proc/yamuzisu
   dmesg | grep YamuziSU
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

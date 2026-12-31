# YamuziSU

<div align="center">
  <img src=".github/assets/yamuzisu-banner.svg" alt="YamuziSU banner" width="100%" />
  <br/>
  <b>Custom kernel-root manager built from scratch • Maintained by SANE HYUKE</b>
  <br/>
  <a href="LICENSE"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/license-GPL%20v3-blue.svg"></a>
  <a href=".github/workflows/build-manager.yml"><img alt="Build: manager" src="https://img.shields.io/github/actions/workflow/status/SaneHyuke/YamuziSU/build-manager.yml?branch=main&label=manager%20build"></a>
</div>

---

## About

**YamuziSU** is an independent Next-Gen kernel-based root solution built from scratch: an Android manager app plus a from-scratch kernel module, with no dependency on legacy code.

- **Manager:** Kotlin + Jetpack Compose + Material 3 (from scratch, neon cyan / violet identity)
- **Kernel module:** from-scratch YamuziSU root module (`kernel/`) with sucompat + supercall + allowlist
- **Targets:** GKI & non-GKI, Linux **5.10 / 5.15 / 6.1 / 6.6 / 6.12 / 6.18** (+ nearby 5.x/6.x), arm64
- **susfs4ksu (opcional):** integração via `--susfs` (aplica patches upstream do susfs4ksu para o kernel detectado)

> This repository is built from scratch (no forked KernelSU-Next codebase).

## Features

- Neon dark UI (YamuziSU identity, `#00F0FF` / `#A855F7`)
- Real kernel status detection (version, `susfs4ksu`, SELinux, arch) via `/proc/yamuzisu`
- Superuser allowlist managed directly in the kernel (grant / deny / clear UIDs)
- Module manager for `/data/adb/yamuzisu/modules` (list, toggle, install `.zip`)
- Settings: log management, diagnostics export, default root behavior
- Built with Kotlin + Jetpack Compose + Material 3

## Kernel integration (GKI / non-GKI)

Supports **5.10 / 5.15 / 6.1 / 6.6 / 6.12 / 6.18** (arm64). Works for GKI and non-GKI kernels.

```bash
# GKI (ex.: android13-5.15)
cd <kernel-source>
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- --gki

# GKI + susfs (upstream susfs4ksu, auto-mapped by kernel version)
cd <kernel-source>
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- --gki --susfs

# non-GKI (vendor/Samsung tree)
cd <kernel-source>
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- --nongki

# Remove the integration later
cd <kernel-source>
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- --cleanup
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

## Manager

The `yamuzid` daemon and the manager APK communicate directly with the kernel module via
the `supercall` interface (`prctl` magic). No external shell commands are required to
grant or deny root access to apps — the manager syncs UIDs straight into the kernel
allowlist.

## Build Manager

```bash
cd manager
gradle :app:assembleDebug
```

### OTA releases

The release workflow publishes one signed manager APK for a matching version tag.
Android requires the same application ID and a compatible signing certificate for
updates. Increment `versionCode` for each release and keep the signing key across
builds.

Configure these GitHub Actions secrets before publishing.

- `YAMUZISU_KEYSTORE_BASE64` contains the base64-encoded signing keystore.
- `YAMUZISU_STORE_PASSWORD`, `YAMUZISU_KEY_ALIAS` and
  `YAMUZISU_KEY_PASSWORD` identify and unlock the signing key.

The workflow verifies the certificate against `manager/ota-signing-cert.sha256`
before publishing. This file contains the public fingerprint of the permanent key.
The local key and credentials are stored in
`~/.local/share/yamuzisu/signing/`. Back up both securely, with the password
stored separately. Never commit or share the private key.

To build and verify a local release with that key, run

```bash
GRADLE=gradle python3 scripts/build-release.py
```

The signed APK is copied to `dist/`. Use the same key for all future releases.
The GitHub Actions secrets must contain this same keystore and its credentials
for CI releases to succeed.

The public v2.3.1 APK inspected for this fix has an Android Debug certificate.
An existing installation signed with that certificate can only update with an
APK signed by its original private key (or a valid signing lineage). The public
APK cannot recover that key. If it is unavailable, a one-time uninstall and
reinstall is required and may erase app data. Use a securely managed release key
for subsequent updates.

Commit the version changes before creating the matching tag. A tag already
pointing to an older commit still runs that commit's workflow and builds its
version. For an existing published tag, coordinate any replacement of the tag
and release assets explicitly. The workflow does not rewrite tags automatically.

## Maintainer

**SANE HYUKE**  
GitHub: https://github.com/SaneHyuke/YamuziSU

## License

Source in this repository is provided under the **GPL-3.0** license (see `LICENSE`).
YamuziSU name and branding assets belong to the maintainer.

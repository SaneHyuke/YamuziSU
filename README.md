<p align="center">
  <img src=".github/assets/yamuzisu-banner.svg" alt="YamuziSU Banner" width="100%"/>
</p>

<p align="center">
  <strong>⚡ YamuziSU — Next-Gen Kernel-Based Root Solution for Android (GKI &amp; Non-GKI)</strong>
</p>

<p align="center">
  <sub>Maintainer: <strong>SANE HYUKE</strong></sub>
</p>

<p align="center">
  <a href="https://github.com/SaneHyuke/YamuziSU/releases/latest">
    <img src="https://img.shields.io/github/v/release/SaneHyuke/YamuziSU?label=Release&logo=github&color=00d4ff" alt="Latest Release">
  </a>
  <a href="https://github.com/SaneHyuke/YamuziSU/actions/workflows/build-manager-ci.yml">
    <img src="https://github.com/SaneHyuke/YamuziSU/actions/workflows/build-manager-ci.yml/badge.svg" alt="Build Manager CI">
  </a>
  <a href="https://github.com/SaneHyuke/YamuziSU/actions/workflows/release.yml">
    <img src="https://img.shields.io/github/actions/workflow/status/SaneHyuke/YamuziSU/release.yml?label=Release%20Build&logo=githubactions&logoColor=white" alt="Release Build">
  </a>
  <a href="https://github.com/SaneHyuke/YamuziSU/releases">
    <img src="https://img.shields.io/github/downloads/SaneHyuke/YamuziSU/total?label=Downloads&logo=github&color=7c4dff" alt="Downloads">
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-GPL--2.0-orange.svg?logo=gnu" alt="License: GPL v2">
  </a>
</p>

<p align="center">
  <a href="#-english">English</a> • <a href="#-português-brasil">Português (Brasil)</a>
</p>

---

## 🇬🇧 English

### What is YamuziSU?

**YamuziSU** is a custom fork of [KernelSU-Next](https://github.com/KernelSU-Next/KernelSU-Next) — a kernel-based root solution for Android. It brings root management, metamodules, and a modern Manager app with a neon-styled identity, plus automated CI builds and ready-to-install releases.

### ✨ Features

- 🛡️ **Kernel-level root & `su` management** — root handled inside the kernel, not in userspace.
- 🧩 **Metamodule system** — pluggable, systemless modifications (`/system`-less).
- 📱 **YamuziSU Manager** — modern Material 3 app to manage root, modules, and profiles.
- 🔒 **App Profile** — confine root power per app.
- 🧰 **Built-in SUSFS LKM loading** for supported GKI 2.0 devices.
- 🤖 **Automated CI/CD** — Manager APK, `ksud` binaries, and kernel driver checks on every push/tag.

### ✅ Compatibility

| Kernel | Notes |
|---|---|
| 5.10+ (GKI 2.0) | Prebuilt images & LKM/KMI supported |
| 4.19 – 5.4 (GKI 1.0) | Requires built-in driver (`CONFIG_KSU=y`) |
| < 4.14 (EOL) | Requires built-in driver (3.18+ experimental, may need backports) |

**Architectures:** `arm64-v8a`, `x86_64` (and `riscv64` for `ksud`).

### 🚀 Quick install (integrate into your kernel source)

Run this from the **root of your kernel source tree** (GKI or Non-GKI):

```bash
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -
```

To pin a specific tag/commit:

```bash
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s v1.0.0
```

Then enable in your kernel config:

```text
CONFIG_KSU=y
```

Build your kernel as usual. The script creates the `drivers/kernelsu` symlink and wires `Kconfig`/`Makefile` automatically (works for 5.10 / 6.1 / 6.6 / 6.12 / GKI & Non-GKI).

### 📦 Downloads

- **Manager APK & `ksud`:** grab the latest from [Releases](https://github.com/SaneHyuke/YamuziSU/releases/latest).
- CI artifacts are also produced by the [Build Manager CI](https://github.com/SaneHyuke/YamuziSU/actions/workflows/build-manager-ci.yml) workflow.

### 🛠️ Build from source

```bash
# Manager APK
cd manager
./gradlew clean assembleRelease

# ksud (Rust)
cd userspace/ksud
cargo build --release --target aarch64-linux-android
```

> Tip: `scripts/make_icons.py` regenerates the launcher icon PNGs from the SVG sources in `.github/assets/` (requires `cairosvg`).

### 🔐 Manager signature note

The kernel driver verifies the Manager by its **APK signing certificate** (size + SHA-256), configured via `KSU_NEXT_MANAGER_SIZE` / `KSU_NEXT_MANAGER_HASH` in `kernel/Kbuild` (or passed as make args / workflow inputs). If you sign the Manager with your own key, build the driver with your cert hash/size so the kernel recognizes your Manager.

### 🙏 Credits

- **Maintainer:** SANE HYUKE
- [KernelSU-Next](https://github.com/KernelSU-Next/KernelSU-Next) — upstream base of this fork.
- [KernelSU](https://github.com/tiann/KernelSU) — the original kernel-based root project.
- [Magisk](https://github.com/topjohnwu/Magisk) — the magic mask and root ecosystem inspiration.

### 📄 License

- Kernel directory: [GPL-2.0-only](LICENSE).

---

## 🇧🇷 Português (Brasil)

### O que é o YamuziSU?

**YamuziSU** é um fork personalizado do [KernelSU-Next](https://github.com/KernelSU-Next/KernelSU-Next) — uma solução de root baseada em kernel para Android. Traz gerenciamento de root, metamódulos e um app Manager moderno com identidade neon, além de CI/CD automatizado e releases prontas para instalar.

### ✨ Recursos

- 🛡️ **Root e gerenciamento de `su` no nível do kernel**.
- 🧩 **Sistema de metamódulos** — modificações systemless plugáveis.
- 📱 **YamuziSU Manager** — app Material 3 para gerenciar root, módulos e perfis.
- 🔒 **Perfil de aplicativo** — limita o poder do root por app.
- 🧰 **Carregamento integrado de SUSFS LKM** para dispositivos GKI 2.0 compatíveis.
- 🤖 **CI/CD automatizado** — APK do Manager, binários `ksud` e checagem do driver a cada push/tag.

### ✅ Compatibilidade

| Kernel | Observações |
|---|---|
| 5.10+ (GKI 2.0) | Imagens pré-compiladas e LKM/KMI suportados |
| 4.19 – 5.4 (GKI 1.0) | Requer driver embutido (`CONFIG_KSU=y`) |
| < 4.14 (EOL) | Requer driver embutido (3.18+ experimental) |

**Arquiteturas:** `arm64-v8a`, `x86_64` (e `riscv64` para o `ksud`).

### 🚀 Instalação rápida (integrar no source do seu kernel)

Execute na **raiz do source do seu kernel** (GKI ou Non-GKI):

```bash
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -
```

Para fixar uma tag/commit específico:

```bash
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s v1.0.0
```

Depois habilite na config do kernel:

```text
CONFIG_KSU=y
```

Compile o kernel normalmente. O script cria o symlink `drivers/kernelsu` e ajusta `Kconfig`/`Makefile` automaticamente (5.10 / 6.1 / 6.6 / 6.12 / GKI & Non-GKI).

### 📦 Downloads

- **Manager APK & `ksud`:** baixe a versão mais recente em [Releases](https://github.com/SaneHyuke/YamuziSU/releases/latest).

### 🔐 Nota sobre assinatura do Manager

O driver do kernel valida o Manager pelo **certificado de assinatura do APK** (tamanho + SHA-256), configurado por `KSU_NEXT_MANAGER_SIZE` / `KSU_NEXT_MANAGER_HASH` no `kernel/Kbuild` (ou via args de make / inputs do workflow). Se você assinar o Manager com sua própria chave, compile o driver com o hash/tamanho do seu certificado para que o kernel reconheça o seu Manager.

### 🙏 Créditos

- **Mantenedor:** SANE HYUKE
- [KernelSU-Next](https://github.com/KernelSU-Next/KernelSU-Next) — base upstream deste fork.
- [KernelSU](https://github.com/tiann/KernelSU) — projeto original.
- [Magisk](https://github.com/topjohnwu/Magisk) — inspiração do ecossistema root.

### 📄 Licença

- Diretório do kernel: [GPL-2.0-only](LICENSE).

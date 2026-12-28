#!/usr/bin/env bash
set -euo pipefail

# YamuziSU kernel integration script (from scratch)
# Usage:
#   curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- [--gki|--nongki] [--lkm] [--susfs]
#
# Modes:
#   --gki      Integrate into a GKI kernel source tree (common/ or kernel/common layout)
#   --nongki   Integrate into a non-GKI kernel source tree
#   --lkm      Only prepare out-of-tree/LKM build (no source patching)
#   --susfs    Also fetch/apply susfs4ksu patches for the detected kernel version (upstream)
#
# Supported targets (GKI & non-GKI): 5.10, 5.15, 6.1, 6.6, 6.12 (+ nearby 6.x)

MODE="gki"
LKM_ONLY=0
WITH_SUSFS=0

while [ $# -gt 0 ]; do
    case "$1" in
        --gki) MODE="gki"; shift ;;
        --nongki|--non-gki) MODE="nongki"; shift ;;
        --lkm) LKM_ONLY=1; shift ;;
        --susfs) WITH_SUSFS=1; shift ;;
        --help|-h)
            sed -n '1,60p' "$0"; exit 0 ;;
        *) echo "[YamuziSU] Unknown arg: $1" >&2; shift ;;
    esac
done

echo "[YamuziSU] kernel setup (from scratch) mode=$MODE lkm_only=$LKM_ONLY"

# Detect kernel root
KROOT="."
if [ -f "Makefile" ] && grep -q "VERSION =" Makefile; then
    KROOT="."
elif [ -f "../Makefile" ] && grep -q "VERSION =" ../Makefile; then
    KROOT=".."
fi

KVER=""
if [ -f "$KROOT/Makefile" ]; then
    V=$(grep -m1 "^VERSION" "$KROOT/Makefile" | awk '{print $3}')
    P=$(grep -m1 "^PATCHLEVEL" "$KROOT/Makefile" | awk '{print $3}')
    S=$(grep -m1 "^SUBLEVEL" "$KROOT/Makefile" | awk '{print $3}')
    KVER="${V}.${P}.${S}"
fi

echo "[YamuziSU] Kernel source: $KROOT (detected ${KVER:-unknown})"

case "${KVER:-}" in
    5.10.*|5.15.*|6.1.*|6.6.*|6.12.*|6.*|5.*)
        echo "[YamuziSU] Kernel version ${KVER:-unknown} is in supported range (5.10+)." ;;
    "")
        echo "[YamuziSU] Could not detect kernel version (continuing; ensure >= 5.10)." ;;
    *)
        echo "[YamuziSU] Warning: ${KVER} not in tested list (5.10/5.15/6.1/6.6/6.12). Continuing." ;;
esac

# Resolve driver source location (this repo's kernel/ dir if present, else fetch)
SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]:-$0}")" && pwd)"
SRC_DIR=""
if [ -f "$SCRIPT_DIR/main.c" ] && [ -f "$SCRIPT_DIR/Kconfig" ]; then
    SRC_DIR="$SCRIPT_DIR"
elif [ -f "./kernel/main.c" ]; then
    SRC_DIR="./kernel"
else
    echo "[YamuziSU] Fetching kernel sources from GitHub..."
    TMPDIR="$(mktemp -d)"
    git clone --depth=1 https://github.com/SaneHyuke/YamuziSU "$TMPDIR/yamuzisu"
    SRC_DIR="$TMPDIR/yamuzisu/kernel"
fi

DEST="$KROOT/drivers/yamuzisu"
mkdir -p "$DEST"
cp -f "$SRC_DIR"/*.c "$SRC_DIR"/*.h "$SRC_DIR"/Makefile "$SRC_DIR"/Kconfig "$SRC_DIR"/Kbuild "$DEST"/
echo "[YamuziSU] Copied driver to $DEST"

if [ "$LKM_ONLY" = "1" ]; then
    echo "[YamuziSU] LKM-only mode. Build with:"
    echo "  make -C <kernel_out> M=\$PWD/$DEST modules"
    exit 0
fi

# Hook into drivers/Kconfig and drivers/Makefile
DK="$KROOT/drivers/Kconfig"
DM="$KROOT/drivers/Makefile"

if [ -f "$DK" ] && ! grep -q 'drivers/yamuzisu/Kconfig' "$DK"; then
    printf '\nsource "drivers/yamuzisu/Kconfig"\n' >> "$DK"
    echo "[YamuziSU] Added to drivers/Kconfig"
else
    echo "[YamuziSU] drivers/Kconfig already hooked or missing"
fi

if [ -f "$DM" ] && ! grep -q 'yamuzisu' "$DM"; then
    printf '\nobj-$(CONFIG_YAMUZISU) += yamuzisu/\n' >> "$DM"
    echo "[YamuziSU] Added to drivers/Makefile"
else
    echo "[YamuziSU] drivers/Makefile already hooked or missing"
fi

# Optional: susfs4ksu integration (upstream patches)
if [ "$WITH_SUSFS" = "1" ]; then
    echo "[YamuziSU] susfs requested: fetching upstream susfs4ksu..."
    SUSFS_BRANCH=""
    case "${KVER:-}" in
        5.10.*) SUSFS_BRANCH="gki-android12-5.10" ;;
        5.15.*) SUSFS_BRANCH="gki-android13-5.15" ;;
        6.1.*)  SUSFS_BRANCH="gki-android14-6.1" ;;
        6.6.*)  SUSFS_BRANCH="gki-android15-6.6" ;;
        *)      SUSFS_BRANCH="" ;;
    esac
    if [ -z "$SUSFS_BRANCH" ]; then
        echo "[YamuziSU] susfs: no auto-mapped branch for kernel ${KVER:-unknown}. Use 5.10/5.15/6.1/6.6 or apply susfs manually."
    else
        SUSFS_TMP="$(mktemp -d)"
        if git clone --depth=1 -b "$SUSFS_BRANCH" https://gitlab.com/simonpunk/susfs4ksu.git "$SUSFS_TMP/susfs4ksu"; then
            # Copy fs/ and include/ additions when present (upstream layout)
            if [ -d "$SUSFS_TMP/susfs4ksu/kernel_patches/fs" ]; then
                cp -rv "$SUSFS_TMP/susfs4ksu/kernel_patches/fs/"* "$KROOT/fs/" 2>/dev/null || true
            fi
            if [ -d "$SUSFS_TMP/susfs4ksu/kernel_patches/include/linux" ]; then
                cp -rv "$SUSFS_TMP/susfs4ksu/kernel_patches/include/linux/"* "$KROOT/include/linux/" 2>/dev/null || true
            fi
            # Apply patch file if provided for this branch
            PATCH_FILE=$(find "$SUSFS_TMP/susfs4ksu/kernel_patches" -maxdepth 2 -name "*.patch" | head -n 1 || true)
            if [ -n "${PATCH_FILE:-}" ] && [ -f "$PATCH_FILE" ]; then
                echo "[YamuziSU] Applying susfs patch: $PATCH_FILE"
                (cd "$KROOT" && patch -p1 --forward < "$PATCH_FILE") || echo "[YamuziSU] susfs patch had conflicts; review manually."
            else
                echo "[YamuziSU] susfs sources copied (no single .patch file found). Check upstream README for your branch."
            fi
            echo "[YamuziSU] susfs ($SUSFS_BRANCH) integration step finished."
        else
            echo "[YamuziSU] susfs clone failed. Check network/branch: $SUSFS_BRANCH"
        fi
        rm -rf "$SUSFS_TMP"
    fi
fi

# GKI/non-GKI config hint
CFG_NOTE="CONFIG_YAMUZISU=y
CONFIG_YAMUZISU_SUCOMPAT=y
# YamuziSU requires KPROBES
CONFIG_KPROBES=y
CONFIG_HAVE_KPROBES=y
CONFIG_KPROBE_EVENTS=y"

if [ "$WITH_SUSFS" = "1" ]; then
CFG_NOTE="$CFG_NOTE

# susfs4ksu (upstream)
CONFIG_KSU_SUSFS=y
CONFIG_KSU_SUSFS_SUS_PATH=y
CONFIG_KSU_SUSFS_SUS_MOUNT=y
CONFIG_KSU_SUSFS_SUS_KSTAT=y
CONFIG_KSU_SUSFS_SPOOF_UNAME=y
CONFIG_KSU_SUSFS_ENABLE_LOG=y
CONFIG_KSU_SUSFS_HIDE_KSU_SUSFS_SYMBOLS=y
CONFIG_KSU_SUSFS_SPOOF_CMDLINE_OR_BOOTCONFIG=y
CONFIG_KSU_SUSFS_OPEN_REDIRECT=y"
fi

echo ""
echo "[YamuziSU] Integration complete ($MODE)."
echo "Add these to your defconfig (GKI: gki_defconfig / non-GKI: your defconfig):"
echo "----------------------------------------"
echo "$CFG_NOTE"
echo "----------------------------------------"
echo "Then build your kernel as usual."
echo "YamuziSU: https://github.com/SaneHyuke/YamuziSU"

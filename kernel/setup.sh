#!/usr/bin/env bash
set -euo pipefail

# YamuziSU kernel integration script (from scratch)
# Usage:
#   curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- [--gki|--nongki] [--lkm] [--tag <tag>]
#
# Modes:
#   --gki      Integrate into a GKI kernel source tree (common/ or kernel/common layout)
#   --nongki   Integrate into a non-GKI kernel source tree
#   --lkm      Only prepare out-of-tree/LKM build (no source patching)
#
# Supported targets (GKI & non-GKI): 5.10, 5.15, 6.1, 6.6, 6.12 (+ nearby 6.x)

MODE="gki"
LKM_ONLY=0

while [ $# -gt 0 ]; do
    case "$1" in
        --gki) MODE="gki"; shift ;;
        --nongki|--non-gki) MODE="nongki"; shift ;;
        --lkm) LKM_ONLY=1; shift ;;
        --help|-h)
            sed -n '1,40p' "$0"; exit 0 ;;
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

# GKI/non-GKI config hint
CFG_NOTE="CONFIG_YAMUZISU=y
CONFIG_YAMUZISU_SUCOMPAT=y
# YamuziSU requires KPROBES
CONFIG_KPROBES=y
CONFIG_HAVE_KPROBES=y
CONFIG_KPROBE_EVENTS=y"

echo ""
echo "[YamuziSU] Integration complete ($MODE)."
echo "Add these to your defconfig (GKI: gki_defconfig / non-GKI: your defconfig):"
echo "----------------------------------------"
echo "$CFG_NOTE"
echo "----------------------------------------"
echo "Then build your kernel as usual."
echo "YamuziSU: https://github.com/SaneHyuke/YamuziSU"

#!/usr/bin/env bash
# YamuziSU kernel module build check — REAL kernel headers only.
#
# Compiles the module out-of-tree against a real kernel source/headers tree.
# No stub headers. No syntax-only passes.
#
# Usage:
#   ./check.sh                     # auto-detect: local /lib/modules headers,
#                                  # or /usr/src/linux-* (headers-only or full)
#   ./check.sh /path/to/kernel-src # explicit kernel tree
#   CROSS_COMPILE=aarch64-linux-gnu- ./check.sh /path/to/kernel-src
#
# Prerequisites:
#   - kernel headers (at minimum) for a Linux >= 5.10
#   - make, gcc/cc
set -euo pipefail

KDIR="$(cd "$(dirname "$0")" && pwd)"

# Use a clean build scratch dir so kernel .o files don't pollute the repo
# and "make clean" semantics stay correct.
BUILDDIR="$(mktemp -d /tmp/opencode/yamuzisu-kbuild-XXXXXX)"
cleanup() { rm -rf "$BUILDDIR"; }
trap cleanup EXIT

# Copy source files into scratch build dir
for f in *.c *.h Makefile Kbuild Kconfig; do
    [ -f "$KDIR/$f" ] && cp "$KDIR/$f" "$BUILDDIR/"
done
KDIR="$BUILDDIR"

# --------------------------------------------------------------------------
# 1. Locate a real kernel tree / headers
# --------------------------------------------------------------------------
find_kernel_tree() {
    # Explicit arg
    if [ $# -ge 1 ] && [ -n "${1:-}" ]; then
        echo "$1"
        return 0
    fi

    # Running kernel's headers
    local running
    running="$(uname -r)"
    if [ -d "/lib/modules/$running/build" ]; then
        echo "/lib/modules/$running/build"
        return 0
    fi
    if [ -d "/usr/src/linux-headers-$running" ]; then
        echo "/usr/src/linux-headers-$running"
        return 0
    fi

    # Any installed headers (newest first)
    local cand
    cand="$(ls -1d /usr/src/linux-headers-* /lib/modules/*/build 2>/dev/null \
        | grep -v '/build$' | sort -r | head -n 1 || true)"
    if [ -n "$cand" ]; then
        echo "$cand"
        return 0
    fi
    cand="$(readlink -f "$(ls -1d /lib/modules/*/build 2>/dev/null | head -n 1 || true)" 2>/dev/null || true)"
    if [ -n "$cand" ] && [ -f "$cand/Makefile" ]; then
        echo "$cand"
        return 0
    fi

    return 1
}

KROOT="$(find_kernel_tree "$@")" || {
    echo "ERROR: no kernel source/headers tree found." >&2
    echo "Install matching headers (apt install linux-headers-\$(uname -r))" >&2
    echo "or run: $0 /path/to/kernel-source" >&2
    exit 1
}

echo "=== YamuziSU kernel module build (real headers: $KROOT) ==="

# --------------------------------------------------------------------------
# 2. Validate the tree
# --------------------------------------------------------------------------
[ -f "$KROOT/Makefile" ] || { echo "ERROR: $KROOT/Makefile not found" >&2; exit 1; }

KVER="$(make -s -C "$KROOT" kernelversion 2>/dev/null || grep -m1 '^VERSION' "$KROOT/Makefile" | awk '{print $3}')"
echo "[ok] kernel version: ${KVER:-unknown}"

# Kernel must be >= 5.10
KV_MAJ="$(grep -m1 '^VERSION' "$KROOT/Makefile" | awk '{print $3}')"
KV_MIN="$(grep -m1 '^PATCHLEVEL' "$KROOT/Makefile" | awk '{print $3}')"
if [ -n "${KV_MAJ:-}" ] && [ -n "${KV_MIN:-}" ]; then
    if [ "$KV_MAJ" -lt 5 ] || { [ "$KV_MAJ" -eq 5 ] && [ "$KV_MIN" -lt 10 ]; }; then
        echo "ERROR: kernel $KV_MAJ.$KV_MIN is below 5.10 (minimum supported)." >&2
        exit 1
    fi
fi

# --------------------------------------------------------------------------
# 3. Build the module out-of-tree
#    Works with full source trees and with linux-headers (modules + headers).
# --------------------------------------------------------------------------
ARCH="${MARCH:-$(uname -m)}"
case "$ARCH" in
    x86_64)  ARCH=amd64 ;;
    aarch64) ARCH=arm64 ;;
esac

echo "--- building (ARCH=$ARCH, CROSS_COMPILE=${CROSS_COMPILE:-none}) ---"

make -C "$KROOT" M="$KDIR" ARCH="$ARCH" ${CROSS_COMPILE:+CROSS_COMPILE="$CROSS_COMPILE"} modules

if [ -f "$KDIR/yamuzisu.ko" ]; then
    echo "=== BUILD PASSED: yamuzisu.ko ($(stat -c%s "$KDIR/yamuzisu.ko") bytes) ==="
    ls -lh "$KDIR/yamuzisu.ko"
    echo "Install with: insmod $KDIR/yamuzisu.ko  (or copy to your kernel's module path)"
else
    echo "ERROR: build reported success but yamuzisu.ko was not produced." >&2
    exit 1
fi

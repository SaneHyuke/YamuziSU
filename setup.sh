#!/usr/bin/env bash
set -euo pipefail

# YamuziSU root entrypoint
#
# This script is a dispatcher. All kernel-integration logic lives in
#   kernel/setup.sh
# Run that file directly (or via curl) from inside your kernel source tree:
#
#   cd <kernel-source>
#   curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" \
#     | bash -s -- --gki [--susfs]
#
# Flags:
#   --gki       GKI kernel tree (common/ or kernel/common layout)
#   --nongki    non-GKI / vendor / OEM kernel tree
#   --susfs     Also apply upstream susfs4ksu patches for the detected kernel
#   --cleanup   Remove the copied driver and in-tree hooks from the kernel tree
#   --lkm       LKM-only mode (no in-tree Kconfig/Makefile patching)
#
# Supported kernel versions (GKI & non-GKI, arm64): 5.10, 5.15, 6.1, 6.6, 6.12, 6.18

echo "[YamuziSU] https://github.com/SaneHyuke/YamuziSU"
echo
echo "Kernel integration (run this from inside your kernel source tree):"
echo '  cd <kernel-source>'
echo '  curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" \\'
echo "    | bash -s -- --gki [--susfs]"
echo '  curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" \\'
echo "    | bash -s -- --nongki [--susfs]"
echo "  curl -LSs \"https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh\" | bash -s -- --cleanup"
echo
echo "Build manager (from repo root):"
echo "  cd manager && gradle :app:assembleDebug"
echo

# Forward all arguments to the real kernel setup script
if [ $# -gt 0 ]; then
    SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]:-$0}")" && pwd)"
    exec bash "$SCRIPT_DIR/kernel/setup.sh" "$@"
fi

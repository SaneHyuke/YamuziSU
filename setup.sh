#!/usr/bin/env bash
set -euo pipefail

# YamuziSU setup entrypoint
# - Manager: built from scratch (this repo)
# - Kernel: from-scratch YamuziSU kernel module (GKI & non-GKI)

echo "[YamuziSU] https://github.com/SaneHyuke/YamuziSU"
echo
echo "Kernel integration (GKI / non-GKI, 5.10/5.15/6.1/6.6/6.12+):"
echo "  curl -LSs \"https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh\" | bash -s -- --gki"
echo "  curl -LSs \"https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh\" | bash -s -- --nongki"
echo
echo "Build manager:"
echo "  cd manager && gradle :app:assembleDebug"

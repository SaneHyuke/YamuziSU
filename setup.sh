#!/usr/bin/env bash
set -euo pipefail

# YamuziSU helper setup (manager-only repo).
# This repo ships the YamuziSU Manager (built from scratch).
# It does NOT embed a kernel source. Use a KernelSU/KernelSU-Next compatible kernel on your device.

echo "[YamuziSU] Manager-only repository."
echo "Build the manager:"
echo "  cd manager && gradle :app:assembleDebug"
echo
echo "Project: https://github.com/SaneHyuke/YamuziSU"

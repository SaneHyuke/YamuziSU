# YamuziSU Kernel (from scratch)

From-scratch kernel module for YamuziSU root support.

## Supported targets
- **GKI** and **non-GKI**
- Linux kernels: **5.10, 5.15, 6.1, 6.6, 6.12** (and nearby 5.x/6.x with kprobes)

> Note: "7.3.2" is not a Linux kernel version. If you meant a device/kernel build number, use the matching base kernel (5.10/5.15/6.1/6.6/6.12).

## How it works
- Hooks `security_task_prctl` (kprobe) for YamuziSU supercall (and KernelSU-compat version query).
- Grants root credentials to allowed UIDs via supercall.
- `sucompat`: grants root when an allowed UID execs `su` (for `su`/shell-based managers).

## Integrate (GKI)
```bash
cd <kernel-source>
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- --gki
```

## Integrate (non-GKI)
```bash
cd <kernel-source>
curl -LSs "https://raw.githubusercontent.com/SaneHyuke/YamuziSU/main/kernel/setup.sh" | bash -s -- --nongki
```

Add to defconfig:
```
CONFIG_KPROBES=y
CONFIG_YAMUZISU=y
CONFIG_YAMUZISU_SUCOMPAT=y
```

## Build as LKM (out-of-tree)
```bash
make -C <kernel_build_out> M=$PWD/kernel modules
```

## Status
This is an initial from-scratch implementation focused on core root enablement + compatibility.
Test on your target kernel/config and report dmesg logs (`YamuziSU:`).

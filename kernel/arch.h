#ifndef _YAMUZISU_ARCH_H
#define _YAMUZISU_ARCH_H

#include <linux/version.h>

#if LINUX_VERSION_CODE < KERNEL_VERSION(5, 10, 0)
#error "YamuziSU requires Linux kernel >= 5.10"
#endif

#if defined(CONFIG_ARM64)
#define YSU_ARCH "arm64"
#elif defined(CONFIG_X86_64)
#define YSU_ARCH "x86_64"
#elif defined(CONFIG_RISCV)
#define YSU_ARCH "riscv64"
#else
#define YSU_ARCH "unknown"
#endif

/*
 * GKI mode is set via CONFIG_YAMUZISU_GKI when built as in-tree module
 * into a GKI kernel. When not set, assume non-GKI.
 */
#if defined(CONFIG_YAMUZISU_GKI)
#define YSU_MODE_GKI 1
#else
#define YSU_MODE_GKI 0
#endif

#endif /* _YAMUZISU_ARCH_H */

#ifndef _YAMUZISU_KSU_H
#define _YAMUZISU_KSU_H

#include <linux/types.h>
#include <linux/version.h>

#define YAMUZISU_NAME "YamuziSU"
#define YAMUZISU_VERSION 1
#define YAMUZISU_VERSION_STR "1.0.0"

/* prctl magic for manager <-> kernel communication */
#define YAMUZISU_PRCTL_MAGIC 0x59414D55 /* 'YAMU' */

#define YAMUZISU_CMD_GET_VERSION   1
#define YAMUZISU_CMD_IS_ALLOWED    2
#define YAMUZISU_CMD_ALLOW_UID     3
#define YAMUZISU_CMD_DENY_UID      4
#define YAMUZISU_CMD_GET_ALLOWLIST 5
#define YAMUZISU_CMD_GET_MANAGER   6
#define YAMUZISU_CMD_SET_MANAGER   7

/* Keep KernelSU-compatible magic as optional alias so ecosystem tools can detect */
#define KSU_COMPAT_MAGIC 0xDEADBEEF
#define KSU_COMPAT_GET_VERSION 2

#endif /* _YAMUZISU_KSU_H */

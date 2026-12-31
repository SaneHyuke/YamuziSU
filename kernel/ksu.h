#ifndef _YAMUZISU_KSU_H
#define _YAMUZISU_KSU_H

#include <linux/types.h>
#include <linux/version.h>
#include <linux/err.h>

#define YAMUZISU_NAME "YamuziSU"
#define YAMUZISU_VERSION 3
#define YAMUZISU_VERSION_STR "2.0.0"

/* prctl magic for manager <-> kernel communication */
#define YAMUZISU_PRCTL_MAGIC 0x59414D55 /* 'YAMU' */

/*
 * Super-call commands
 *
 * arg2 = uid (for ALLOW/DENY/IS_ALLOWED)
 * arg3 = max count (for GET_ALLOWLIST)
 * arg4 = pointer in userspace (optional result pointer)
 */
#define YAMUZISU_CMD_GET_VERSION   1
#define YAMUZISU_CMD_IS_ALLOWED    2
#define YAMUZISU_CMD_ALLOW_UID     3
#define YAMUZISU_CMD_DENY_UID      4
#define YAMUZISU_CMD_GET_ALLOWLIST 5
#define YAMUZISU_CMD_GET_MANAGER   6
#define YAMUZISU_CMD_SET_MANAGER   7
#define YAMUZISU_CMD_CLEAR_ALLOWLIST 8
#define YAMUZISU_CMD_GET_INFO      9

/*
 * Info block returned by YAMUZISU_CMD_GET_INFO.
 * Userspace must allocate a buffer of this size and pass its address
 * as arg4.
 */
struct yamuzisu_info {
    u32 version;        /* YAMUZISU_VERSION */
    u32 allow_count;    /* number of UIDs in the allowlist */
    u32 manager_uid;    /* (u32)-1 if unset */
    u32 selinux_state;  /* 0=enforcing 1=permissive 2=disabled */
    u32 mode;           /* 0=unknown 1=gki 2=nongki */
};

/* Keep KernelSU-compatible magic as optional alias so ecosystem tools can detect */
#define KSU_COMPAT_MAGIC 0xDEADBEEF
#define KSU_COMPAT_GET_VERSION 2

#endif /* _YAMUZISU_KSU_H */

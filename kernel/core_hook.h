#ifndef _YAMUZISU_CORE_HOOK_H
#define _YAMUZISU_CORE_HOOK_H

#include <linux/types.h>

int  yamuzisu_core_init(void);
void yamuzisu_core_exit(void);

/*
 * Handle a supercall from userspace (prctl magic).
 *
 *  magic  - YAMUZISU_PRCTL_MAGIC or KSU_COMPAT_MAGIC
 *  cmd    - command code (YAMUZISU_CMD_*)
 *  arg2   - argument 2 (uid for ALLOW/DENY, buffer pointer for GET_ALLOWLIST)
 *  arg3   - argument 3 (max count for GET_ALLOWLIST / GET_INFO)
 *  arg4   - pointer in userspace to write result to (0 = no write-back)
 *  arg5   - unused
 *
 * Returns 0 or a positive value on success, negative errno on error.
 */
int yamuzisu_handle_supercall(unsigned long magic, unsigned long cmd,
                              unsigned long arg2, unsigned long arg3,
                              unsigned long arg4);

void yamuzisu_set_susfs(bool active);
bool yamuzisu_get_susfs(void);

#endif /* _YAMUZISU_CORE_HOOK_H */

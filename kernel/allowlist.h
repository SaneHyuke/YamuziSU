#ifndef _YAMUZISU_ALLOWLIST_H
#define _YAMUZISU_ALLOWLIST_H

#include <linux/types.h>
#include <linux/uidgid.h>

int yamuzisu_allowlist_init(void);
void yamuzisu_allowlist_exit(void);

bool yamuzisu_is_allowed(uid_t uid);
int yamuzisu_allow_uid(uid_t uid);
int yamuzisu_deny_uid(uid_t uid);
int yamuzisu_get_allowlist(uid_t *buf, int max);
void yamuzisu_set_manager_uid(uid_t uid);
uid_t yamuzisu_get_manager_uid(void);

#endif

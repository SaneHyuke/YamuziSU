#ifndef _YAMUZISU_ALLOWLIST_H
#define _YAMUZISU_ALLOWLIST_H

#include <linux/types.h>
#include <linux/uidgid.h>

/*
 * Allowlist of UIDs that may be granted root access via YamuziSU.
 * All functions are thread-safe (protected by a spinlock).
 *
 * yamuzisu_is_allowed() returns true for uid 0 (root) unconditionally,
 * for the configured manager UID, or for any UID in the allowlist.
 */

int yamuzisu_allowlist_init(void);
void yamuzisu_allowlist_exit(void);

bool yamuzisu_is_allowed(uid_t uid);
int  yamuzisu_allow_uid(uid_t uid);   /* 0 on success, -EEXIST/-ENOMEM on failure */
int  yamuzisu_deny_uid(uid_t uid);    /* 0 on success */
int  yamuzisu_clear_allowlist(void);  /* removes all allowed UIDs, returns count removed */
int  yamuzisu_get_allowlist(uid_t *buf, int max); /* returns number of UIDs */

void yamuzisu_set_manager_uid(uid_t uid);
uid_t yamuzisu_get_manager_uid(void);
int  yamuzisu_allowlist_count(void);   /* returns number of UIDs currently in the list */

#endif /* _YAMUZISU_ALLOWLIST_H */

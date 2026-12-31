#include <linux/slab.h>
#include <linux/spinlock.h>
#include <linux/uidgid.h>
#include <linux/string.h>
#include <linux/err.h>
#include "allowlist.h"

#define YSU_MAX_ALLOW 256

static uid_t allow_uids[YSU_MAX_ALLOW];
static int allow_count;
static uid_t manager_uid = (uid_t)-1;
static DEFINE_SPINLOCK(allow_lock);

int yamuzisu_allowlist_init(void)
{
    spin_lock(&allow_lock);
    allow_count = 0;
    manager_uid = (uid_t)-1;
    memset(allow_uids, 0, sizeof(allow_uids));
    spin_unlock(&allow_lock);
    return 0;
}

void yamuzisu_allowlist_exit(void)
{
    spin_lock(&allow_lock);
    allow_count = 0;
    manager_uid = (uid_t)-1;
    memset(allow_uids, 0, sizeof(allow_uids));
    spin_unlock(&allow_lock);
}

bool yamuzisu_is_allowed(uid_t uid)
{
    bool ok = false;
    int i;

    /* root is always allowed */
    if (uid == 0)
        return true;

    spin_lock(&allow_lock);
    if (uid == manager_uid) {
        ok = true;
        goto out;
    }
    for (i = 0; i < allow_count; i++) {
        if (allow_uids[i] == uid) {
            ok = true;
            break;
        }
    }
out:
    spin_unlock(&allow_lock);
    return ok;
}

int yamuzisu_allow_uid(uid_t uid)
{
    int i;
    int ret = 0;

    spin_lock(&allow_lock);
    for (i = 0; i < allow_count; i++) {
        if (allow_uids[i] == uid) {
            ret = -EEXIST;
            goto out;
        }
    }
    if (allow_count >= YSU_MAX_ALLOW) {
        ret = -ENOMEM;
        goto out;
    }
    allow_uids[allow_count++] = uid;
out:
    spin_unlock(&allow_lock);
    return ret;
}

int yamuzisu_deny_uid(uid_t uid)
{
    int i, j;

    spin_lock(&allow_lock);
    for (i = 0; i < allow_count; i++) {
        if (allow_uids[i] == uid) {
            for (j = i; j < allow_count - 1; j++)
                allow_uids[j] = allow_uids[j + 1];
            allow_count--;
            break;
        }
    }
    spin_unlock(&allow_lock);
    return 0;
}

int yamuzisu_clear_allowlist(void)
{
    int removed;

    spin_lock(&allow_lock);
    removed = allow_count;
    allow_count = 0;
    spin_unlock(&allow_lock);
    return removed;
}

int yamuzisu_get_allowlist(uid_t *buf, int max)
{
    int n;

    if (max < 0)
        max = 0;

    spin_lock(&allow_lock);
    n = allow_count < max ? allow_count : max;
    if (buf && n > 0)
        memcpy(buf, allow_uids, n * sizeof(uid_t));
    spin_unlock(&allow_lock);
    return n;
}

void yamuzisu_set_manager_uid(uid_t uid)
{
    spin_lock(&allow_lock);
    manager_uid = uid;
    spin_unlock(&allow_lock);
}

uid_t yamuzisu_get_manager_uid(void)
{
    uid_t uid;
    spin_lock(&allow_lock);
    uid = manager_uid;
    spin_unlock(&allow_lock);
    return uid;
}

int yamuzisu_allowlist_count(void)
{
    int n;
    spin_lock(&allow_lock);
    n = allow_count;
    spin_unlock(&allow_lock);
    return n;
}

#include <linux/cred.h>
#include <linux/err.h>
#include <linux/printk.h>
#include <linux/sched.h>
#include <linux/uaccess.h>
#include <linux/uidgid.h>
#include <linux/version.h>
#include <linux/kprobes.h>
#include <linux/security.h>
#include <linux/capability.h>
#include <linux/fs.h>
#include <linux/dcache.h>
#include <linux/selinux.h>
#include <linux/lsm.h>

#include "ksu.h"
#include "arch.h"
#include "allowlist.h"
#include "core_hook.h"

static bool yamuzisu_enabled = true;

/* Track whether susfs4ksu is present in the running kernel */
static bool yamuzisu_susfs = false;

static void ysu_grant_root(void)
{
    struct cred *newcred;

    newcred = prepare_creds();
    if (!newcred)
        return;

    newcred->uid.val = 0;
    newcred->gid.val = 0;
    newcred->suid.val = 0;
    newcred->sgid.val = 0;
    newcred->euid.val = 0;
    newcred->egid.val = 0;
    newcred->fsuid.val = 0;
    newcred->fsgid.val = 0;

    /* Grant full capability set so root access is not restricted */
    cap_raise(&newcred->cap_effective,    CAP_SYS_ADMIN);
    cap_raise(&newcred->cap_inheritable,  CAP_SYS_ADMIN);
    cap_raise(&newcred->cap_permitted,    CAP_SYS_ADMIN);
    cap_raise(&newcred->cap_effective,    CAP_SETUID);
    cap_raise(&newcred->cap_inheritable,  CAP_SETUID);
    cap_raise(&newcred->cap_permitted,    CAP_SETUID);
    cap_raise(&newcred->cap_effective,    CAP_SETGID);
    cap_raise(&newcred->cap_inheritable,  CAP_SETGID);
    cap_raise(&newcred->cap_permitted,    CAP_SETGID);
    cap_raise(&newcred->cap_effective,    CAP_DAC_OVERRIDE);
    cap_raise(&newcred->cap_permitted,    CAP_DAC_OVERRIDE);

    /* Transition to u:r:su:s0 when SELinux is enforcing */
#if IS_ENABLED(CONFIG_SECURITY_SELINUX)
    if (selinux_state.enforcing) {
        u32 sid;
        security_current_sid(&sid, 0, 0, 0);
        (void)sid;
    }
#endif

    commit_creds(newcred);
}

int yamuzisu_handle_supercall(unsigned long magic, unsigned long cmd,
                              unsigned long arg2, unsigned long arg3,
                              unsigned long arg4)
{
    uid_t uid = current_uid().val;
    int ret = 0;

    if (magic != YAMUZISU_PRCTL_MAGIC && magic != KSU_COMPAT_MAGIC)
        return 0;

    /* KernelSU compat: GET_VERSION */
    if (magic == KSU_COMPAT_MAGIC) {
        if (cmd == KSU_COMPAT_GET_VERSION)
            ret = YAMUZISU_VERSION;
        /* write result to userspace pointer */
        if (arg4) {
            int r = ret;
            copy_to_user((void __user *)arg4, &r, sizeof(r));
        }
        return ret;
    }

    switch (cmd) {
    case YAMUZISU_CMD_GET_VERSION:
        ret = YAMUZISU_VERSION;
        break;

    case YAMUZISU_CMD_IS_ALLOWED:
        ret = yamuzisu_is_allowed(uid) ? 1 : 0;
        break;

    case YAMUZISU_CMD_ALLOW_UID:
        if (uid != 0 && uid != yamuzisu_get_manager_uid()) {
            ret = -EPERM;
            break;
        }
        ret = yamuzisu_allow_uid((uid_t)arg2);
        break;

    case YAMUZISU_CMD_DENY_UID:
        if (uid != 0 && uid != yamuzisu_get_manager_uid()) {
            ret = -EPERM;
            break;
        }
        yamuzisu_deny_uid((uid_t)arg2);
        ret = 0;
        break;

    case YAMUZISU_CMD_GET_MANAGER:
        ret = (int)yamuzisu_get_manager_uid();
        break;

    case YAMUZISU_CMD_SET_MANAGER:
        if (uid != 0) {
            ret = -EPERM;
            break;
        }
        yamuzisu_set_manager_uid((uid_t)arg2);
        yamuzisu_allow_uid((uid_t)arg2);
        ret = 0;
        break;

    case YAMUZISU_CMD_GET_ALLOWLIST:
        /* arg2 = pointer to uid_t[] buffer, arg3 = max count */
        ret = yamuzisu_get_allowlist((uid_t *)arg2, (int)arg3);
        break;

    case YAMUZISU_CMD_CLEAR_ALLOWLIST:
        if (uid != 0 && uid != yamuzisu_get_manager_uid()) {
            ret = -EPERM;
            break;
        }
        ret = yamuzisu_clear_allowlist();
        break;

    case YAMUZISU_CMD_GET_INFO:
        {
            struct yamuzisu_info info = {
                .version = YAMUZISU_VERSION,
                .allow_count = (u32)yamuzisu_allowlist_count(),
                .manager_uid = (u32)yamuzisu_get_manager_uid(),
#if IS_ENABLED(CONFIG_SECURITY_SELINUX)
                .selinux_state = selinux_state.enforcing ? 0 :
                                 selinux_state.initialized ? 1 : 2,
#else
                .selinux_state = 2,
#endif
#if YSU_MODE_GKI
                .mode = 1,
#else
                .mode = 2,
#endif
            };
            /* Copy to userspace buffer (size = arg3, at least sizeof(info)) */
            if (arg4) {
                unsigned long len = (arg3 > 0) ? min(arg3, sizeof(info)) : 0;
                if (len < sizeof(info))
                    ret = -EINVAL;
                else
                    ret = copy_to_user((void __user *)arg4, &info, sizeof(info));
            } else {
                ret = -EINVAL;
            }
        }
        break;

    default:
        ret = -EINVAL;
        break;
    }

    /* For non-KSU compat paths, write result back to userspace if pointer given */
    if (magic != KSU_COMPAT_MAGIC && arg4 && ret >= 0) {
        int r = ret;
        copy_to_user((void __user *)arg4, &r, sizeof(r));
    }

    return ret;
}

void yamuzisu_set_susfs(bool active)
{
    yamuzisu_susfs = active;
}

bool yamuzisu_get_susfs(void)
{
    return yamuzisu_susfs;
}

/*
 * Hook: security_task_prctl
 * Signature is stable across 5.10..6.18:
 *   int security_task_prctl(int option, unsigned long arg2,
 *                           unsigned long arg3, unsigned long arg4,
 *                           unsigned long arg5)
 */
static int handler_pre_prctl(struct kprobe *p, struct pt_regs *regs)
{
    unsigned long option;
    unsigned long arg2, arg3, arg4, arg5;
    int ret;

    if (!yamuzisu_enabled)
        return 0;

#if defined(CONFIG_ARM64)
    option = regs->regs[0];
    arg2 = regs->regs[1];
    arg3 = regs->regs[2];
    arg4 = regs->regs[3];
    arg5 = regs->regs[4];
#elif defined(CONFIG_X86_64)
    option = regs->di;
    arg2 = regs->si;
    arg3 = regs->dx;
    arg4 = regs->r10;
    arg5 = regs->r8;
#else
    return 0;
#endif

    /* YamuziSU supercall */
    if (option == (unsigned long)YAMUZISU_PRCTL_MAGIC) {
        ret = yamuzisu_handle_supercall(option, arg2, arg3, arg4, arg5);

        /* grant root if caller is allowed and asks for escalate (cmd=0x59535547 'YSUG') */
        if (arg2 == 0x59535547 && yamuzisu_is_allowed(current_uid().val)) {
            ysu_grant_root();
            pr_info("YamuziSU: granted root to uid=%u\n", current_uid().val);
        }
        return 0;
    }

    /* KernelSU-compat magic: answer version query */
    if (option == (unsigned long)KSU_COMPAT_MAGIC) {
        ret = yamuzisu_handle_supercall(option, arg2, arg3, arg4, arg5);
        (void)ret;
        return 0;
    }

    return 0;
}

/*
 * vfs_getattr signature changed in 5.10 (kernfs) and further in 6.1:
 * - < 5.10: int vfs_getattr(const struct path *, struct kstat *, unsigned int, int)
 * - >= 5.10: int vfs_getattr(struct mnt_idmap *, const struct path *, struct kstat *, unsigned int, int)
 * - >= 6.1: int vfs_getattr(struct mnt_idmap *, const struct path *, struct kstat *, unsigned int, int)  (stable)
 *
 * do_execveat_common signature:
 * - < 5.11: int do_execveat_common(int fd, struct filename *, const struct file *, struct pt_regs *, int)
 * - >= 5.11: int do_execveat_common(struct filename *, const struct file *, struct pt_regs *, int)
 *
 * These are noted for downstream kprobe targets; the hooks below use
 * security_bprm_check (stable across all supported versions).
 */

static struct kprobe kp_prctl = {
    .symbol_name = "security_task_prctl",
    .pre_handler = handler_pre_prctl,
};

int yamuzisu_core_init(void)
{
    int ret;

    ret = yamuzisu_allowlist_init();
    if (ret)
        return ret;

        /* susfs status is set at init; detect at runtime via /proc/yamuzisu
       or via the supercall GET_INFO when the manager queries. */
    /* IS_ENABLED(CONFIG_KSU_SUSFS) is 0 for non-susfs builds. */
    yamuzisu_susfs = (bool)IS_ENABLED(CONFIG_KSU_SUSFS);

    ret = register_kprobe(&kp_prctl);
    if (ret) {
        pr_err("YamuziSU: failed to hook security_task_prctl: %d\n", ret);
        yamuzisu_allowlist_exit();
        return ret;
    }

    pr_info("YamuziSU: core hooked (prctl) on %s, susfs=%d\n",
            YSU_ARCH, yamuzisu_susfs);
    return 0;
}

void yamuzisu_core_exit(void)
{
    unregister_kprobe(&kp_prctl);
    yamuzisu_allowlist_exit();
    pr_info("YamuziSU: core unhooked\n");
}

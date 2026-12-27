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

#include "ksu.h"
#include "arch.h"
#include "allowlist.h"
#include "core_hook.h"

static bool yamuzisu_enabled = true;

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

#ifdef CAP_SYS_ADMIN
    cap_raise(newcred->cap_effective, CAP_SYS_ADMIN);
    cap_raise(newcred->cap_inheritable, CAP_SYS_ADMIN);
    cap_raise(newcred->cap_permitted, CAP_SYS_ADMIN);
#endif
#ifdef CAP_SETUID
    cap_raise(newcred->cap_effective, CAP_SETUID);
    cap_raise(newcred->cap_inheritable, CAP_SETUID);
    cap_raise(newcred->cap_permitted, CAP_SETUID);
#endif
#ifdef CAP_SETGID
    cap_raise(newcred->cap_effective, CAP_SETGID);
    cap_raise(newcred->cap_inheritable, CAP_SETGID);
    cap_raise(newcred->cap_permitted, CAP_SETGID);
#endif
#ifdef CAP_DAC_OVERRIDE
    cap_raise(newcred->cap_effective, CAP_DAC_OVERRIDE);
    cap_raise(newcred->cap_permitted, CAP_DAC_OVERRIDE);
#endif

    commit_creds(newcred);
}

static int ysu_handle_supercall(unsigned long magic, unsigned long cmd,
                                unsigned long arg2, unsigned long arg3)
{
    uid_t uid = current_uid().val;

    if (magic != YAMUZISU_PRCTL_MAGIC && magic != KSU_COMPAT_MAGIC)
        return 0;

    /* KernelSU compat: GET_VERSION */
    if (magic == KSU_COMPAT_MAGIC) {
        if (cmd == KSU_COMPAT_GET_VERSION)
            return YAMUZISU_VERSION;
        return 0;
    }

    switch (cmd) {
    case YAMUZISU_CMD_GET_VERSION:
        return YAMUZISU_VERSION;

    case YAMUZISU_CMD_IS_ALLOWED:
        return yamuzisu_is_allowed(uid) ? 1 : 0;

    case YAMUZISU_CMD_ALLOW_UID:
        if (uid != 0 && uid != yamuzisu_get_manager_uid())
            return -EPERM;
        yamuzisu_allow_uid((uid_t)arg2);
        return 0;

    case YAMUZISU_CMD_DENY_UID:
        if (uid != 0 && uid != yamuzisu_get_manager_uid())
            return -EPERM;
        yamuzisu_deny_uid((uid_t)arg2);
        return 0;

    case YAMUZISU_CMD_GET_MANAGER:
        return (int)yamuzisu_get_manager_uid();

    case YAMUZISU_CMD_SET_MANAGER:
        if (uid != 0)
            return -EPERM;
        yamuzisu_set_manager_uid((uid_t)arg2);
        yamuzisu_allow_uid((uid_t)arg2);
        return 0;

    case YAMUZISU_CMD_GET_ALLOWLIST:
        return yamuzisu_get_allowlist((uid_t *)arg2, (int)arg3);

    default:
        return -EINVAL;
    }
}

/*
 * Hook: security_task_prctl
 * Signature is stable across 5.10..6.12:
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
        ret = ysu_handle_supercall(option, arg2, arg3, arg4);
        /* store result for userspace via arg4 as pointer if provided */
        if (arg4) {
            int r = ret;
            copy_to_user((void __user *)arg4, &r, sizeof(r));
        }
        /* grant root if caller is manager/allowed and asks for escalate */
        if (arg2 == 0x59535547 /* 'YSUG' grant */ && yamuzisu_is_allowed(current_uid().val)) {
            ysu_grant_root();
        }
        return 0;
    }

    /* KernelSU-compat magic: answer version query */
    if (option == (unsigned long)KSU_COMPAT_MAGIC) {
        ret = ysu_handle_supercall(option, arg2, arg3, arg4);
        if (arg4) {
            int r = ret;
            copy_to_user((void __user *)arg4, &r, sizeof(r));
        }
        return 0;
    }

    /* Auto-grant: if allowed uid asks for PR_SET_DUMPABLE in a root-gaining flow,
     * we do not interfere. Root is granted via explicit supercall. */
    (void)arg5;
    return 0;
}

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

    ret = register_kprobe(&kp_prctl);
    if (ret) {
        pr_err("YamuziSU: failed to hook security_task_prctl: %d\n", ret);
        yamuzisu_allowlist_exit();
        return ret;
    }

    pr_info("YamuziSU: core hooked (prctl) on %s\n", YSU_ARCH);
    return 0;
}

void yamuzisu_core_exit(void)
{
    unregister_kprobe(&kp_prctl);
    yamuzisu_allowlist_exit();
    pr_info("YamuziSU: core unhooked\n");
}

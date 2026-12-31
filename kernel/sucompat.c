#include <linux/kprobes.h>
#include <linux/cred.h>
#include <linux/sched.h>
#include <linux/uidgid.h>
#include <linux/ptrace.h>
#include <linux/security.h>
#include <linux/binfmts.h>
#include <linux/string.h>
#include <linux/uaccess.h>
#include <linux/fs.h>
#include <linux/version.h>
#include <linux/capability.h>
#include <linux/printk.h>

#include "allowlist.h"
#include "sucompat.h"
#include "core_hook.h"
#include "core_hook.h"

/*
 * Minimal sucompat: when an allowed app execs a file named "su"
 * (common paths), we escalate its credentials to root.
 * This is a from-scratch implementation for compatibility.
 */

static void ysu_grant_root_cred(void)
{
    struct cred *newcred = prepare_creds();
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

    commit_creds(newcred);
}

static bool is_su_path(const char *name)
{
    if (!name)
        return false;
    return strcmp(name, "/system/bin/su") == 0 ||
           strcmp(name, "/system/xbin/su") == 0 ||
           strcmp(name, "/vendor/bin/su") == 0 ||
           strcmp(name, "/sbin/su") == 0 ||
           strcmp(name, "/apex/com.android.runtime/bin/su") == 0 ||
           strcmp(name, "su") == 0;
}

/*
 * security_bprm_check kprobe pre_handler
 *
 * The first argument of security_bprm_check is a struct linux_binprm *,
 * which is stable across 5.10–6.18.
 */
static int handler_pre_bprm(struct kprobe *p, struct pt_regs *regs)
{
    struct linux_binprm *bprm;
    const char *name;
    uid_t uid;

    uid = current_uid().val;
    if (!yamuzisu_is_allowed(uid))
        return 0;

#if defined(CONFIG_ARM64)
    bprm = (struct linux_binprm *)regs->regs[0];
#elif defined(CONFIG_X86_64)
    bprm = (struct linux_binprm *)regs->di;
#else
    return 0;
#endif

    if (!bprm || !bprm->filename)
        return 0;

    name = bprm->filename;
    if (is_su_path(name)) {
        pr_info("YamuziSU: sucompat granting root to uid=%u (%s)\n", uid, name);
        ysu_grant_root_cred();
    }

    return 0;
}

static struct kprobe kp_bprm = {
    .symbol_name = "security_bprm_check",
    .pre_handler = handler_pre_bprm,
};

int yamuzisu_sucompat_init(void)
{
    int ret = register_kprobe(&kp_bprm);
    if (ret) {
        pr_warn("YamuziSU: sucompat hook failed: %d (continuing without sucompat)\n", ret);
        return 0; /* non-fatal */
    }
    pr_info("YamuziSU: sucompat active\n");
    return 0;
}

void yamuzisu_sucompat_exit(void)
{
    unregister_kprobe(&kp_bprm);
    pr_info("YamuziSU: sucompat disabled\n");
}

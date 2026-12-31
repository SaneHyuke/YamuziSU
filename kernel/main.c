#include <linux/module.h>
#include <linux/init.h>
#include <linux/kernel.h>
#include <linux/version.h>
#include <linux/proc_fs.h>
#include <linux/seq_file.h>
#include <linux/sched.h>
#include <linux/uidgid.h>
#include <linux/selinux.h>

#include "ksu.h"
#include "arch.h"
#include "core_hook.h"
#include "allowlist.h"
#include "sucompat.h"

static struct proc_dir_entry *ysu_proc;

/* Expand /proc/yamuzisu to expose driver version, susfs status, mode, allowlist count */
static int ysu_proc_show(struct seq_file *m, void *v)
{
    uid_t mgr = yamuzisu_get_manager_uid();
    int  cnt = yamuzisu_allowlist_count();
    bool susfs = yamuzisu_get_susfs();

    seq_printf(m, "YamuziSU version=%s arch=%s kernel=%d.%d.%d\n",
               YAMUZISU_VERSION_STR, YSU_ARCH,
               (LINUX_VERSION_CODE >> 16) & 0xff,
               (LINUX_VERSION_CODE >> 8)  & 0xff,
               LINUX_VERSION_CODE & 0xff);
#if YSU_MODE_GKI
    seq_printf(m, "mode=gki\n");
#else
    seq_printf(m, "mode=nongki\n");
#endif
    seq_printf(m, "susfs=%s\n", susfs ? "active" : "inactive");
#if IS_ENABLED(CONFIG_SECURITY_SELINUX)
    seq_printf(m, "selinux=%s\n", selinux_state.enforcing ? "enforcing" :
                                                selinux_state.initialized ? "permissive" : "disabled");
#else
    seq_printf(m, "selinux=disabled\n");
#endif
    seq_printf(m, "manager_uid=%u\n", (unsigned int)mgr);
    seq_printf(m, "allowed_uids=%d\n", cnt);
    return 0;
}

static int ysu_proc_open(struct inode *inode, struct file *file)
{
    return single_open(file, ysu_proc_show, NULL);
}

/*
 * proc_ops layout changed in 5.6:
 *   < 5.6: struct file_operations { .open, .read, .llseek, .release }
 *   >=5.6: struct proc_ops       { .proc_open, .proc_read, .proc_lseek, .proc_release }
 */
#if LINUX_VERSION_CODE >= KERNEL_VERSION(5, 6, 0)
static const struct proc_ops ysu_proc_ops = {
    .proc_open    = ysu_proc_open,
    .proc_read    = seq_read,
    .proc_lseek   = seq_lseek,
    .proc_release = single_release,
};
#else
static const struct file_operations ysu_proc_ops = {
    .open    = ysu_proc_open,
    .read    = seq_read,
    .llseek  = seq_lseek,
    .release = single_release,
};
#endif

static int __init yamuzisu_init(void)
{
    int ret;

    pr_info("YamuziSU: initializing v%s (kernel %d.%d.%d, arch=%s)\n",
            YAMUZISU_VERSION_STR,
            (LINUX_VERSION_CODE >> 16) & 0xff,
            (LINUX_VERSION_CODE >> 8)  & 0xff,
            LINUX_VERSION_CODE & 0xff,
            YSU_ARCH);

    ret = yamuzisu_core_init();
    if (ret) {
        pr_err("YamuziSU: core init failed: %d\n", ret);
        return ret;
    }

    ret = yamuzisu_sucompat_init();
    if (ret) {
        yamuzisu_core_exit();
        return ret;
    }

    ysu_proc = proc_create("yamuzisu", 0444, NULL, &ysu_proc_ops);
    if (!ysu_proc)
        pr_warn("YamuziSU: failed to create /proc/yamuzisu\n");

    pr_info("YamuziSU: ready (v%s)\n", YAMUZISU_VERSION_STR);
    return 0;
}

static void __exit yamuzisu_exit(void)
{
    if (ysu_proc)
        proc_remove(ysu_proc);
    yamuzisu_sucompat_exit();
    yamuzisu_core_exit();
    pr_info("YamuziSU: unloaded\n");
}

module_init(yamuzisu_init);
module_exit(yamuzisu_exit);

MODULE_LICENSE("GPL");
MODULE_AUTHOR("SANE HYUKE");
MODULE_DESCRIPTION("YamuziSU - kernel root module (from scratch)");
MODULE_VERSION(YAMUZISU_VERSION_STR);

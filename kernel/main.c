#include <linux/module.h>
#include <linux/init.h>
#include <linux/kernel.h>
#include <linux/version.h>
#include <linux/proc_fs.h>
#include <linux/seq_file.h>

#include "ksu.h"
#include "arch.h"
#include "core_hook.h"
#include "sucompat.h"

static struct proc_dir_entry *ysu_proc;

static int ysu_proc_show(struct seq_file *m, void *v)
{
    seq_printf(m, "YamuziSU version=%s arch=%s kernel=%d.%d.%d\n",
               YAMUZISU_VERSION_STR, YSU_ARCH,
               (LINUX_VERSION_CODE >> 16) & 0xff,
               (LINUX_VERSION_CODE >> 8) & 0xff,
               LINUX_VERSION_CODE & 0xff);
    return 0;
}

static int ysu_proc_open(struct inode *inode, struct file *file)
{
    return single_open(file, ysu_proc_show, NULL);
}

#if LINUX_VERSION_CODE >= KERNEL_VERSION(5,6,0)
static const struct proc_ops ysu_proc_ops = {
    .proc_open = ysu_proc_open,
    .proc_read = seq_read,
    .proc_lseek = seq_lseek,
    .proc_release = single_release,
};
#else
static const struct file_operations ysu_proc_ops = {
    .open = ysu_proc_open,
    .read = seq_read,
    .llseek = seq_lseek,
    .release = single_release,
};
#endif

static int __init yamuzisu_init(void)
{
    int ret;

    pr_info("YamuziSU: initializing v%s (kernel %d.%d.%d, arch=%s)\n",
            YAMUZISU_VERSION_STR,
            (LINUX_VERSION_CODE >> 16) & 0xff,
            (LINUX_VERSION_CODE >> 8) & 0xff,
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

    pr_info("YamuziSU: ready\n");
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

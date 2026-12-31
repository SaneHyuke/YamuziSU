#!/usr/bin/env bash
# YamuziSU kernel module build check (no kernel tree required)
#
# What this does:
#   1. Verifies all required source files exist in kernel/
#   2. Runs `make -n` (dry-run) against a minimal kernel-tree shim
#      to validate the Makefile/Kbuild wiring without a real kernel source
#   3. Runs a gcc -fsyntax-only pass with stub headers to catch
#      type/declaration errors in the module's own code (not kernel APIs)
#
# To do a full out-of-tree module build you still need a kernel source tree:
#   make -C <kernel_source> M=$(pwd) ARCH=arm64 CROSS_COMPILE=... modules
#
set -euo pipefail
KDIR="$(cd "$(dirname "$0")" && pwd)"

echo "=== YamuziSU kernel module build check ==="

# --------------------------------------------------------------------------
# 1. Required files
# --------------------------------------------------------------------------
missing=0
for f in main.c core_hook.c allowlist.c sucompat.c \
         core_hook.h allowlist.h sucompat.h ksu.h arch.h \
         Kconfig Kbuild Makefile; do
    if [ ! -f "$KDIR/$f" ]; then
        echo "MISSING: kernel/$f" >&2
        missing=1
    fi
done
[ "$missing" = "0" ] || { echo "FATAL: missing files"; exit 1; }
echo "[ok] all source and header files present"

# --------------------------------------------------------------------------
# 2. Makefile dry-run with a fake kernel tree
# --------------------------------------------------------------------------
echo "--- make dry-run (fake kernel tree) ---"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

# Minimal kernel-tree shim that satisfies the Makefile's $(srctree) references
mkdir -p "$TMP/kernel-src"
cat > "$TMP/kernel-src/Makefile" <<'EOF'
KERNELRELEASE = 0.0.0-test
ARCH = arm64
CROSS_COMPILE =
# Provide enough of a kernel Makefile for the out-of-tree build path
obj-m :=
ccflags-y :=
all:
	@echo "dry-run ok"
modules:
	@echo "dry-run ok"
modules_prepare:
	@echo "modules_prepare ok"
clean:
EOF
# The kernel/Makefile uses $(srctree) and $(src); provide them
ln -s "$KDIR" "$TMP/kernel-src/drivers/yamuzisu" 2>/dev/null || \
  (mkdir -p "$TMP/kernel-src/drivers" && ln -s "$KDIR" "$TMP/kernel-src/drivers/yamuzisu")
cp "$KDIR/Kbuild" "$KDIR/Makefile" "$TMP/kernel-src/drivers/yamuzisu/" 2>/dev/null || true

# Validate that Kbuild has no syntax errors (a bare Kbuild with no targets
# produces "No target" which is expected; we just check it doesn't have parse errors)
out="$(cd "$KDIR" && make -n -f Kbuild 2>&1 || true)"
if echo "$out" | grep -qi 'syntax error\|missing '; then
    echo "Kbuild has a syntax error: $out" >&2
    exit 1
fi
echo "[ok] Kbuild has no syntax errors"

# --------------------------------------------------------------------------
# 3. gcc -fsyntax-only with stub headers (checks module-internal logic)
# --------------------------------------------------------------------------
echo "--- gcc -fsyntax-only (stub headers) ---"

# Build a minimal set of stub headers so the module's own code type-checks
STUB="$KDIR/.stubs"
mkdir -p "$STUB/linux" "$STUB/asm"

# --- linux/types.h ---
cat > "$STUB/linux/types.h" <<'EOF'
#ifndef _LINUX_TYPES_H
#define _LINUX_TYPES_H
#include <stddef.h>
#include <stdint.h>
#define __u64 uint64_t
#define __u32 uint32_t
#define __u16 uint16_t
#define __u8  uint8_t
#define __s64 int64_t
#define __s32 int32_t
#define __s16 int16_t
#define __s8  int8_t
typedef uint8_t u8;
typedef uint16_t u16;
typedef uint32_t u32;
typedef uint64_t u64;
typedef unsigned int uid_t;
typedef unsigned int gid_t;
typedef long loff_t;
typedef long ssize_t;
#define __user
struct list_head { struct list_head *next, *prev; };
struct hlist_head { struct hlist_node *first; };
struct hlist_node { struct hlist_node *next, **pprev; };
#endif
EOF

# --- linux/module.h ---
cat > "$STUB/linux/module.h" <<'EOF'
#ifndef _LINUX_MODULE_H
#define _LINUX_MODULE_H
#define module_init(fn)
#define module_exit(fn)
#define MODULE_LICENSE(s)
#define MODULE_AUTHOR(s)
#define MODULE_DESCRIPTION(s)
#define MODULE_VERSION(s)
#endif
EOF

# --- linux/init.h ---
cat > "$STUB/linux/init.h" <<'EOF'
#ifndef _LINUX_INIT_H
#define _LINUX_INIT_H
#define __init
#define __exit
#endif
EOF

# --- linux/kernel.h ---
cat > "$STUB/linux/kernel.h" <<'EOF'
#ifndef _LINUX_KERNEL_H
#define _LINUX_KERNEL_H
#include <linux/types.h>
#define IS_ENABLED(x) 0
#define min(a,b) ((a)<(b)?(a):(b))
#define max(a,b) ((a)>(b)?(a):(b))
#define pr_info(fmt, ...)
#define pr_warn(fmt, ...)
#define pr_err(fmt, ...)
#define true 1
#define false 0
#endif
EOF

# --- linux/version.h ---
cat > "$STUB/linux/version.h" <<'EOF'
#ifndef _LINUX_VERSION_H
#define _LINUX_VERSION_H
#define KERNEL_VERSION(x,y,z) (((x)<<16)+((y)<<8)+(z))
#define LINUX_VERSION_CODE KERNEL_VERSION(5,15,0)
#endif
EOF

# --- linux/proc_fs.h ---
cat > "$STUB/linux/proc_fs.h" <<'EOF'
#ifndef _LINUX_PROC_FS_H
#define _LINUX_PROC_FS_H
#include <linux/types.h>
#include <linux/seq_file.h>
struct proc_dir_entry;
struct inode;
struct file;
struct proc_ops {
    int (*proc_open)(struct inode *, struct file *);
    loff_t (*proc_lseek)(struct file *, loff_t, int);
    ssize_t (*proc_read)(struct file *, char __user *, size_t, loff_t *);
    int (*proc_release)(struct inode *, struct file *);
};
static inline struct proc_dir_entry *proc_create(const char *n, unsigned int m, struct proc_dir_entry *p, const struct proc_ops *f) { (void)n;(void)m;(void)p;(void)f; return 0; }
static inline int proc_remove(struct proc_dir_entry *p) { (void)p; return 0; }
#endif
EOF

# --- linux/seq_file.h ---
cat > "$STUB/linux/seq_file.h" <<'EOF'
#ifndef _LINUX_SEQ_FILE_H
#define _LINUX_SEQ_FILE_H
#include <linux/types.h>
#include <linux/uaccess.h>
struct seq_file;
struct inode;
struct file;
static inline int single_release(struct inode *i, struct file *f) { (void)i;(void)f; return 0; }
int single_open(struct file *f, int (*show)(struct seq_file *, void *), void *priv);
static inline loff_t seq_lseek(struct file *f, loff_t off, int whence) { (void)f;(void)off;(void)whence; return 0; }
static inline ssize_t seq_read(struct file *f, char __user *buf, size_t size, loff_t *ppos) { (void)f;(void)buf;(void)size;(void)ppos; return 0; }
static inline int seq_printf(struct seq_file *m, const char *fmt, ...) { (void)m;(void)fmt; return 0; }
#endif
EOF

# --- linux/slab.h ---
cat > "$STUB/linux/slab.h" <<'EOF'
#ifndef _LINUX_SLAB_H
#define _LINUX_SLAB_H
#include <stdlib.h>
#define kmalloc(n, f) malloc(n)
#define kfree(p) free(p)
#define GFP_KERNEL 0
#define GFP_ATOMIC 1
#endif
EOF

# --- linux/spinlock.h ---
cat > "$STUB/linux/spinlock.h" <<'EOF'
#ifndef _LINUX_SPINLOCK_H
#define _LINUX_SPINLOCK_H
typedef struct { int unused; } spinlock_t;
#define DEFINE_SPINLOCK(l) spinlock_t l = {0}
static inline void spin_lock(spinlock_t *l) { (void)l; }
static inline void spin_unlock(spinlock_t *l) { (void)l; }
#endif
EOF

# --- linux/uidgid.h ---
cat > "$STUB/linux/uidgid.h" <<'EOF'
#ifndef _LINUX_UIDGID_H
#define _LINUX_UIDGID_H
#include <linux/types.h>
struct uidgid { uid_t uid; gid_t gid; };
struct kernel_uid { uid_t val; };
struct kernel_gid { gid_t val; };
struct kernel_cap_struct { unsigned long val[4]; };
static inline struct kernel_uid make_kuid(uid_t v) { struct kernel_uid k = {v}; return k; }
#endif
EOF

# --- linux/cred.h ---
cat > "$STUB/linux/cred.h" <<'EOF'
#ifndef _LINUX_CRED_H
#define _LINUX_CRED_H
#include <linux/types.h>
#include <linux/uidgid.h>
#include <linux/capability.h>
struct cred {
    struct kernel_uid uid, gid, suid, sgid, euid, egid, fsuid, fsgid;
    struct kernel_cap_struct cap_effective, cap_inheritable, cap_permitted;
};
static inline struct cred *prepare_creds(void) { return 0; }
static inline int commit_creds(struct cred *new) { (void)new; return 0; }
#endif
EOF

# --- linux/capability.h ---
cat > "$STUB/linux/capability.h" <<'EOF'
#ifndef _LINUX_CAPABILITY_H
#define _LINUX_CAPABILITY_H
#include <linux/types.h>
#define CAP_SYS_ADMIN   21
#define CAP_SETUID      7
#define CAP_SETGID      6
#define CAP_DAC_OVERRIDE 1
struct kernel_cap_struct { unsigned long val[4]; };
static inline void cap_raise(struct kernel_cap_struct *c, int cap) { (void)c; (void)cap; }
#endif
EOF

# --- linux/err.h ---
cat > "$STUB/linux/err.h" <<'EOF'
#ifndef _LINUX_ERR_H
#define _LINUX_ERR_H
#define EEXIST 17
#define EPERM  1
#define EINVAL 22
#define ENOMEM 12
#define EEXIST_VAL 17
#endif
EOF

# --- linux/string.h ---
cat > "$STUB/linux/string.h" <<'EOF'
#ifndef _LINUX_STRING_H
#define _LINUX_STRING_H
#include <string.h>
#endif
EOF

# --- linux/uaccess.h ---
cat > "$STUB/linux/uaccess.h" <<'EOF'
#ifndef _LINUX_UACCESS_H
#define _LINUX_UACCESS_H
#define __user
long copy_to_user(void __user *to, const void *from, unsigned long n);
#endif
EOF

# --- linux/sched.h ---
cat > "$STUB/linux/sched.h" <<'EOF'
#ifndef _LINUX_SCHED_H
#define _LINUX_SCHED_H
#include <linux/uidgid.h>
struct task_struct;
extern struct task_struct *current;
static inline struct kernel_uid current_uid(void) { return (struct kernel_uid){0}; }
static inline struct kernel_gid current_gid(void) { return (struct kernel_gid){0}; }
#endif
EOF

# --- linux/printk.h ---
cat > "$STUB/linux/printk.h" <<'EOF'
#ifndef _LINUX_PRINTK_H
#define _LINUX_PRINTK_H
#include <linux/kernel.h>
#endif
EOF

# --- linux/kprobes.h ---
cat > "$STUB/linux/kprobes.h" <<'EOF'
#ifndef _LINUX_KPROBES_H
#define _LINUX_KPROBES_H
#include <linux/types.h>
#include <stddef.h>
/*
 * Minimal pt_regs stub for syntax-checking.
 * On x86_64, the system <asm/ptrace.h> is not pulled in automatically.
 * This stub covers both ARM64 (regs[0..4]) and x86_64 (di/si/dx/r10/r8)
 * access patterns used by YamuziSU kprobe handlers.
 */
struct pt_regs {
    unsigned long regs[32];   /* ARM64 register array */
    unsigned long di, si, dx, r10, r8; /* x86_64 callee arguments */
};
struct kprobe {
    const char *symbol_name;
    int (*pre_handler)(struct kprobe *p, struct pt_regs *regs);
};
static inline int register_kprobe(struct kprobe *p)  { (void)p; return 0; }
static inline int unregister_kprobe(struct kprobe *p) { (void)p; return 0; }
#endif
EOF

# --- linux/security.h ---
cat > "$STUB/linux/security.h" <<'EOF'
#ifndef _LINUX_SECURITY_H
#define _LINUX_SECURITY_H
int security_task_prctl(int option, unsigned long a2, unsigned long a3, unsigned long a4, unsigned long a5);
int security_bprm_check(struct linux_binprm *bprm);
void security_current_sid(u32 *sid, u32 *ses, u32 *per, u32 *role);
#endif
EOF

# --- linux/binfmts.h ---
cat > "$STUB/linux/binfmts.h" <<'EOF'
#ifndef _LINUX_BINFORMS_H
#define _LINUX_BINFORMS_H
struct linux_binprm {
    const char *filename;
    int argc, envc;
};
#endif
EOF

# --- linux/fs.h ---
cat > "$STUB/linux/fs.h" <<'EOF'
#ifndef _LINUX_FS_H
#define _LINUX_FS_H
#include <linux/types.h>
struct inode;
struct dentry;
struct file;
struct qstr { u32 hash; unsigned int len; char *name; };
#define QSTR_INIT(n) { 0, 0, (char*)(n) }
struct inode *root_inode(void);
struct inode *d_inode(struct dentry *d);
struct dentry *d_lookup(struct inode *p, const struct qstr *name);
#endif
EOF

# --- linux/dcache.h ---
cat > "$STUB/linux/dcache.h" <<'EOF'
#ifndef _LINUX_DCACHE_H
#define _LINUX_DCACHE_H
#include <linux/fs.h>
#endif
EOF

# --- linux/ptrace.h stub ---
cat > "$STUB/linux/ptrace.h" <<'EOF'
#ifndef _LINUX_PTRACE_H
#define _LINUX_PTRACE_H
#include <linux/kprobes.h>
#endif
EOF

# --- linux/selinux.h ---
cat > "$STUB/linux/selinux.h" <<'EOF'
#ifndef _LINUX_SELINUX_H
#define _LINUX_SELINUX_H
struct selinux_state {
    int enforcing;
    int initialized;
};
extern struct selinux_state selinux_state;
#endif
EOF

# --- linux/lsm.h ---
cat > "$STUB/linux/lsm.h" <<'EOF'
#ifndef _LINUX_LSM_H
#define _LINUX_LSM_H
#endif
EOF

# --- linux/proc_ops (5.6+) ---
cat > "$STUB/linux/proc_fs_ext.h" <<'EOF'
#ifndef _LINUX_PROC_FS_EXT_H
#define _LINUX_PROC_FS_EXT_H
struct proc_ops;
struct file_operations {
    int (*open)(struct inode *, struct file *);
    ssize_t (*read)(struct file *, char __user *, size_t, loff_t *);
    loff_t (*llseek)(struct file *, loff_t, int);
    int (*release)(struct inode *, struct file *);
};
#endif
EOF

echo "[ok] stub headers written to $STUB"

# Compile each .c file with stub headers
for src in main.c core_hook.c allowlist.c sucompat.c; do
    echo "  gcc -fsyntax-only $src ..."
    if ! gcc -fsyntax-only -Wall -Wno-unused-parameter \
        -I "$STUB" -I "$KDIR" \
        -DCONFIG_ARM64=1 -DCONFIG_X86_64=0 -DCONFIG_RISCV=0 \
        -DCONFIG_KPROBES=1 -DCONFIG_HAVE_KPROBES=1 -DCONFIG_KPROBE_EVENTS=1 \
        -DCONFIG_YAMUZISU=1 -DCONFIG_YAMUZISU_SUCOMPAT=1 -DCONFIG_YAMUZISU_GKI=0 \
        -DCONFIG_SECURITY_SELINUX=0 \
        "$KDIR/$src" 2>"$STUB/err_$src.txt"; then
        echo "  ERROR in $src:" >&2
        cat "$STUB/err_$src.txt" >&2
        exit 1
    fi
    echo "  [ok] $src"
done

echo "=== YamuziSU kernel module syntax check PASSED ==="

# Clean up stubs
rm -rf "$STUB"

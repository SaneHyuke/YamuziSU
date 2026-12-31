/**
 * YamuziSU Native Bridge
 *
 * Communicates directly with the YamuziSU kernel module via
 * the prctl-based supercall interface (YAMUZISU_PRCTL_MAGIC).
 *
 * Kernel-side contract (kprobe on security_task_prctl):
 *   prctl(PRCTL_MAGIC, cmd, arg2, arg3, out_ptr)
 *   → security_task_prctl(option, arg2, arg3, arg4, arg5)
 *     where option = PRCTL_MAGIC, arg2 = cmd, arg3 = arg2, arg4 = out_ptr
 *
 * This library mirrors the constants defined in kernel/ksu.h.
 * All JNI functions are safe to call from any thread.
 */

#include <jni.h>
#include <dlfcn.h>
#include <unistd.h>
#include <string.h>
#include <cerrno>
#include <climits>
#include <cstdlib>
#include <cstdint>
#include <sys/prctl.h>

#ifdef __ANDROID__
#include <android/log.h>
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,  "YamuziSU-Native", __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN,  "YamuziSU-Native", __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, "YamuziSU-Native", __VA_ARGS__)
#else
#include <cstdio>
#define LOGI(...) do { if (getenv("YAMUZISU_DEBUG")) { fprintf(stderr, __VA_ARGS__); fprintf(stderr, "\n"); } } while(0)
#define LOGW(...) do { if (getenv("YAMUZISU_DEBUG")) { fprintf(stderr, __VA_ARGS__); fprintf(stderr, "\n"); } } while(0)
#define LOGE(...) do { if (getenv("YAMUZISU_DEBUG")) { fprintf(stderr, __VA_ARGS__); fprintf(stderr, "\n"); } } while(0)
#endif

/* Mirrors kernel/ksu.h */
static constexpr int PRCTL_MAGIC = 0x59414D55;  /* 'YAMU' */

enum Cmd {
    CMD_GET_VERSION     = 1,
    CMD_IS_ALLOWED      = 2,
    CMD_ALLOW_UID       = 3,
    CMD_DENY_UID        = 4,
    CMD_GET_ALLOWLIST   = 5,
    CMD_GET_MANAGER     = 6,
    CMD_SET_MANAGER     = 7,
    CMD_CLEAR_ALLOWLIST = 8,
    CMD_GET_INFO        = 9,
};

/* Info struct — mirrors kernel/ksu.h struct yamuzisu_info */
struct YamuzisuInfo {
    uint32_t version;
    uint32_t allow_count;
    uint32_t manager_uid;
    uint32_t selinux_state;  /* 0=enforcing 1=permissive 2=disabled */
    uint32_t mode;           /* 1=gki 2=nongki */
};

/*
 * Perform a YamuziSU supercall via prctl(2).
 *
 *   prctl(PRCTL_MAGIC, cmd, arg2, out_ptr, 0)
 *
 * The kernel module's kprobe on security_task_prctl sees:
 *   option = PRCTL_MAGIC
 *   arg2   = cmd
 *   arg3   = arg2
 *   arg4   = out_ptr   (kernel writes int result here via copy_to_user)
 *
 * For CMD_GET_INFO the kernel copies the full YamuzisuInfo struct
 * to out_ptr. For CMD_GET_ALLOWLIST the kernel copies uid_t[] entries.
 *
 * Returns 0 if the module handled the call (or if the out pointer
 * was written); non-zero if prctl() failed.
 */
static int prctl_supercall(unsigned long cmd, unsigned long arg2,
                           void *out)
{
    long r = prctl(PRCTL_MAGIC,
                   cmd,
                   arg2,
                   reinterpret_cast<unsigned long>(out),
                   0UL);
    /*
     * The kernel module calls return 0 from prctl() when the handler
     * completes successfully (result written to *out).
     * -EINVAL (22) means the module is not loaded or prctl didn't match.
     */
    return static_cast<int>(r);
}

extern "C" {

/* ------------------------------------------------------------------
 * superCallInt(cmd, arg2, arg3) — raw command
 * ---------------------------------------------------------------- */
JNIEXPORT jint JNICALL
Java_io_github_sanehyuke_yamuzisu_ui_NativeBridge_superCallInt(
    JNIEnv *env, jobject obj, jint cmd, jint arg2, jint arg3)
{
    (void)obj;
    int result = 0;
    int rc = prctl_supercall(static_cast<unsigned long>(cmd),
                             static_cast<unsigned long>(arg2),
                             &result);
    return rc == 0 ? static_cast<jint>(result) : static_cast<jint>(rc);
}

/* ------------------------------------------------------------------
 * getVersion() — CMD_GET_VERSION
 * ---------------------------------------------------------------- */
JNIEXPORT jint JNICALL
Java_io_github_sanehyuke_yamuzisu_ui_NativeBridge_getVersionNative(
    JNIEnv *env, jobject obj)
{
    (void)obj;
    int version = 0;
    int rc = prctl_supercall(CMD_GET_VERSION, 0, &version);
    return rc == 0 ? static_cast<jint>(version) : static_cast<jint>(rc);
}

/* ------------------------------------------------------------------
 * isAllowedUid(uid) — CMD_IS_ALLOWED
 * ---------------------------------------------------------------- */
JNIEXPORT jboolean JNICALL
Java_io_github_sanehyuke_yamuzisu_ui_NativeBridge_isAllowedUidNative(
    JNIEnv *env, jobject obj, jint uid)
{
    (void)obj;
    int r = 0;
    int rc = prctl_supercall(CMD_IS_ALLOWED,
                              static_cast<unsigned long>(uid), &r);
    return (rc == 0 && r != 0);
}

/* ------------------------------------------------------------------
 * allowUid(uid) — CMD_ALLOW_UID
 *   0 on success, -EEXIST/-ENOMEM on failure
 * ---------------------------------------------------------------- */
JNIEXPORT jint JNICALL
Java_io_github_sanehyuke_yamuzisu_ui_NativeBridge_allowUid(
    JNIEnv *env, jobject obj, jint uid)
{
    (void)obj;
    int r = 0;
    int rc = prctl_supercall(CMD_ALLOW_UID,
                              static_cast<unsigned long>(uid), &r);
    return rc == 0 ? static_cast<jint>(r) : static_cast<jint>(rc);
}

/* ------------------------------------------------------------------
 * denyUid(uid) — CMD_DENY_UID
 * ---------------------------------------------------------------- */
JNIEXPORT jint JNICALL
Java_io_github_sanehyuke_yamuzisu_ui_NativeBridge_denyUid(
    JNIEnv *env, jobject obj, jint uid)
{
    (void)obj;
    int r = 0;
    int rc = prctl_supercall(CMD_DENY_UID,
                              static_cast<unsigned long>(uid), &r);
    return rc == 0 ? static_cast<jint>(r) : static_cast<jint>(rc);
}

/* ------------------------------------------------------------------
 * clearAllowlist() — CMD_CLEAR_ALLOWLIST
 *   Returns number of UIDs removed (0 if module absent)
 * ---------------------------------------------------------------- */
JNIEXPORT jint JNICALL
Java_io_github_sanehyuke_yamuzisu_ui_NativeBridge_clearAllowlist(
    JNIEnv *env, jobject obj)
{
    (void)obj;
    int removed = 0;
    int rc = prctl_supercall(CMD_CLEAR_ALLOWLIST, 0, &removed);
    return rc == 0 ? static_cast<jint>(removed) : static_cast<jint>(rc);
}

/* ------------------------------------------------------------------
 * getManagerUid() — CMD_GET_MANAGER
 * ---------------------------------------------------------------- */
JNIEXPORT jint JNICALL
Java_io_github_sanehyuke_yamuzisu_ui_NativeBridge_getManagerUid(
    JNIEnv *env, jobject obj)
{
    (void)obj;
    int mgr = 0;
    int rc = prctl_supercall(CMD_GET_MANAGER, 0, &mgr);
    return rc == 0 ? static_cast<jint>(mgr) : static_cast<jint>(rc);
}

/* ------------------------------------------------------------------
 * setManagerUid(uid) — CMD_SET_MANAGER
 * ---------------------------------------------------------------- */
JNIEXPORT jint JNICALL
Java_io_github_sanehyuke_yamuzisu_ui_NativeBridge_setManagerUid(
    JNIEnv *env, jobject obj, jint uid)
{
    (void)obj;
    int r = 0;
    int rc = prctl_supercall(CMD_SET_MANAGER,
                              static_cast<unsigned long>(uid), &r);
    return rc == 0 ? static_cast<jint>(r) : static_cast<jint>(rc);
}

/* ------------------------------------------------------------------
 * getAllowlist(out, maxCount) — CMD_GET_ALLOWLIST
 *
 * out: pre-allocated int[] of at least maxCount elements.
 * Returns the number of UIDs actually written (0 = module absent).
 *
 * The kernel copies uid_t[] entries into the userspace buffer;
 * the count is returned in the result int (first element of out
 * is written by the kernel as the count, entries follow).
 * ---------------------------------------------------------------- */
JNIEXPORT jint JNICALL
Java_io_github_sanehyuke_yamuzisu_ui_NativeBridge_getAllowlist(
    JNIEnv *env, jobject obj, jintArray out, jint maxCount)
{
    (void)obj;
    if (out == nullptr || maxCount <= 0) return 0;

    jsize cap = env->GetArrayLength(out);
    if (maxCount > cap) maxCount = cap;

    jint *buf = env->GetIntArrayElements(out, nullptr);
    if (buf == nullptr) return 0;

    /*
     * For CMD_GET_ALLOWLIST the kernel uses:
     *   arg2 = buffer pointer (userspace uid_t[])
     *   arg3 = max count
     *
     * But our prctl_supercall signature passes (cmd, arg2, out) where
     * out becomes prctl's 4th arg. We need to pass the buffer pointer
     * as the 3rd prctl arg (arg3 in kernel terms).
     *
     * We call prctl directly here to pass the buffer pointer correctly:
     *   prctl(MAGIC, CMD_GET_ALLOWLIST, buf_ptr, 0, 0)
     *   → kernel: option=MAGIC, arg2=cmd, arg3=buf_ptr, arg4=0
     *
     * But the kernel's handler reads arg2 as the buffer and arg3 as max.
     * So:  prctl(MAGIC, cmd, max_count, buf_ptr, 0)
     *   → kernel: option=MAGIC, arg2=cmd, arg3=max_count, arg4=buf_ptr
     * The kernel writes the result int to *buf_ptr (same as arg4).
     */
    long r = prctl(PRCTL_MAGIC,
                   CMD_GET_ALLOWLIST,
                   static_cast<unsigned long>(maxCount),
                   reinterpret_cast<unsigned long>(buf),
                   0UL);

    /* r = 0 on success; *buf contains the count in buf[0] */
    int n = 0;
    if (r == 0 && buf[0] > 0 && buf[0] < maxCount) {
        n = buf[0];
    } else if (r == 0) {
        /* kernel didn't set a count sentinel; count non-zero entries */
        for (int i = 0; i < maxCount; i++) {
            if (buf[i] == 0) break;
            n++;
        }
    }

    env->ReleaseIntArrayElements(out, buf, 0);
    return n;
}

/* ------------------------------------------------------------------
 * getInfo(outInfo) — CMD_GET_INFO
 *
 * outInfo: long[5]
 *   [0] version
 *   [1] allow_count
 *   [2] manager_uid
 *   [3] selinux_state  (0=enforcing, 1=permissive, 2=disabled)
 *   [4] mode           (1=GKI, 2=non-GKI)
 *
 * Returns 0 on success, -EINVAL (-22) if module absent.
 * ---------------------------------------------------------------- */
JNIEXPORT jint JNICALL
Java_io_github_sanehyuke_yamuzisu_ui_NativeBridge_getInfo(
    JNIEnv *env, jobject obj, jlongArray outInfo)
{
    (void)obj;
    if (outInfo == nullptr) return -22;

    jlong *fields = env->GetLongArrayElements(outInfo, nullptr);
    if (fields == nullptr) return -22;

    YamuzisuInfo info{};
    int rc = prctl_supercall(CMD_GET_INFO, sizeof(info), &info);

    if (rc == 0) {
        fields[0] = static_cast<jlong>(info.version);
        fields[1] = static_cast<jlong>(info.allow_count);
        fields[2] = static_cast<jlong>(info.manager_uid);
        fields[3] = static_cast<jlong>(info.selinux_state);
        fields[4] = static_cast<jlong>(info.mode);
    }

    env->ReleaseLongArrayElements(outInfo, fields, 0);
    return rc;
}

}  /* extern "C" */

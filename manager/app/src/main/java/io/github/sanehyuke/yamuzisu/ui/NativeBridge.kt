package io.github.sanehyuke.yamuzisu.ui

/**
 * JNI bridge to the YamuziSU kernel module.
 *
 * Loads the native library that implements prctl-based supercall
 * (YAMUZISU_PRCTL_MAGIC). Falls back to shell commands when the
 * kernel module is not loaded.
 *
 * All functions are safe to call from any thread — prctl() is
 * a lightweight syscall with no allocation.
 */
object NativeBridge {

    private const val LIB_NAME = "yamuzi_bridge"
    private var nativeLoaded = false
    private var loadError: String? = null

    init {
        try {
            System.loadLibrary(LIB_NAME)
            nativeLoaded = true
        } catch (t: Throwable) {
            loadError = t.message
        }
    }

    /** True when the native library loaded successfully. */
    val isNative: Boolean get() = nativeLoaded

    /** The reason the native library failed to load (null on success). */
    val loadErrorMsg: String? get() = loadError

    /**
     * Returns true when the YamuziSU kernel module is detected active.
     * Detection: getVersion() returns a value >= 1 (the module's version code).
     */
    fun isModuleActive(): Boolean {
        if (!nativeLoaded) return false
        return try { getVersion() >= 1 } catch (_: Throwable) { false }
    }

    /* ------------------------------------------------------------------
     * Super-call commands (mirror kernel/ksu.h)
     * ---------------------------------------------------------------- */

    /**
     * Returns the YamuziSU kernel module version, or -1 if absent.
     */
    fun getVersion(): Int =
        if (nativeLoaded) safeCallInt { getVersionNative() } else -1

    /** True when [uid] is in the kernel allowlist (uid 0 is always true). */
    fun isAllowedUid(uid: Int): Boolean =
        if (nativeLoaded) isAllowedUidNative(uid) else false

    /**
     * Add [uid] to the kernel allowlist.
     * @return 0 on success, -17 (EEXIST), -12 (ENOMEM), or prctl error
     */
    fun allowUid(uid: Int): Int =
        if (nativeLoaded) allowUidNative(uid) else -12

    /**
     * Remove [uid] from the kernel allowlist.
     * @return 0 on success, or prctl error
     */
    fun denyUid(uid: Int): Int =
        if (nativeLoaded) denyUidNative(uid) else -1

    /**
     * Remove all UIDs from the allowlist.
     * @return number of UIDs removed (0 if module absent)
     */
    fun clearAllowlist(): Int =
        if (nativeLoaded) clearAllowlistNative() else 0

    /**
     * @return the configured manager UID, -1 if unset
     */
    fun getManagerUid(): Int =
        if (nativeLoaded) getManagerUidNative() else -1

    /**
     * Set the manager UID (requires caller to be root/manager).
     * @return 0 on success, -1 (EPERM) if caller is not permitted
     */
    fun setManagerUid(uid: Int): Int =
        if (nativeLoaded) setManagerUidNative(uid) else -1

    /**
     * Fill [out] with UIDs from the kernel allowlist.
     * @return number of UIDs actually written to [out]
     */
    fun getAllowlist(out: IntArray, maxCount: Int = out.size): Int =
        if (nativeLoaded) getAllowlistNative(out, maxCount) else 0

    /**
     * Read the kernel module info block.
     *
     * [out] must be a [LongArray] of at least 5 elements:
     *   [0] version
     *   [1] allowCount
     *   [2] managerUid
     *   [3] selinuxState  (0=enforcing, 1=permissive, 2=disabled)
     *   [4] mode          (1=GKI, 2=non-GKI)
     *
     * @return 0 on success, -22 (EINVAL) if module absent
     */
    fun getInfo(out: LongArray): Int {
        if (!nativeLoaded || out.size < 5) return -22
        return getInfoNative(out)
    }

    private fun safeCallInt(block: () -> Int): Int {
        return try {
            block()
        } catch (_: Throwable) {
            -1
        }
    }

    /* ------------------------------------------------------------------
     * JNI native methods (implemented in cpp/yamuzi_bridge.cpp)
     * ---------------------------------------------------------------- */

    private external fun superCallInt(cmd: Int, arg2: Int, arg3: Int): Int
    private external fun getVersionNative(): Int
    private external fun isAllowedUidNative(uid: Int): Boolean
    private external fun allowUidNative(uid: Int): Int
    private external fun denyUidNative(uid: Int): Int
    private external fun clearAllowlistNative(): Int
    private external fun getManagerUidNative(): Int
    private external fun setManagerUidNative(uid: Int): Int
    private external fun getAllowlistNative(out: IntArray, maxCount: Int): Int
    private external fun getInfoNative(out: LongArray): Int

}

package io.github.sanehyuke.yamuzisu.ui

import java.io.BufferedReader
import java.io.File

data class SystemStatus(
    val kernelSupported: Boolean = false,
    val kernelVersion: String = "—",
    val driverVersion: Int = -1,
    val mode: String = "unknown",   // "gki" / "nongki" / "unknown"
    val susfs: Boolean = false,
    val allowedUids: Int = 0,
    val managerVersion: String = "—",
    val selinux: String = "—",
    val selinuxState: Int = 2,     // 0=enforcing 1=permissive 2=disabled
    val androidVersion: String = android.os.Build.VERSION.RELEASE ?: "—",
    val device: String = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim(),
    val safeMode: Boolean = false,
    val nativeBridge: Boolean = false
)

data class ModuleInfo(
    val id: String,
    val name: String,
    val version: String,
    val enabled: Boolean,
    val description: String
)

object Backend {

    private const val MODULES_DIR = "/data/adb/yamuzisu/modules"

    /* ------------------------------------------------------------------
     * Shell helpers (fallback path when native bridge unavailable)
     * ---------------------------------------------------------------- */

    private fun run(cmd: List<String>): String {
        return try {
            val proc = ProcessBuilder(cmd)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().use(BufferedReader::readText).trim()
            proc.waitFor()
            out
        } catch (_: Throwable) {
            ""
        }
    }

    private fun su(vararg args: String): String {
        val cmd = mutableListOf("su", "-c")
        cmd.add(args.joinToString(" "))
        return run(cmd)
    }

    /* ------------------------------------------------------------------
     * SELinux status
     * ---------------------------------------------------------------- */

    private fun selinuxStatus(): Pair<String, Int> {
        try {
            val enforceFile = File("/sys/fs/selinux/enforce")
            if (enforceFile.canRead()) {
                val v = enforceFile.readText().trim()
                return when (v) {
                    "1" -> "Enforcing" to 0
                    "0" -> "Permissive" to 1
                    else -> "Unknown" to 2
                }
            }
        } catch (_: Throwable) {
        }
        val out = run(listOf("getenforce")).trim()
        val first = out.lineSequence().firstOrNull()?.trim() ?: ""
        return when (first.uppercase()) {
            "ENFORCING"  -> "Enforcing" to 0
            "PERMISSIVE" -> "Permissive" to 1
            else         -> "N/A" to 2
        }
    }

    /* ------------------------------------------------------------------
     * getStatus — combines NativeBridge + shell fallback
     * ---------------------------------------------------------------- */

    fun getStatus(managerVersion: String): SystemStatus {
        val selinuxPair = selinuxStatus()

        // Try the native bridge first
        val native = NativeBridge.isModuleActive()
        var driverVersion = -1
        var mode = "unknown"
        var susfs = false
        var allowedUids = 0
        var selinuxState = selinuxPair.second

        if (native) {
            driverVersion = NativeBridge.getVersion()
            val info = LongArray(5)
            if (NativeBridge.getInfo(info) == 0) {
                driverVersion = info[0].toInt()
                allowedUids = info[1].toInt()
                selinuxState = info[3].toInt()
                mode = when (info[4].toInt()) {
                    1 -> "gki"
                    2 -> "nongki"
                    else -> "unknown"
                }
                susfs = false // susfs status requires additional probing
            }
        }

        // Kernel version string from /proc/yamuzisu (works without root for
        // the first line, requires root for the full block)
        val ysuProc = run(listOf("sh", "-c", "cat /proc/yamuzisu 2>/dev/null || true"))
        val kernelLine = ysuProc.lineSequence().firstOrNull()?.trim() ?: ""
        val kernelVersion = when {
            kernelLine.isNotBlank() -> kernelLine
            driverVersion >= 1 -> "YamuziSU v$driverVersion"
            else -> "—"
        }

        val safeModeProp = run(listOf("getprop", "persist.sys.safemode")).trim()
        val modulesDisabled = File("$MODULES_DIR/.disable_all_modules").exists()
        val safeMode = safeModeProp == "1" || modulesDisabled

        return SystemStatus(
            kernelSupported = driverVersion >= 1 || kernelLine.contains("YamuziSU"),
            kernelVersion = kernelVersion,
            driverVersion = driverVersion,
            mode = mode,
            susfs = susfs,
            allowedUids = allowedUids,
            managerVersion = managerVersion,
            selinux = selinuxPair.first,
            selinuxState = selinuxState,
            safeMode = safeMode,
            nativeBridge = native
        )
    }

    /* ------------------------------------------------------------------
     * Superuser allowlist — syncs UIDs directly with the kernel
     * ---------------------------------------------------------------- */

    /**
     * Grant root access to [uid] via the kernel allowlist.
     * @return 0 on success, negative errno on failure
     */
    fun allowUid(uid: Int): Int {
        val rc = NativeBridge.allowUid(uid)
        if (rc == 0 || rc == -17) return rc  // -17 EEXIST = already allowed
        // Fallback: write to shell-based allowlist file
        val out = su("sh", "-c", "mkdir -p /data/adb/yamuzisu && echo $uid >> /data/adb/yamuzisu/allowlist")
        return if (out.isBlank() && !out.contains("not found", true)) 0 else -1
    }

    /**
     * Revoke root access from [uid] via the kernel allowlist.
     * @return 0 on success, negative errno on failure
     */
    fun denyUid(uid: Int): Int {
        val rc = NativeBridge.denyUid(uid)
        if (rc == 0) return 0
        // Fallback
        val out = su("sh", "-c", "sed -i '/^$uid$/d' /data/adb/yamuzisu/allowlist 2>/dev/null || true")
        return if (out.isBlank()) 0 else -1
    }

    /**
     * Remove all UIDs from the kernel allowlist.
     * @return number of UIDs removed
     */
    fun clearAllowlist(): Int = NativeBridge.clearAllowlist()

    /**
     * Set the manager UID in the kernel (requires root).
     * @return 0 on success, -1 (EPERM) on failure
     */
    fun setManagerUid(uid: Int): Int = NativeBridge.setManagerUid(uid)

    /**
     * @return the manager UID configured in the kernel, -1 if unset
     */
    fun getManagerUid(): Int = NativeBridge.getManagerUid()

    /* ------------------------------------------------------------------
     * Module management — /data/adb/yamuzisu/modules
     * ---------------------------------------------------------------- */

    fun listModules(): List<ModuleInfo> {
        val modules = mutableListOf<ModuleInfo>()
        val dir = File(MODULES_DIR)

        // Try native path first (works without shell su when mounted)
        if (dir.exists() && dir.isDirectory) {
            dir.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
                val prop = File(dir, "module.prop")
                val id = dir.name
                val name = prop.readLinesOrNull()?.firstOrNull { it.startsWith("name=") }
                    ?.substringAfter("=") ?: id
                val version = prop.readLinesOrNull()?.firstOrNull { it.startsWith("version=") }
                    ?.substringAfter("=") ?: ""
                val desc = prop.readLinesOrNull()?.firstOrNull { it.startsWith("description=") }
                    ?.substringAfter("=") ?: ""
                val enabled = !File(dir, "disable").exists()
                modules.add(ModuleInfo(id = id, name = name, version = version, enabled = enabled, description = desc))
            }
            if (modules.isNotEmpty()) return modules
        }

        // Fallback: shell-based listing
        val out = su("ls $MODULES_DIR 2>/dev/null")
        out.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { id ->
            val prop = su("cat $MODULES_DIR/$id/module.prop 2>/dev/null")
            val lines = prop.lines()
            val name = lines.firstOrNull { it.startsWith("name=") }?.substringAfter("=") ?: id
            val version = lines.firstOrNull { it.startsWith("version=") }?.substringAfter("=") ?: ""
            val desc = lines.firstOrNull { it.startsWith("description=") }?.substringAfter("=") ?: ""
            val enabled = su("test -f $MODULES_DIR/$id/disable && echo no || echo yes").trim() != "no"
            modules.add(ModuleInfo(id, name, version, enabled, desc))
        }
        return modules
    }

    /**
     * Toggle a module's enabled/disabled state.
     * @return true on success
     */
    fun toggleModule(moduleId: String, enable: Boolean): Boolean {
        val disableFile = File("$MODULES_DIR/$moduleId/disable")
        return try {
            if (enable) {
                if (disableFile.exists()) disableFile.delete()
            } else {
                disableFile.writeText("disabled")
            }
            // Also sync via kernel if possible
            su("sh", "-c",
                if (enable) "rm -f $MODULES_DIR/$moduleId/disable"
                else "mkdir -p $MODULES_DIR/$moduleId && echo disabled > $MODULES_DIR/$moduleId/disable")
            true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Remove a module from the filesystem.
     * @return true on success
     */
    fun removeModule(moduleId: String): Boolean {
        val out = su("sh", "-c", "rm -rf $MODULES_DIR/$moduleId 2>/dev/null && echo ok")
        return out.trim() == "ok"
    }

    /**
     * Install a module ZIP into /data/adb/yamuzisu/modules.
     * @return log output (empty on success)
     */
    fun installModule(zipPath: String): String {
        val out = su("sh", "-c",
            "mkdir -p $MODULES_DIR && " +
            "unzip -oq \"$zipPath\" -d \"$MODULES_DIR/\" 2>&1 || " +
            "magisk --install-module \"$zipPath\" 2>&1 || " +
            "echo 'Install failed: no module installer found.'")
        return out
    }

    /**
     * Unmount all YamuziSU modules (create .disable_all_modules marker).
     * @return true on success
     */
    fun umountModules(): Boolean {
        val out = su("sh", "-c", "touch $MODULES_DIR/.disable_all_modules 2>/dev/null && echo ok")
        return out.trim() == "ok"
    }

    /**
     * Remount all YamuziSU modules (remove .disable_all_modules marker).
     * @return true on success
     */
    fun remountModules(): Boolean {
        val out = su("sh", "-c", "rm -f $MODULES_DIR/.disable_all_modules 2>/dev/null && echo ok")
        return out.trim() == "ok"
    }

    /* ------------------------------------------------------------------
     * Reboot / shell
     * ---------------------------------------------------------------- */

    fun reboot(reason: String = "") {
        if (reason.isBlank()) su("reboot") else su("reboot $reason")
    }

    fun runShell(cmd: String): String = su(cmd)

    /* ------------------------------------------------------------------
     * Diagnostics
     * ---------------------------------------------------------------- */

    /**
     * Collect diagnostic information for export.
     * @return multi-line diagnostic report
     */
    fun collectDiagnostics(): String {
        val sb = StringBuilder()
        sb.appendLine("=== YamuziSU Diagnostics ===")
        sb.appendLine("Generated: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date())}")
        sb.appendLine()

        // Kernel
        val proc = File("/proc/yamuzisu")
        sb.appendLine("Kernel module:")
        if (proc.canRead()) {
            sb.appendLine("  ${proc.readText().trim()}")
        } else {
            sb.appendLine("  /proc/yamuzisu not readable (module may not be loaded)")
        }

        // Native bridge
        sb.appendLine()
        sb.appendLine("Native bridge: ${if (NativeBridge.isNative) "loaded" else "not loaded (${NativeBridge.loadErrorMsg})"}")
        sb.appendLine("Module active: ${NativeBridge.isModuleActive()}")

        // Allowlist
        val mgr = NativeBridge.getManagerUid()
        val allowList = IntArray(128)
        val count = NativeBridge.getAllowlist(allowList)
        sb.appendLine("Manager UID: $mgr")
        sb.appendLine("Allowed UIDs ($count): ${allowList.copyOf(count).joinToString(", ")}")

        // Modules
        sb.appendLine()
        sb.appendLine("Modules:")
        listModules().forEach { m ->
            sb.appendLine("  ${m.id} (${m.name}) v${m.version} ${if (m.enabled) "[enabled]" else "[disabled]"}")
        }

        // System
        sb.appendLine()
        sb.appendLine("System:")
        sb.appendLine("  Android: ${android.os.Build.VERSION.RELEASE}")
        sb.appendLine("  Model: ${android.os.Build.MODEL}")
        sb.appendLine("  SELinux: ${selinuxStatus().first}")
        sb.appendLine("  Kernel: ${run(listOf("getprop", "ro.kernel.version"))}")
        sb.appendLine("  ABI: ${android.os.Build.SUPPORTED_ABIS.joinToString(", ")}")

        return sb.toString()
    }

    /* ------------------------------------------------------------------
     * Helpers
     * ---------------------------------------------------------------- */

    private fun File.readLinesOrNull(): List<String>? =
        try { if (exists()) readLines() else null } catch (_: Throwable) { null }
}

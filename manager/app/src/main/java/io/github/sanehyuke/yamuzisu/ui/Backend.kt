package io.github.sanehyuke.yamuzisu.ui

import java.io.BufferedReader
import java.io.File

data class SystemStatus(
    val kernelSupported: Boolean = false,
    val kernelVersion: String = "—",
    val managerVersion: String = "—",
    val selinux: String = "—",
    val androidVersion: String = android.os.Build.VERSION.RELEASE ?: "—",
    val device: String = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim(),
    val safeMode: Boolean = false
)

data class ModuleInfo(
    val id: String,
    val name: String,
    val version: String,
    val enabled: Boolean,
    val description: String
)

object Backend {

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

    /**
     * SELinux mode without requiring root.
     * - Reads /sys/fs/selinux/enforce (world-readable): "1" => Enforcing, "0" => Permissive.
     * - Falls back to getenforce ONLY if its output is a clean state word (not an error).
     * - Otherwise "N/A".
     */
    private fun selinuxStatus(): String {
        try {
            val enforceFile = File("/sys/fs/selinux/enforce")
            if (enforceFile.canRead()) {
                val v = enforceFile.readText().trim()
                when (v) {
                    "1" -> return "Enforcing"
                    "0" -> return "Permissive"
                }
            }
        } catch (_: Throwable) {
        }
        val out = run(listOf("getenforce")).trim()
        val first = out.lineSequence().firstOrNull()?.trim() ?: ""
        return when (first.uppercase()) {
            "ENFORCING" -> "Enforcing"
            "PERMISSIVE" -> "Permissive"
            else -> "N/A"
        }
    }

    fun getStatus(managerVersion: String): SystemStatus {
        val ksuVersion = su("ksud version").ifBlank { su("ksud -V") }
        val hasKsu = ksuVersion.isNotBlank() && !ksuVersion.contains("not found", true)

        // YamuziSU kernel detection (from-scratch module)
        val ysuProp = run(listOf("getprop", "yamuzisu.version")).ifBlank { "" }
        val ysuProc = run(listOf("sh", "-c", "cat /proc/yamuzisu 2>/dev/null || true"))
        val suCheck = su("id").trim()
        val suWorks = suCheck.contains("uid=0")

        val kernelSupported = hasKsu || ysuProp.isNotBlank() || ysuProc.contains("YamuziSU") || suWorks
        val kernelVersion = when {
            hasKsu -> ksuVersion.lineSequence().firstOrNull()?.trim() ?: "KernelSU (active)"
            ysuProc.isNotBlank() -> ysuProc.lineSequence().firstOrNull()?.trim() ?: "YamuziSU"
            suWorks -> "Root active (su)"
            else -> "—"
        }

        val selinux = selinuxStatus()
        val safeModeProp = run(listOf("getprop", "persist.sys.safemode")).trim()
        val modulesDisabled = File("/data/adb/modules/.disable_all_modules").exists()
        val safeMode = safeModeProp == "1" || modulesDisabled

        return SystemStatus(
            kernelSupported = kernelSupported,
            kernelVersion = kernelVersion,
            managerVersion = managerVersion,
            selinux = selinux,
            safeMode = safeMode
        )
    }

    fun listModules(): List<ModuleInfo> {
        val out = su("ksud module list")
        if (out.isBlank() || out.contains("not found", true)) return emptyList()
        // Try to parse simple lines; fallback to directory scan via su
        val modules = mutableListOf<ModuleInfo>()
        val lines = out.lines().filter { it.isNotBlank() }
        for (line in lines) {
            // expected formats vary; handle "id name version" or plain id
            val parts = line.trim().split(Regex("\\s+"), limit = 4)
            if (parts.isNotEmpty()) {
                val id = parts[0]
                val enabled = !File("/data/adb/modules/$id/disable").exists()
                val name = parts.getOrNull(1) ?: id
                val version = parts.getOrNull(2) ?: ""
                modules.add(ModuleInfo(id = id, name = name, version = version, enabled = enabled, description = ""))
            }
        }
        if (modules.isEmpty()) {
            // Fallback: list directories
            val dirs = su("ls /data/adb/modules 2>/dev/null")
            dirs.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { id ->
                val prop = su("cat /data/adb/modules/$id/module.prop 2>/dev/null")
                val name = prop.lineSequence().firstOrNull { it.startsWith("name=") }?.substringAfter("=") ?: id
                val version = prop.lineSequence().firstOrNull { it.startsWith("version=") }?.substringAfter("=") ?: ""
                val desc = prop.lineSequence().firstOrNull { it.startsWith("description=") }?.substringAfter("=") ?: ""
                val enabled = su("test -f /data/adb/modules/$id/disable && echo no || echo yes").trim() != "no"
                modules.add(ModuleInfo(id, name, version, enabled, desc))
            }
        }
        return modules
    }

    fun reboot(reason: String = "") {
        if (reason.isBlank()) su("reboot") else su("reboot $reason")
    }

    fun installModule(zipPath: String): String {
        // Prefer ksud (KernelSU family). Fallback to magisk if present.
        val out = su("ksud module install \"$zipPath\" 2>&1")
        if (out.isNotBlank() && !out.contains("not found", true) && !out.contains("No such file", true)) {
            return out
        }
        val magisk = su("magisk --install-module \"$zipPath\" 2>&1")
        if (magisk.isNotBlank() && !magisk.contains("not found", true)) return magisk
        return out.ifBlank { magisk.ifBlank { "Install failed: no supported module installer (ksud/magisk) found." } }
    }

    fun runShell(cmd: String): String = su(cmd)
}

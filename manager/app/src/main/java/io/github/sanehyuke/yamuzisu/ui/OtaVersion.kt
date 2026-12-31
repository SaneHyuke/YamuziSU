package io.github.sanehyuke.yamuzisu.ui

private fun parseOtaVersion(value: String): List<Int>? {
    val clean = value.trim().removePrefix("v")
    if (!clean.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+"))) return null
    return clean.split('.').map { it.toIntOrNull() ?: return null }
}

fun isNewerVersion(current: String, latest: String): Boolean {
    val installed = parseOtaVersion(current) ?: return false
    val candidate = parseOtaVersion(latest) ?: return false
    for (i in installed.indices) {
        if (candidate[i] != installed[i]) return candidate[i] > installed[i]
    }
    return false
}

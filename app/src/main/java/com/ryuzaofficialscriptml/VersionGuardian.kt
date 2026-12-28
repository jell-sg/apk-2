package com.ryuzaofficialscriptml

/** Pure policy decision; UI and transport are deliberately separate. */
internal data class VersionGuardian(
    val latest: Long, val minimum: Long, val latestName: String,
    val message: String, val maintenance: Boolean, val maintenanceMessage: String,
    val autoExit: Boolean, val blacklist: Set<Long>
) {
    fun restriction(installed: Long): String? = when {
        maintenance -> "maintenance"
        installed in blacklist || installed < minimum -> "update"
        else -> null
    }
    companion object {
        fun parseBlacklist(raw: String): Set<Long> {
            if (raw.isBlank()) return emptySet()
            require(raw.length <= 300) { "Invalid version blacklist" }
            return raw.split(',').map { it.trim().toLong().also { n -> require(n in 1L..1000000L) } }.toSet()
        }
    }
}

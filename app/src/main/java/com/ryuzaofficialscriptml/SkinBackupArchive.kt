package com.ryuzaofficialscriptml

import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Backup ZIP paths are exact asset-relative paths; PACK is a virtual root for flat packs. */
internal object SkinBackupArchive {
    private const val MAX_BYTES = 2L * 1024L * 1024L * 1024L
    private const val MAX_ENTRIES = 100_000

    fun livePath(path: String): String? {
        if (path.startsWith('/') || path.contains('\\') || path.contains('\u0000')) return null
        val parts = path.split('/')
        if (parts.size < 2 || parts.any { it.isBlank() || it == "." || it == ".." }) return null
        val live = when (parts.first().lowercase(Locale.ROOT)) {
            "art", "audio", "ui" -> parts
            "pack" -> parts.drop(1)
            else -> return null
        }
        if (live.any { it.startsWith(".ryuza-", ignoreCase = true) }) return null
        return live.joinToString("/")
    }

    /** Preserve first-seen bytes; append only previously unrecorded exact destination paths. */
    fun mergeFirst(first: File, incoming: File, output: File) {
        require(output.canonicalFile != first.canonicalFile && output.canonicalFile != incoming.canonicalFile)
        val seen = LinkedHashMap<String, String>()
        var total = 0L
        try {
            ZipOutputStream(output.outputStream().buffered()).use { destination ->
                for (source in listOf(first, incoming)) {
                    ZipFile(source).use { zip ->
                        val sourceSeen = HashSet<String>()
                        var sourceEntries = 0
                        val entries = zip.entries()
                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            if (++sourceEntries > MAX_ENTRIES) throw IOException("Backup memiliki terlalu banyak item.")
                            if (entry.isDirectory) continue
                            val path = livePath(entry.name) ?: throw IOException("Path backup tidak aman: ${entry.name}")
                            val key = path.lowercase(Locale.ROOT)
                            if (!sourceSeen.add(key)) throw IOException("Path tujuan duplikat dalam arsip backup: $path")
                            val previous = seen[key]
                            if (previous != null) {
                                if (previous != path) throw IOException("Konflik huruf besar/kecil pada backup: $path")
                                continue
                            }
                            seen[key] = path
                            if (seen.size > MAX_ENTRIES || entry.size < 0 || entry.size > MAX_BYTES - total) {
                                throw IOException("Gabungan backup melebihi batas aman.")
                            }
                            total += entry.size
                            destination.putNextEntry(ZipEntry(entry.name).apply { time = entry.time.coerceAtLeast(0L) })
                            zip.getInputStream(entry).use { input ->
                                ZipIntegrity.read(input, entry, entry.size) { bytes, count -> destination.write(bytes, 0, count) }
                            }
                            destination.closeEntry()
                        }
                    }
                }
            }
        } catch (error: Exception) {
            output.delete()
            throw error
        }
    }
}

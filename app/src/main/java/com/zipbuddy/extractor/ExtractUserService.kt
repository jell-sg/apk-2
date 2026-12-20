package com.zipbuddy.extractor

import android.os.ParcelFileDescriptor
import android.os.RemoteException
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

/** Shizuku user service: scans and extracts only detected asset folders. */
class ExtractUserService : IExtractService.Stub() {
    private data class Match(val category: String, val relativeParts: List<String>)
    private val combinedMarkers = listOf("artuiaudioastcinpack", "artuiaudio")
    private val categories = setOf("art", "audio", "ui")
    private val maxEntries = 100_000
    private val maxBytes = 2L * 1024L * 1024L * 1024L

    // Each call consumes its own descriptor. Never dup and reuse the same ZIP fd:
    // duplicated descriptors share the underlying file offset on many providers.
    private fun zipStream(fd: ParcelFileDescriptor): ZipInputStream =
        ZipInputStream(ParcelFileDescriptor.AutoCloseInputStream(fd).buffered())

    private fun matchPath(name: String, isDirectory: Boolean): Match? {
        val normalized = name.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.split('/').any { it == ".." }) return null
        val parts = normalized.split('/').filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        val folderLimit = if (isDirectory) parts.size else parts.lastIndex
        val folderIndices = (0 until folderLimit).toList()
        // Prefer a specific Art/Audio/UI folder, including when nested in a combined pack.
        val categoryIndex = folderIndices.firstOrNull { index ->
            parts[index].lowercase(Locale.ROOT).filter { it.isLetterOrDigit() } in categories
        }
        if (categoryIndex != null) {
            val categoryKey = parts[categoryIndex].lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
            val category = when (categoryKey) { "art" -> "Art"; "audio" -> "Audio"; else -> "UI" }
            return Match(category, parts.drop(categoryIndex))
        }
        val packIndex = folderIndices.firstOrNull { index ->
            val key = parts[index].lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
            combinedMarkers.any { key.contains(it) }
        } ?: return null
        val hasCategoryChildren = folderIndices.any { index ->
            index > packIndex && parts[index].lowercase(Locale.ROOT).filter { it.isLetterOrDigit() } in categories
        }
        return if (hasCategoryChildren) null else Match("PACK", parts.drop(packIndex + 1))
    }

    override fun scan(zipFd: ParcelFileDescriptor): String {
        return try {
            scanInternal(zipFd)
        } catch (error: Exception) {
            try { zipFd.close() } catch (_: Exception) { }
            // Do not let checked I/O exceptions escape the Binder transaction.
            throw IllegalStateException(error.message ?: "ZIP gagal dipindai.", error)
        }
    }

    private fun scanInternal(zipFd: ParcelFileDescriptor): String {
        val counts = linkedMapOf("Art" to 0, "Audio" to 0, "UI" to 0, "PACK" to 0)
        val bytes = linkedMapOf("Art" to 0L, "Audio" to 0L, "UI" to 0L, "PACK" to 0L)
        var entries = 0
        var totalFiles = 0
        var totalBytes = 0L
        var unknownSizes = 0
        zipStream(zipFd).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > maxEntries) throw IOException("ZIP berisi terlalu banyak item (maksimal 100.000).")
                val match = matchPath(entry.name, entry.isDirectory)
                if (match != null && !entry.isDirectory && match.relativeParts.isNotEmpty()) {
                    counts[match.category] = (counts[match.category] ?: 0) + 1
                    totalFiles++
                    if (entry.size >= 0) {
                        bytes[match.category] = (bytes[match.category] ?: 0L) + entry.size
                        totalBytes += entry.size
                    } else unknownSizes++
                }
                // Drain every entry so malformed streams/CRC issues surface during validation.
                val buffer = ByteArray(32 * 1024)
                while (zip.read(buffer) >= 0) { }
                zip.closeEntry()
            }
        }
        if (entries == 0) throw ZipException("Arsip kosong atau bukan file ZIP yang valid.")
        val result = JSONObject()
        result.put("totalFiles", totalFiles)
        result.put("totalBytes", totalBytes)
        result.put("unknownSizes", unknownSizes)
        val array = JSONArray()
        counts.forEach { (name, count) ->
            if (count > 0) array.put(JSONObject().put("name", name).put("count", count).put("bytes", bytes[name] ?: 0L))
        }
        result.put("folders", array)
        result.put("entries", entries)
        result.put("valid", true)
        return result.toString()
    }

    override fun extract(
        countZipFd: ParcelFileDescriptor,
        extractZipFd: ParcelFileDescriptor,
        destination: String,
        selectedCategories: String,
        callback: IExtractCallback
    ): String {
        return try {
            extractInternal(countZipFd, extractZipFd, destination, selectedCategories, callback)
        } catch (error: Exception) {
            try { countZipFd.close() } catch (_: Exception) { }
            try { extractZipFd.close() } catch (_: Exception) { }
            // Binder can marshal RuntimeExceptions back to the app; a raw IOException
            // escaping a Shizuku service can terminate that service process.
            throw IllegalStateException(error.message ?: "Ekstraksi ZIP gagal.", error)
        }
    }

    private fun extractInternal(
        countZipFd: ParcelFileDescriptor,
        extractZipFd: ParcelFileDescriptor,
        destination: String,
        selectedCategories: String,
        callback: IExtractCallback
    ): String {
        val selected = JSONArray(selectedCategories).let { array ->
            (0 until array.length()).map { array.getString(it) }.toSet()
        }
        if (selected.isEmpty()) throw IOException("Pilih minimal satu folder asset.")
        val root = File(destination).canonicalFile
        if (!root.exists() && !root.mkdirs()) throw IOException("Tidak bisa membuat folder assets.")
        if (!root.isDirectory) throw IOException("Tujuan assets bukan direktori.")

        // Count selected files first so progress has a stable denominator.
        var totalFiles = 0
        var expectedBytes = 0L
        var unknownSizes = false
        zipStream(countZipFd).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) {
                    val match = matchPath(entry.name, false)
                    if (match != null && match.category in selected && match.relativeParts.isNotEmpty()) {
                        totalFiles++
                        if (entry.size >= 0) expectedBytes += entry.size else unknownSizes = true
                    }
                }
                // Consume the current item so CRC/stream errors are also detected during validation.
                val drain = ByteArray(16 * 1024)
                while (zip.read(drain) >= 0) { }
                zip.closeEntry()
            }
        }

        if (totalFiles == 0) throw IOException("Folder yang dipilih tidak berisi file yang bisa diekstrak.")

        var extracted = 0
        var bytesWritten = 0L
        var lastProgressAt = 0L
        var lastProgressBytes = 0L
        zipStream(extractZipFd).use { zip ->
            var seen = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                seen++
                if (seen > maxEntries) throw IOException("ZIP berisi terlalu banyak item.")
                val match = matchPath(entry.name, entry.isDirectory)
                if (entry.isDirectory || match == null || match.category !in selected || match.relativeParts.isEmpty()) {
                    zip.closeEntry(); continue
                }
                val relativePath = match.relativeParts.joinToString("/")
                val outFile = File(root, relativePath).canonicalFile
                val prefix = root.path + File.separator
                if (!outFile.path.startsWith(prefix)) throw IOException("Jalur ZIP keluar dari folder assets.")
                outFile.parentFile?.let { if (!it.exists() && !it.mkdirs()) throw IOException("Gagal membuat subfolder assets.") }
                FileOutputStream(outFile).buffered().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        bytesWritten += read
                        if (bytesWritten > maxBytes) throw IOException("Ukuran hasil ekstrak melebihi batas 2 GB.")
                        output.write(buffer, 0, read)
                        val now = SystemClock.elapsedRealtime()
                        // Throttle Binder/UI callbacks for large files to avoid flooding the main thread.
                        if (bytesWritten - lastProgressBytes >= 512L * 1024L || now - lastProgressAt >= 200L) {
                            try { callback.onProgress(extracted + 1, totalFiles, bytesWritten, if (unknownSizes) 0L else expectedBytes) } catch (_: RemoteException) { }
                            lastProgressAt = now
                            lastProgressBytes = bytesWritten
                        }
                    }
                }
                extracted++
                try { callback.onProgress(extracted, totalFiles, bytesWritten, if (unknownSizes) 0L else expectedBytes) } catch (_: RemoteException) { }
                lastProgressAt = SystemClock.elapsedRealtime()
                lastProgressBytes = bytesWritten
                zip.closeEntry()
            }
        }
        if (extracted == 0) throw IOException("Tidak ada file yang cocok dengan folder pilihan.")
        return "Berhasil mengekstrak $extracted file ke ${root.path}."
    }

    override fun destroy() { }
}

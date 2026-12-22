package com.zipbuddy.extractor

import android.os.ParcelFileDescriptor
import android.os.RemoteException
import android.os.SystemClock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.util.Locale
import java.util.ArrayDeque
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

/** Shizuku user service: scans, previews and extracts only detected asset folders. */
class ExtractUserService : IExtractService.Stub() {
    private data class Match(val category: String, val relativeParts: List<String>)
    private val combinedMarkers = listOf("artuiaudioastcinpack", "artuiaudio")
    private val categories = setOf("art", "audio", "ui")
    private val maxEntries = 100_000
    private val maxBytes = 2L * 1024L * 1024L * 1024L
    private val downloadDirectory = File("/storage/emulated/0/Download").canonicalFile
    private val maxDownloadZipResults = 500
    private val maxDownloadScanDepth = 5

    /** List ZIP archives in the public Download folder using the Shizuku shell identity. */
    override fun listDownloadZipFiles(directoryPath: String): String {
        val requested = File(directoryPath).canonicalFile
        if (requested.path != downloadDirectory.path) {
            throw SecurityException("Pemindaian hanya diizinkan pada /storage/emulated/0/Download.")
        }
        if (!downloadDirectory.exists() || !downloadDirectory.isDirectory || !downloadDirectory.canRead()) {
            throw IOException("Folder /storage/emulated/0/Download tidak dapat dibaca oleh layanan Shizuku.")
        }

        data class PendingFolder(val folder: File, val depth: Int)
        val queue = ArrayDeque<PendingFolder>()
        val visited = HashSet<String>()
        val results = JSONArray()
        queue.add(PendingFolder(downloadDirectory, 0))

        while (queue.isNotEmpty() && results.length() < maxDownloadZipResults) {
            val current = queue.removeFirst()
            val canonicalFolder = try { current.folder.canonicalFile } catch (_: Exception) { continue }
            val canonicalPath = canonicalFolder.path
            if (canonicalPath != downloadDirectory.path && !canonicalPath.startsWith(downloadDirectory.path + File.separator)) continue
            if (!visited.add(canonicalPath)) continue

            val children = canonicalFolder.listFiles() ?: continue
            for (child in children) {
                if (results.length() >= maxDownloadZipResults) break
                val safeChild = try { child.canonicalFile } catch (_: Exception) { continue }
                val childPath = safeChild.path
                if (childPath != downloadDirectory.path && !childPath.startsWith(downloadDirectory.path + File.separator)) continue
                if (safeChild.isDirectory) {
                    if (current.depth < maxDownloadScanDepth) queue.add(PendingFolder(safeChild, current.depth + 1))
                } else if (safeChild.isFile && safeChild.name.lowercase(Locale.ROOT).endsWith(".zip") && safeChild.canRead()) {
                    results.put(JSONObject()
                        .put("path", safeChild.path)
                        .put("name", safeChild.name)
                        .put("size", safeChild.length())
                        .put("modified", safeChild.lastModified())
                        .put("parent", safeChild.parentFile?.name ?: "Download"))
                }
            }
        }

        // Sort newest first without depending on a JSON library outside Android.
        val sorted = (0 until results.length()).map { results.getJSONObject(it) }
            .sortedByDescending { it.optLong("modified") }
        val output = JSONArray()
        sorted.forEach { output.put(it) }
        return JSONObject()
            .put("directory", downloadDirectory.path)
            .put("count", output.length())
            .put("truncated", output.length() >= maxDownloadZipResults)
            .put("files", output)
            .toString()
    }

    /** Return a read-only descriptor only for a ZIP physically inside the Download folder. */
    override fun openDownloadZip(filePath: String): ParcelFileDescriptor {
        val file = File(filePath).canonicalFile
        val prefix = downloadDirectory.path + File.separator
        if (!file.path.startsWith(prefix)) throw SecurityException("File ZIP berada di luar folder Download.")
        if (!file.isFile || !file.name.lowercase(Locale.ROOT).endsWith(".zip") || !file.canRead()) {
            throw FileNotFoundException("File ZIP tidak ditemukan atau tidak dapat dibaca.")
        }
        if (file.length() <= 0L) throw IOException("File ZIP kosong.")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun zipStream(fd: ParcelFileDescriptor): ZipInputStream =
        ZipInputStream(ParcelFileDescriptor.AutoCloseInputStream(fd).buffered())

    private fun matchPath(name: String, isDirectory: Boolean): Match? {
        val normalized = name.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.split('/').any { it == ".." }) return null
        val parts = normalized.split('/').filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        val folderLimit = if (isDirectory) parts.size else parts.lastIndex
        val folderIndices = (0 until folderLimit).toList()
        val categoryIndex = folderIndices.firstOrNull { index ->
            parts[index].lowercase(Locale.ROOT).filter { it.isLetterOrDigit() } in categories
        }
        if (categoryIndex != null) {
            val key = parts[categoryIndex].lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
            val category = when (key) { "art" -> "Art"; "audio" -> "Audio"; else -> "UI" }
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

    private fun selectedSet(json: String): Set<String> = JSONArray(json).let { array ->
        (0 until array.length()).map { array.getString(it) }.toSet()
    }

    private fun drainEntry(zip: ZipInputStream, bufferSize: Int = 16 * 1024): Long {
        val buffer = ByteArray(bufferSize)
        var count = 0L
        while (true) {
            val read = zip.read(buffer)
            if (read < 0) break
            if (read > 0) count += read
        }
        return count
    }

    private fun canonicalOutput(root: File, relativeParts: List<String>): File {
        val relativePath = relativeParts.joinToString("/")
        val outFile = File(root, relativePath).canonicalFile
        val prefix = root.path + File.separator
        if (!outFile.path.startsWith(prefix)) throw IOException("Jalur ZIP keluar dari folder assets.")
        return outFile
    }

    private fun availableSpace(path: File): Long {
        var probe: File? = path
        while (probe != null && !probe.exists()) probe = probe.parentFile
        return probe?.usableSpace ?: 0L
    }

    override fun scan(zipFd: ParcelFileDescriptor): String {
        return try {
            scanInternal(zipFd)
        } catch (error: Exception) {
            try { zipFd.close() } catch (_: Exception) { }
            throw IllegalStateException(error.message ?: "ZIP gagal dipindai.", error)
        }
    }

    private fun scanInternal(zipFd: ParcelFileDescriptor): String {
        val counts = linkedMapOf("Art" to 0, "Audio" to 0, "UI" to 0, "PACK" to 0)
        val bytes = linkedMapOf("Art" to 0L, "Audio" to 0L, "UI" to 0L, "PACK" to 0L)
        var entries = 0
        var totalFiles = 0
        var totalBytes = 0L
        zipStream(zipFd).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > maxEntries) throw IOException("ZIP berisi terlalu banyak item (maksimal 100.000).")
                val match = matchPath(entry.name, entry.isDirectory)
                val size = drainEntry(zip)
                if (match != null && !entry.isDirectory && match.relativeParts.isNotEmpty()) {
                    counts[match.category] = (counts[match.category] ?: 0) + 1
                    bytes[match.category] = (bytes[match.category] ?: 0L) + size
                    totalFiles++
                    totalBytes += size
                    if (totalBytes > maxBytes) throw IOException("Ukuran asset ZIP melebihi batas 2 GB.")
                }
                zip.closeEntry()
            }
        }
        if (entries == 0) throw ZipException("Arsip kosong atau bukan file ZIP yang valid.")
        val result = JSONObject()
            .put("totalFiles", totalFiles)
            .put("totalBytes", totalBytes)
            .put("unknownSizes", 0)
            .put("entries", entries)
            .put("valid", true)
        val folders = JSONArray()
        counts.forEach { (name, count) ->
            if (count > 0) folders.put(JSONObject().put("name", name).put("count", count).put("bytes", bytes[name] ?: 0L))
        }
        result.put("folders", folders)
        return result.toString()
    }

    override fun preview(zipFd: ParcelFileDescriptor, destination: String, selectedCategories: String): String {
        return try {
            previewInternal(zipFd, destination, selectedCategories)
        } catch (error: Exception) {
            try { zipFd.close() } catch (_: Exception) { }
            throw IllegalStateException(error.message ?: "Preview ZIP gagal.", error)
        }
    }

    private fun previewInternal(zipFd: ParcelFileDescriptor, destination: String, selectedCategories: String): String {
        val selected = selectedSet(selectedCategories)
        if (selected.isEmpty()) throw IOException("Pilih minimal satu folder asset.")
        val root = File(destination).canonicalFile
        var entries = 0
        var files = 0
        var requiredBytes = 0L
        var requiredBytesIfSkipping = 0L
        var conflicts = 0
        val conflictPaths = JSONArray()
        val previewPaths = JSONArray()
        val uniquePaths = HashSet<String>()
        zipStream(zipFd).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > maxEntries) throw IOException("ZIP berisi terlalu banyak item (maksimal 100.000).")
                val match = matchPath(entry.name, entry.isDirectory)
                val matched = if (!entry.isDirectory && match != null && match.category in selected && match.relativeParts.isNotEmpty()) match else null
                var wouldWriteWhenSkipping = false
                if (matched != null) {
                    val outFile = canonicalOutput(root, matched.relativeParts)
                    val firstOccurrence = uniquePaths.add(outFile.path)
                    val existsAlready = outFile.exists()
                    if (!firstOccurrence || existsAlready) {
                        // Existing output paths and duplicate entries in one archive need a user decision.
                        conflicts++
                        if (conflictPaths.length() < 30) conflictPaths.put(matched.relativeParts.joinToString("/"))
                    } else {
                        wouldWriteWhenSkipping = true
                    }
                    files++
                    if (previewPaths.length() < 60) previewPaths.put(matched.relativeParts.joinToString("/"))
                }
                val size = drainEntry(zip)
                if (matched != null) {
                    requiredBytes += size
                    if (wouldWriteWhenSkipping) requiredBytesIfSkipping += size
                    if (requiredBytes > maxBytes || requiredBytesIfSkipping > maxBytes) throw IOException("Ukuran asset ZIP melebihi batas 2 GB.")
                }
                zip.closeEntry()
            }
        }
        if (entries == 0) throw ZipException("Arsip kosong atau bukan file ZIP yang valid.")
        if (files == 0) throw IOException("Folder pilihan tidak memiliki file yang bisa diekstrak.")
        val result = JSONObject()
            .put("entries", entries)
            .put("files", files)
            .put("requiredBytes", requiredBytes)
            .put("requiredBytesIfSkipping", requiredBytesIfSkipping)
            .put("availableBytes", availableSpace(root))
            .put("conflicts", conflicts)
            .put("conflictPaths", conflictPaths)
            .put("previewPaths", previewPaths)
            .put("destination", root.path)
            .put("valid", true)
        return result.toString()
    }

    override fun extract(
        countZipFd: ParcelFileDescriptor,
        extractZipFd: ParcelFileDescriptor,
        destination: String,
        selectedCategories: String,
        overwriteExisting: Boolean,
        callback: IExtractCallback
    ): String {
        return try {
            extractInternal(countZipFd, extractZipFd, destination, selectedCategories, overwriteExisting, callback)
        } catch (error: Exception) {
            try { countZipFd.close() } catch (_: Exception) { }
            try { extractZipFd.close() } catch (_: Exception) { }
            throw IllegalStateException(error.message ?: "Ekstraksi ZIP gagal.", error)
        }
    }

    private fun extractInternal(
        countZipFd: ParcelFileDescriptor,
        extractZipFd: ParcelFileDescriptor,
        destination: String,
        selectedCategories: String,
        overwriteExisting: Boolean,
        callback: IExtractCallback
    ): String {
        val selected = selectedSet(selectedCategories)
        if (selected.isEmpty()) throw IOException("Pilih minimal satu folder asset.")
        val root = File(destination).canonicalFile
        if (!root.exists() && !root.mkdirs()) throw IOException("Tidak bisa membuat folder assets.")
        if (!root.isDirectory) throw IOException("Tujuan assets bukan direktori.")

        var totalFiles = 0
        var totalBytes = 0L
        zipStream(countZipFd).use { zip ->
            var entries = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > maxEntries) throw IOException("ZIP berisi terlalu banyak item.")
                val match = matchPath(entry.name, entry.isDirectory)
                val size = drainEntry(zip)
                if (!entry.isDirectory && match != null && match.category in selected && match.relativeParts.isNotEmpty()) {
                    totalFiles++
                    totalBytes += size
                    if (totalBytes > maxBytes) throw IOException("Ukuran asset ZIP melebihi batas 2 GB.")
                }
                zip.closeEntry()
            }
        }
        if (totalFiles == 0) throw IOException("Folder yang dipilih tidak berisi file yang bisa diekstrak.")

        var extracted = 0
        var skipped = 0
        var processed = 0
        // Counts uncompressed bytes consumed from selected entries, including files skipped by Safe Replace.
        var bytesProcessed = 0L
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
                    zip.closeEntry()
                    continue
                }
                val outFile = canonicalOutput(root, match.relativeParts)
                if (outFile.exists()) {
                    if (outFile.isDirectory) throw IOException("Konflik: tujuan file merupakan folder (${match.relativeParts.last()}).")
                    if (!overwriteExisting) {
                        val skippedBytes = drainEntry(zip)
                        bytesProcessed += skippedBytes
                        skipped++
                        processed++
                        try { callback.onProgress(processed, totalFiles, bytesProcessed, totalBytes) } catch (_: RemoteException) { }
                        zip.closeEntry()
                        continue
                    }
                }
                outFile.parentFile?.let { if (!it.exists() && !it.mkdirs()) throw IOException("Gagal membuat subfolder assets.") }
                FileOutputStream(outFile).buffered().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        bytesProcessed += read
                        if (bytesProcessed > maxBytes) throw IOException("Ukuran hasil ekstrak melebihi batas 2 GB.")
                        output.write(buffer, 0, read)
                        val now = SystemClock.elapsedRealtime()
                        if (bytesProcessed - lastProgressBytes >= 512L * 1024L || now - lastProgressAt >= 200L) {
                            try { callback.onProgress(processed + 1, totalFiles, bytesProcessed, totalBytes) } catch (_: RemoteException) { }
                            lastProgressAt = now
                            lastProgressBytes = bytesProcessed
                        }
                    }
                }
                extracted++
                processed++
                try { callback.onProgress(processed, totalFiles, bytesProcessed, totalBytes) } catch (_: RemoteException) { }
                lastProgressAt = SystemClock.elapsedRealtime()
                lastProgressBytes = bytesProcessed
                zip.closeEntry()
            }
        }
        if (extracted == 0 && skipped == 0) throw IOException("Tidak ada file yang cocok dengan folder pilihan.")
        return "Selesai: $extracted file diekstrak, $skipped dilewati ke ${root.path}."
    }


    override fun destroy() { }
}

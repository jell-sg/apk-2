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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

/** Shizuku user service: scans, previews and extracts only detected asset folders. */
class ExtractUserService : IExtractService.Stub() {
    private data class Match(val category: String, val relativeParts: List<String>)
    private val combinedMarkers = listOf("artuiaudioastcinpack", "artuiaudio")
    private val categories = setOf("art", "audio", "ui")
    private val maxEntries = 100_000
    private val maxBytes = 2L * 1024L * 1024L * 1024L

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
        zipStream(countZipFd).use { zip ->
            var entries = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > maxEntries) throw IOException("ZIP berisi terlalu banyak item.")
                val match = matchPath(entry.name, entry.isDirectory)
                if (!entry.isDirectory && match != null && match.category in selected && match.relativeParts.isNotEmpty()) totalFiles++
                drainEntry(zip)
                zip.closeEntry()
            }
        }
        if (totalFiles == 0) throw IOException("Folder yang dipilih tidak berisi file yang bisa diekstrak.")

        var extracted = 0
        var skipped = 0
        var processed = 0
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
                    zip.closeEntry()
                    continue
                }
                val outFile = canonicalOutput(root, match.relativeParts)
                if (outFile.exists()) {
                    if (outFile.isDirectory) throw IOException("Konflik: tujuan file merupakan folder (${match.relativeParts.last()}).")
                    if (!overwriteExisting) {
                        skipped++
                        processed++
                        zip.closeEntry()
                        try { callback.onProgress(processed, totalFiles, bytesWritten, 0L) } catch (_: RemoteException) { }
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
                        bytesWritten += read
                        if (bytesWritten > maxBytes) throw IOException("Ukuran hasil ekstrak melebihi batas 2 GB.")
                        output.write(buffer, 0, read)
                        val now = SystemClock.elapsedRealtime()
                        if (bytesWritten - lastProgressBytes >= 512L * 1024L || now - lastProgressAt >= 200L) {
                            try { callback.onProgress(processed + 1, totalFiles, bytesWritten, 0L) } catch (_: RemoteException) { }
                            lastProgressAt = now
                            lastProgressBytes = bytesWritten
                        }
                    }
                }
                extracted++
                processed++
                try { callback.onProgress(processed, totalFiles, bytesWritten, 0L) } catch (_: RemoteException) { }
                lastProgressAt = SystemClock.elapsedRealtime()
                lastProgressBytes = bytesWritten
                zip.closeEntry()
            }
        }
        if (extracted == 0 && skipped == 0) throw IOException("Tidak ada file yang cocok dengan folder pilihan.")
        return "Selesai: $extracted file diekstrak, $skipped dilewati ke ${root.path}."
    }


    private fun canonicalDirectory(path: String): File = File(path).canonicalFile

    private fun ensureInside(parent: File, child: File) {
        val prefix = parent.path.trimEnd(File.separatorChar) + File.separator
        if (!child.path.startsWith(prefix)) throw IOException("Lokasi backup tidak valid.")
    }

    private data class TreeStats(var files: Int = 0, var bytes: Long = 0L)

    private fun walkFiles(root: File, current: File = root, visitor: (File, String) -> Unit): TreeStats {
        val stats = TreeStats()
        val stack = ArrayDeque<File>()
        stack.add(current)
        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: throw IOException("Tidak dapat membaca folder ${dir.path}.")
            for (child in children) {
                val canonical = child.canonicalFile
                ensureInside(root, canonical)
                if (canonical.isDirectory) {
                    stack.add(canonical)
                } else if (canonical.isFile) {
                    stats.files++
                    stats.bytes += canonical.length()
                    if (stats.files > maxEntries) throw IOException("Folder berisi terlalu banyak file.")
                    if (stats.bytes > 16L * 1024L * 1024L * 1024L) throw IOException("Ukuran folder melebihi batas backup 16 GB.")
                    visitor(canonical, root.toPath().relativize(canonical.toPath()).toString().replace('\\', '/'))
                }
            }
        }
        return stats
    }

    private fun copyFile(source: File, target: File) {
        target.parentFile?.let { if (!it.exists() && !it.mkdirs()) throw IOException("Gagal membuat folder ${it.path}.") }
        source.inputStream().buffered().use { input ->
            target.outputStream().buffered().use { output -> input.copyTo(output, 64 * 1024) }
        }
    }

    private fun makeBackupSession(root: File, backupRoot: File, prefix: String = "backup"): Pair<File, TreeStats> {
        if (!root.exists() || !root.isDirectory) throw IOException("Folder assets belum tersedia untuk dicadangkan.")
        val backupBase = backupRoot.canonicalFile
        if (!backupBase.exists() && !backupBase.mkdirs()) throw IOException("Tidak dapat membuat folder backup.")
        val measured = walkFiles(root) { _, _ -> }
        if (measured.files == 0) throw IOException("Folder assets kosong. Tidak ada file untuk dicadangkan.")
        val available = availableSpace(backupBase)
        if (available > 0L && measured.bytes > available) {
            throw IOException("Ruang backup tidak mencukupi. Butuh ${measured.bytes} byte, tersedia ${available} byte.")
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val session = File(backupBase, "${prefix}_$stamp").canonicalFile
        ensureInside(backupBase, session)
        if (!session.mkdirs()) throw IOException("Tidak dapat membuat sesi backup.")
        try {
            val stats = walkFiles(root) { source, relative ->
                copyFile(source, File(session, relative))
            }
            session.setLastModified(System.currentTimeMillis())
            return session to stats
        } catch (error: Exception) {
            session.deleteRecursively()
            throw error
        }
    }

    override fun inspectAssets(destination: String): String {
        val root = canonicalDirectory(destination)
        if (!root.exists() || !root.isDirectory) {
            return JSONObject().put("exists", false).put("files", 0).put("bytes", 0).put("categories", JSONArray()).toString()
        }
        val categories = JSONArray()
        val overall = TreeStats()
        val categoryNames = listOf("Art", "Audio", "UI")
        for (name in categoryNames) {
            val folder = File(root, name).canonicalFile
            if (!folder.exists() || !folder.isDirectory) continue
            val stats = walkFiles(folder) { _, _ -> }
            overall.files += stats.files
            overall.bytes += stats.bytes
            categories.put(JSONObject().put("name", name).put("files", stats.files).put("bytes", stats.bytes))
        }
        val other = TreeStats()
        root.listFiles()?.forEach { entry ->
            if (entry.isFile) {
                other.files++
                other.bytes += entry.length()
            } else if (entry.isDirectory && entry.name !in categoryNames) {
                val stats = walkFiles(entry.canonicalFile) { _, _ -> }
                other.files += stats.files
                other.bytes += stats.bytes
            }
        }
        overall.files += other.files
        overall.bytes += other.bytes
        if (other.files > 0) categories.put(JSONObject().put("name", "Lainnya").put("files", other.files).put("bytes", other.bytes))
        return JSONObject().put("exists", true).put("files", overall.files).put("bytes", overall.bytes)
            .put("categories", categories).put("path", root.path).toString()
    }

    override fun createBackup(destination: String, backupRoot: String): String {
        val root = canonicalDirectory(destination)
        val backupBase = canonicalDirectory(backupRoot)
        val (session, stats) = makeBackupSession(root, backupBase)
        return JSONObject().put("path", session.path).put("name", session.name)
            .put("files", stats.files).put("bytes", stats.bytes).toString()
    }

    override fun listBackups(backupRoot: String): String {
        val root = canonicalDirectory(backupRoot)
        if (!root.exists()) return JSONObject().put("backups", JSONArray()).toString()
        if (!root.isDirectory) throw IOException("Lokasi backup bukan folder.")
        val backups = JSONArray()
        val sessions = root.listFiles()?.filter { it.isDirectory && (it.name.startsWith("backup_") || it.name.startsWith("before_restore_")) }
            ?.sortedByDescending { it.lastModified() }.orEmpty()
        for (session in sessions.take(50)) {
            val stats = walkFiles(session.canonicalFile) { _, _ -> }
            backups.put(JSONObject().put("name", session.name).put("path", session.canonicalPath)
                .put("files", stats.files).put("bytes", stats.bytes).put("time", session.lastModified()))
        }
        return JSONObject().put("backups", backups).toString()
    }

    override fun restoreBackup(backupSessionPath: String, backupRoot: String, destination: String): String {
        val backupBase = canonicalDirectory(backupRoot)
        val session = File(backupSessionPath).canonicalFile
        ensureInside(backupBase, session)
        if (!session.exists() || !session.isDirectory) throw IOException("Backup yang dipilih tidak ditemukan.")
        val destinationRoot = canonicalDirectory(destination)
        if (destinationRoot.exists() && destinationRoot.isDirectory && (destinationRoot.listFiles()?.isNotEmpty() == true)) {
            // Keep a safety snapshot before restoring, so the current assets can still be recovered.
            try { makeBackupSession(destinationRoot, backupBase, "before_restore") } catch (error: Exception) {
                throw IOException("Backup pengaman gagal dibuat: ${error.message}")
            }
        }
        if (!destinationRoot.exists() && !destinationRoot.mkdirs()) throw IOException("Tidak dapat membuat folder assets tujuan.")
        var restored = 0
        var bytes = 0L
        val stats = walkFiles(session) { source, relative ->
            val target = File(destinationRoot, relative).canonicalFile
            ensureInside(destinationRoot, target)
            copyFile(source, target)
            restored++
            bytes += source.length()
        }
        return JSONObject().put("files", restored).put("bytes", bytes).put("backup", session.name)
            .put("safetySnapshotCreated", destinationRoot.exists()).toString()
    }

    override fun destroy() { }
}

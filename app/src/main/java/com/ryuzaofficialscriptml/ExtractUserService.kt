package com.ryuzaofficialscriptml

import android.os.ParcelFileDescriptor
import android.os.RemoteException
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.Closeable
import java.io.FilterInputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.InputStream
import java.io.FileInputStream
import java.util.Locale
import java.util.ArrayDeque
import java.util.zip.ZipException
import java.util.zip.ZipInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import java.util.zip.Deflater

/** Shizuku user service: scans, previews and extracts only detected asset folders. */
class ExtractUserService : IExtractService.Stub() {
    @Volatile private var serviceShuttingDown = false

    /** Lightweight Binder round-trip used by the app to verify that the extractor is responsive. */
    override fun ping(): Boolean = !serviceShuttingDown

    /** Tests only the supported Global assets directory; never modifies existing game files. */
    override fun probeAssetAccess(destination: String): String {
        val allowed = "/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets"
        if (destination != allowed) return "Gagal: target folder tidak didukung."
        if (serviceShuttingDown) return "Gagal: extractor sedang berhenti."
        return try {
            val root = File(allowed).canonicalFile
            val expectedParent = File("/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017").canonicalFile
            if (root != File(expectedParent, "assets") || !root.isDirectory) {
                return "Gagal: folder assets belum tersedia. Buka MLBB dan selesaikan download resource terlebih dahulu."
            }
            if (!root.canRead() || !root.canWrite() || root.list() == null) {
                return "Gagal: Shizuku tidak memiliki akses baca/tulis folder assets."
            }
            // createTempFile guarantees a unique new file; no existing asset is overwritten.
            val probe = File.createTempFile(".ryuza-access-", ".tmp", root)
            try {
                val expected = "RYUZA_ACCESS_TEST".toByteArray(Charsets.UTF_8)
                FileOutputStream(probe).use { output -> output.write(expected); output.flush() }
                val actual = ByteArray(expected.size)
                val matches = FileInputStream(probe).use { input ->
                    var offset = 0
                    while (offset < actual.size) {
                        val read = input.read(actual, offset, actual.size - offset)
                        if (read <= 0) break
                        offset += read
                    }
                    offset == actual.size && actual.contentEquals(expected) && input.read() == -1
                }
                if (!matches) throw IOException("Hasil baca ulang file uji berbeda.")
            } finally {
                if (probe.exists() && !probe.delete()) throw IOException("File uji sementara tidak dapat dihapus: ${probe.name}")
            }
            "OK"
        } catch (error: Exception) {
            "Gagal: ${error.message ?: error.javaClass.simpleName}"
        }
    }

    private data class Match(val category: String, val relativeParts: List<String>)
    private val combinedMarkers = listOf("artuiaudioastcinpack", "artuiaudio")
    private val categories = setOf("art", "audio", "ui")
    private val maxEntries = 100_000
    private val maxBytes = 2L * 1024L * 1024L * 1024L
    private val maxStagedArchiveBytes = 3L * 1024L * 1024L * 1024L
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

    /**
     * ZIP reader which prefers java.util.zip.ZipFile (central-directory based) and falls back
     * to ZipInputStream for archives whose central directory is missing/non-standard but whose
     * local file records are still readable. This is more compatible than relying only on
     * ZipInputStream, which starts strictly at the first local header.
     */
    private interface ZipArchive : Closeable {
        fun forEachEntry(block: (ZipEntry, InputStream) -> Unit)
    }

    private class LazyZipEntryInputStream(private val opener: () -> InputStream) : InputStream() {
        private var delegate: InputStream? = null
        private fun stream(): InputStream = delegate ?: opener().also { delegate = it }
        override fun read(): Int = stream().read()
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int = stream().read(buffer, offset, length)
        override fun close() { try { delegate?.close() } finally { delegate = null } }
    }

    private class ZipFileArchive(
        private val archive: ZipFile,
        private val sourceDescriptor: ParcelFileDescriptor? = null,
        private val temporaryFile: File? = null
    ) : ZipArchive {
        override fun forEachEntry(block: (ZipEntry, InputStream) -> Unit) {
            val entries = archive.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val input = LazyZipEntryInputStream { archive.getInputStream(entry) }
                try {
                    block(entry, input)
                } catch (error: Exception) {
                    throw IOException("Gagal membaca item '${entry.name}' (metode kompresi ${entry.method}): ${error.message ?: error.javaClass.simpleName}", error)
                } finally {
                    try { input.close() } catch (_: Exception) { }
                }
            }
        }

        override fun close() {
            try { archive.close() } finally {
                try { sourceDescriptor?.close() } catch (_: Exception) { }
                try { temporaryFile?.delete() } catch (_: Exception) { }
            }
        }
    }

    private class SequentialZipArchive(private val temporaryFile: File) : ZipArchive {
        override fun forEachEntry(block: (ZipEntry, InputStream) -> Unit) {
            ZipInputStream(BufferedInputStream(FileInputStream(temporaryFile))).use { zip ->
                var total = 0L
                var entries = 0
                val limit = 2L * 1024 * 1024 * 1024
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (++entries > 100_000) throw IOException("ZIP has too many entries")
                    val entryInput = object : InputStream() {
                        private fun account(n: Int): Int {
                            if (n > 0) {
                                total += n.toLong()
                                if (total > limit) throw IOException("Sequential ZIP exceeds 2 GB")
                            }
                            return n
                        }
                        override fun read(): Int { val value = zip.read(); if (value >= 0) account(1); return value }
                        override fun read(b: ByteArray, off: Int, len: Int): Int = account(zip.read(b, off, len))
                        override fun close() = Unit
                    }
                    try {
                        block(entry, entryInput)
                        // Bound even ignored entries. Never closeEntry() after a failed read.
                        while (entryInput.read(buffer) >= 0) { }
                        zip.closeEntry()
                    } catch (error: Exception) {
                        throw IOException("Gagal membaca item '${entry.name}' (metode kompresi ${entry.method}): ${error.message ?: error.javaClass.simpleName}", error)
                    }
                }
            }
        }
        override fun close() { try { temporaryFile.delete() } catch (_: Exception) { } }
    }

    private fun createTemporaryArchive(): File {
        val candidates = listOf(
            File("/data/local/tmp"),
            File(System.getProperty("java.io.tmpdir") ?: "/data/local/tmp")
        ).distinctBy { it.absolutePath }
        for (directory in candidates) {
            try {
                if ((!directory.exists() && !directory.mkdirs()) || !directory.isDirectory || !directory.canWrite()) continue
                return File.createTempFile("ryuza_zip_", ".tmp", directory)
            } catch (_: Exception) { }
        }
        throw IOException("Tidak bisa membuat file sementara untuk membaca ZIP. Periksa ruang penyimpanan perangkat.")
    }

    private fun openZipArchive(fd: ParcelFileDescriptor): ZipArchive {
        // For regular files this opens a separate seekable handle without copying a potentially
        // multi-gigabyte archive. This also allows ZipFile to read ZIP64 and data-descriptor entries.
        try {
            val descriptorPath = File("/proc/self/fd/${fd.fd}")
            if (fd.statSize >= 0L && descriptorPath.exists()) {
                val zip = ZipFile(descriptorPath)
                if (zip.size() > 0) {
                    return ZipFileArchive(zip, sourceDescriptor = fd)
                }
                // Some repacked archives expose readable local records but an empty central
                // directory. Stage them and let the sequential reader attempt a safe fallback.
                try { zip.close() } catch (_: Exception) { }
            }
        } catch (_: Exception) {
            // Some content providers expose a pipe instead of a seekable file descriptor.
            // Fall through and stage its bytes to a private temporary file.
        }

        // Opening /proc/self/fd can share the underlying file offset on some kernels. Reset
        // seekable descriptors before copying; pipes simply ignore this best-effort reset.
        try { Os.lseek(fd.fileDescriptor, 0L, OsConstants.SEEK_SET) } catch (_: Exception) { }
        val temporary = createTemporaryArchive()
        try {
            ParcelFileDescriptor.AutoCloseInputStream(fd).use { input ->
                FileOutputStream(temporary).buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        copied += read
                        if (copied > maxStagedArchiveBytes) {
                            throw IOException("File ZIP terlalu besar untuk dibaca melalui salinan sementara (maksimal 3 GB).")
                        }
                        output.write(buffer, 0, read)
                    }
                    // Reliable pipes report sender failures separately from end-of-stream.
                    if (fd.canDetectErrors()) fd.checkError()
                }
            }
            if (temporary.length() <= 0L) throw ZipException("File ZIP kosong.")

            try {
                return ZipFileArchive(ZipFile(temporary), temporaryFile = temporary)
            } catch (centralError: Exception) {
                // Last-resort compatibility path for packages with readable local headers but
                // a non-standard or absent central directory.
                return SequentialZipArchive(temporary)
            }
        } catch (error: Exception) {
            try { fd.close() } catch (_: Exception) { }
            try { temporary.delete() } catch (_: Exception) { }
            throw IOException("ZIP tidak dapat dibuka. Arsip mungkin rusak, terenkripsi, atau memakai metode kompresi yang tidak didukung: ${error.message ?: error.javaClass.simpleName}", error)
        }
    }

    private fun matchPath(name: String, isDirectory: Boolean): Match? {
        val normalized = name.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.contains('\u0000') || normalized.split('/').any { it == ".." || it == "." }) return null
        val parts = normalized.split('/').filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        val folderLimit = if (isDirectory) parts.size else parts.lastIndex
        val folderIndices = (0 until folderLimit).toList()
        val categoryIndex = folderIndices.firstOrNull { index ->
            parts[index].lowercase(Locale.ROOT).filter { it.isLetterOrDigit() } in categories
        }
        // AstcInPack is a real asset directory, not a disposable archive wrapper.
        // Keep it even when the archive also contains a normal Art/Audio/UI tree.
        val astcIndex = folderIndices.firstOrNull { index ->
            parts[index].equals("AstcInPack", ignoreCase = true)
        }
        if (astcIndex != null && (categoryIndex == null || astcIndex < categoryIndex)) {
            val relative = listOf("AstcInPack") + parts.drop(astcIndex + 1)
            val category = when (categoryIndex?.let { parts[it].lowercase(Locale.ROOT).filter { c -> c.isLetterOrDigit() } }) {
                "art" -> "Art"
                "audio" -> "Audio"
                "ui" -> "UI"
                else -> "PACK"
            }
            return Match(category, relative)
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

    private fun checkedAssetRoot(destination: String): File {
        val allowed = "/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets"
        if (destination != allowed) throw SecurityException("Unsupported asset destination")
        val root = File(allowed).canonicalFile
        val parent = File(allowed).parentFile!!.canonicalFile
        if (root != File(parent, "assets") || !root.isDirectory) throw IOException("MLBB assets directory is unavailable")
        return root
    }

    private fun canonicalOutput(root: File, relativeParts: List<String>): File = AssetPathSafety.resolve(root, relativeParts)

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
        openZipArchive(zipFd).use { archive ->
            archive.forEachEntry { entry, input ->
                entries++
                if (entries > maxEntries) throw IOException("ZIP berisi terlalu banyak item (maksimal 100.000).")
                val match = matchPath(entry.name, entry.isDirectory)
                if (match == null || entry.isDirectory || match.relativeParts.isEmpty()) return@forEachEntry
                val size = ZipIntegrity.read(input, entry, maxBytes - totalBytes).size
                counts[match.category] = (counts[match.category] ?: 0) + 1
                bytes[match.category] = (bytes[match.category] ?: 0L) + size
                totalFiles++
                totalBytes += size
                if (totalBytes > maxBytes) throw IOException("Ukuran asset ZIP melebihi batas 2 GB.")
            }
        }
        if (entries == 0) throw ZipException("Arsip tidak memiliki item yang dapat dibaca. ZIP mungkin rusak atau tidak memakai format ZIP standar.")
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

    // Full path manifests travel through a regular app-owned file descriptor, not Binder's
    // small transaction buffer. No caller-provided filesystem path is opened here.
    private fun writeManifestResult(fd: ParcelFileDescriptor, result: String) {
        ParcelFileDescriptor.AutoCloseOutputStream(fd).use { output ->
            val bytes = result.toByteArray(Charsets.UTF_8)
            if (bytes.size > 64 * 1024 * 1024) throw IOException("Asset manifest exceeds 64 MB.")
            output.write(bytes)
            output.flush()
        }
    }

    override fun previewToFile(zipFd: ParcelFileDescriptor, destination: String, selectedCategories: String, resultFd: ParcelFileDescriptor) {
        try {
            writeManifestResult(resultFd, previewInternal(zipFd, destination, selectedCategories, true))
        } catch (error: Exception) {
            throw IllegalStateException(error.message ?: "Preview ZIP gagal.", error)
        } finally {
            try { resultFd.close() } catch (_: Exception) { }
            try { zipFd.close() } catch (_: Exception) { }
        }
    }

    @Synchronized
    override fun backupExistingToFile(zipFd: ParcelFileDescriptor, destination: String, selectedCategories: String, backupOutputFd: ParcelFileDescriptor, resultFd: ParcelFileDescriptor, callback: IExtractCallback) {
        try {
            writeManifestResult(resultFd, backupExistingInternal(zipFd, destination, selectedCategories, backupOutputFd, callback))
        } catch (error: Exception) {
            throw IllegalStateException(error.message ?: "Backup asset lama gagal dibuat.", error)
        } finally {
            try { resultFd.close() } catch (_: Exception) { }
            try { backupOutputFd.close() } catch (_: Exception) { }
            try { zipFd.close() } catch (_: Exception) { }
        }
    }

    private fun previewInternal(zipFd: ParcelFileDescriptor, destination: String, selectedCategories: String, fileResult: Boolean = false): String {
        val selected = selectedSet(selectedCategories)
        if (selected.isEmpty()) throw IOException("Pilih minimal satu folder asset.")
        val root = checkedAssetRoot(destination)
        var entries = 0
        var files = 0
        var requiredBytes = 0L
        var requiredBytesIfSkipping = 0L
        var conflicts = 0
        val conflictPaths = JSONArray()
        val previewPaths = JSONArray()
        val allPaths = JSONArray()
        var pathBudget = 0L
        val uniquePaths = HashSet<String>()
        openZipArchive(zipFd).use { archive ->
            archive.forEachEntry { entry, input ->
                entries++
                if (entries > maxEntries) throw IOException("ZIP berisi terlalu banyak item (maksimal 100.000).")
                val match = matchPath(entry.name, entry.isDirectory)
                val matched = if (!entry.isDirectory && match != null && match.category in selected && match.relativeParts.isNotEmpty()) match else null
                var wouldWriteWhenSkipping = false
                if (matched != null) {
                    val outFile = canonicalOutput(root, matched.relativeParts)
                    val firstOccurrence = uniquePaths.add(outFile.path.lowercase(Locale.ROOT))
                    if (!firstOccurrence) throw IOException("Duplicate asset path: ${matched.relativeParts.joinToString("/")}")
                    val relative = matched.relativeParts.joinToString("/")
                    pathBudget += relative.length * 6 + 8
                    if (pathBudget > (if (fileResult) 64L * 1024 * 1024 else 180_000L)) throw IOException("Asset path manifest exceeds safe size limit.")
                    allPaths.put(relative)
                    val existsAlready = outFile.exists()
                    if (!firstOccurrence || existsAlready) {
                        conflicts++
                        if (conflictPaths.length() < 30) conflictPaths.put(matched.relativeParts.joinToString("/"))
                    } else {
                        wouldWriteWhenSkipping = true
                    }
                    files++
                    if (previewPaths.length() < 60) previewPaths.put(matched.relativeParts.joinToString("/"))
                }
                if (matched != null) {
                    val size = ZipIntegrity.read(input, entry, maxBytes - requiredBytes).size
                    requiredBytes += size
                    if (wouldWriteWhenSkipping) requiredBytesIfSkipping += size
                    if (requiredBytes > maxBytes || requiredBytesIfSkipping > maxBytes) throw IOException("Ukuran asset ZIP melebihi batas 2 GB.")
                }
            }
        }
        if (entries == 0) throw ZipException("Arsip tidak memiliki item yang dapat dibaca. ZIP mungkin rusak atau tidak memakai format ZIP standar.")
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
            .put("allPaths", allPaths)
            .put("destination", root.path)
            .put("valid", true)
        return result.toString()
    }

    /**
     * Creates a complete app-managed backup of the existing Art/Audio/UI asset folders.
     * Entry paths are preserved relative to the assets root so the normal extractor can
     * restore the archive without a second extraction implementation.
     */
    override fun backupAllAssets(
        destination: String,
        backupOutputFd: ParcelFileDescriptor,
        callback: IExtractCallback
    ): String {
        return try {
            backupAllAssetsInternal(destination, backupOutputFd, callback)
        } catch (error: Exception) {
            try { backupOutputFd.close() } catch (_: Exception) { }
            throw IllegalStateException(error.message ?: "Backup lengkap asset gagal dibuat.", error)
        } finally {
            try { backupOutputFd.close() } catch (_: Exception) { }
        }
    }

    private fun backupAllAssetsInternal(
        destination: String,
        backupOutputFd: ParcelFileDescriptor,
        callback: IExtractCallback
    ): String {
        val root = checkedAssetRoot(destination)
        if (!root.exists() || !root.isDirectory || !root.canRead()) {
            throw IOException("Folder assets MLBB belum tersedia atau tidak dapat dibaca.")
        }
        val prefix = root.path + File.separator
        val supportedFolders = setOf("art", "audio", "ui", "astcinpack")
        val queue = ArrayDeque<File>()
        root.listFiles()?.filter { it.name.lowercase(Locale.ROOT) in supportedFolders }?.forEach { child ->
            val folder = child.canonicalFile
            if (!folder.path.startsWith(prefix) || !folder.isDirectory) {
                throw IOException("Folder asset ${child.name} tidak valid.")
            }
            queue.add(folder)
        }
        val visitedDirectories = HashSet<String>()
        val candidates = LinkedHashMap<String, Pair<File, Pair<Long, Long>>>()
        var expectedBytes = 0L
        while (queue.isNotEmpty()) {
            val directory = queue.removeFirst().canonicalFile
            if (!directory.path.startsWith(prefix) || !visitedDirectories.add(directory.path)) continue
            val children = directory.listFiles()?.sortedBy { it.name }
                ?: throw IOException("Tidak dapat membaca isi folder ${directory.name}.")
            for (child in children) {
                val canonical = child.canonicalFile
                if (!canonical.path.startsWith(prefix)) {
                    throw IOException("Backup dibatalkan: ditemukan path yang keluar dari folder assets.")
                }
                if (canonical.isDirectory) {
                    queue.add(canonical)
                } else if (canonical.isFile) {
                    if (canonical.name.endsWith(".part", ignoreCase = true) || canonical.name.contains(".ryuza-", ignoreCase = true)) continue
                    if (!canonical.canRead()) throw IOException("File asset tidak dapat dibaca: ${canonical.name}")
                    val relative = canonical.path.removePrefix(prefix).replace(File.separatorChar, '/')
                    if (relative.isBlank() || relative.startsWith("/") || relative.split('/').any { it == ".." || it.isBlank() }) {
                        throw IOException("Path asset tidak aman: $relative")
                    }
                    val size = canonical.length()
                    if (Long.MAX_VALUE - expectedBytes < size) throw IOException("Ukuran backup melewati batas perhitungan.")
                    expectedBytes += size
                    if (expectedBytes > maxBytes) throw IOException("Ukuran backup asset melebihi batas aman 2 GB.")
                    if (candidates.size >= maxEntries) throw IOException("Jumlah file asset melebihi batas 100.000 file.")
                    val archivedPath = if (relative.substringBefore('/').equals("AstcInPack", true)) "PACK/$relative" else relative
                    candidates[archivedPath] = canonical to (size to canonical.lastModified())
                }
            }
        }
        if (candidates.isEmpty()) throw IOException("Tidak ditemukan file di folder Art, Audio, atau UI untuk dicadangkan.")

        var completedFiles = 0
        var completedBytes = 0L
        var lastProgressAt = 0L
        var lastProgressBytes = 0L
        ZipOutputStream(BufferedOutputStream(ParcelFileDescriptor.AutoCloseOutputStream(backupOutputFd))).use { zip ->
            zip.setLevel(Deflater.DEFAULT_COMPRESSION)
            try { callback.onProgress(0, candidates.size, 0L, expectedBytes) } catch (_: RemoteException) { }
            val buffer = ByteArray(64 * 1024)
            for ((relative, snapshot) in candidates) {
                val file = snapshot.first.canonicalFile
                val before = snapshot.second
                if (!file.isFile || file.length() != before.first || file.lastModified() != before.second) {
                    throw IOException("File berubah sebelum dicadangkan: $relative. Ulangi backup.")
                }
                zip.putNextEntry(ZipEntry(relative).apply { time = before.second.coerceAtLeast(0L) })
                FileInputStream(file).buffered().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        zip.write(buffer, 0, read)
                        completedBytes += read.toLong()
                        if (completedBytes > maxBytes) throw IOException("Ukuran backup melewati batas aman 2 GB.")
                        val now = SystemClock.elapsedRealtime()
                        if (completedBytes - lastProgressBytes >= 256L * 1024L || now - lastProgressAt >= 180L) {
                            try { callback.onProgress(completedFiles + 1, candidates.size, completedBytes, expectedBytes) } catch (_: RemoteException) { }
                            lastProgressAt = now
                            lastProgressBytes = completedBytes
                        }
                    }
                }
                zip.closeEntry()
                if (!file.isFile || file.length() != before.first || file.lastModified() != before.second) {
                    throw IOException("File berubah ketika backup berlangsung: $relative. Backup dibatalkan.")
                }
                completedFiles++
                try { callback.onProgress(completedFiles, candidates.size, completedBytes, expectedBytes) } catch (_: RemoteException) { }
            }
            zip.finish()
            zip.flush()
        }
        if (completedFiles != candidates.size || completedBytes != expectedBytes) {
            throw IOException("Backup belum lengkap: $completedFiles/${candidates.size} file.")
        }
        return JSONObject()
            .put("created", true)
            .put("files", completedFiles)
            .put("bytes", completedBytes)
            .put("verified", true)
            .put("entryPaths", JSONArray().apply { candidates.keys.forEach { put(it) } })
            .toString()
    }

    /**
     * Creates a ZIP containing only existing asset files that the selected source ZIP
     * would overwrite. Entry names are identical to the relative paths used by extract(),
     * so the archive can later be restored into the same assets root without path rewriting.
     * The ZIP bytes are streamed to the app process through a pipe, allowing the app to store
     * the archive inside its private files directory while this service runs as Shizuku shell.
     */
    @Synchronized
    override fun backupExisting(
        zipFd: ParcelFileDescriptor,
        destination: String,
        selectedCategories: String,
        backupOutputFd: ParcelFileDescriptor,
        callback: IExtractCallback
    ): String {
        return try {
            backupExistingInternal(zipFd, destination, selectedCategories, backupOutputFd, callback)
        } catch (error: Exception) {
            try { backupOutputFd.close() } catch (_: Exception) { }
            try { zipFd.close() } catch (_: Exception) { }
            throw IllegalStateException(error.message ?: "Backup asset lama gagal dibuat.", error)
        } finally {
            try { backupOutputFd.close() } catch (_: Exception) { }
            try { zipFd.close() } catch (_: Exception) { }
        }
    }

    private fun backupExistingInternal(
        zipFd: ParcelFileDescriptor,
        destination: String,
        selectedCategories: String,
        backupOutputFd: ParcelFileDescriptor,
        callback: IExtractCallback
    ): String {
        val selected = selectedSet(selectedCategories)
        if (selected.isEmpty()) throw IOException("Pilih minimal satu folder asset untuk backup.")
        val root = checkedAssetRoot(destination)
        if (!root.exists() || !root.isDirectory) throw IOException("Folder assets MLBB belum tersedia untuk backup.")

        // Preserve source ZIP order while de-duplicating repeated paths.
        val candidates = LinkedHashMap<String, File>()
        var archiveEntries = 0
        openZipArchive(zipFd).use { archive ->
            archive.forEachEntry { entry, input ->
                archiveEntries++
                if (archiveEntries > maxEntries) throw IOException("ZIP berisi terlalu banyak item untuk backup.")
                if (entry.isDirectory) return@forEachEntry
                val match = matchPath(entry.name, false) ?: return@forEachEntry
                if (match.category !in selected || match.relativeParts.isEmpty()) return@forEachEntry
                val target = canonicalOutput(root, match.relativeParts)
                if (target.exists()) {
                    if (!target.isFile) throw IOException("Backup dibatalkan: tujuan '${match.relativeParts.joinToString("/")}' bukan file biasa.")
                    val relative = (if (match.category == "PACK" || match.relativeParts.first().equals("AstcInPack", ignoreCase = true)) listOf("PACK") + match.relativeParts else match.relativeParts).joinToString("/")
                    if (SkinBackupArchive.livePath(relative) == null) throw IOException("Path backup tidak didukung: $relative")
                    if (!candidates.containsKey(relative)) candidates[relative] = target
                }
            }
        }

        if (candidates.isEmpty()) {
            // Closing the pipe is still required so the app-side reader can finish cleanly.
            try { backupOutputFd.close() } catch (_: Exception) { }
            return JSONObject()
                .put("created", false)
                .put("files", 0)
                .put("bytes", 0L)
                .put("verified", true)
                .put("message", "Tidak ada file lama yang akan ditimpa; backup tidak diperlukan.")
                .toString()
        }

        var expectedBytes = 0L
        val snapshots = LinkedHashMap<String, Pair<Long, Long>>()
        for ((relative, file) in candidates) {
            val canonical = file.canonicalFile
            val prefix = root.path + File.separator
            if (!canonical.path.startsWith(prefix)) throw IOException("Path backup keluar dari folder assets.")
            if (!canonical.isFile || !canonical.canRead()) throw IOException("File lama tidak dapat dibaca untuk backup: $relative")
            val length = canonical.length()
            expectedBytes += length
            if (expectedBytes > maxBytes) throw IOException("Ukuran backup melebihi batas aman 2 GB.")
            snapshots[relative] = length to canonical.lastModified()
        }

        var completedFiles = 0
        var completedBytes = 0L
        var lastProgressAt = 0L
        var lastProgressBytes = 0L
        val output = ZipOutputStream(BufferedOutputStream(ParcelFileDescriptor.AutoCloseOutputStream(backupOutputFd)))
        output.setLevel(Deflater.DEFAULT_COMPRESSION)
        output.use { zip ->
            try { callback.onProgress(0, candidates.size, 0L, expectedBytes) } catch (_: RemoteException) { }
            val buffer = ByteArray(64 * 1024)
            for ((relative, file) in candidates) {
                val before = snapshots[relative] ?: throw IOException("Metadata backup hilang: $relative")
                val current = file.canonicalFile
                if (!current.isFile || current.length() != before.first || current.lastModified() != before.second) {
                    throw IOException("File berubah saat backup berlangsung: $relative. Ulangi pemasangan.")
                }
                val entry = ZipEntry(relative).apply { time = before.second.coerceAtLeast(0L) }
                zip.putNextEntry(entry)
                FileInputStream(current).buffered().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        zip.write(buffer, 0, read)
                        completedBytes += read
                        if (completedBytes > maxBytes) throw IOException("Ukuran backup melewati batas 2 GB.")
                        val now = SystemClock.elapsedRealtime()
                        if (completedBytes - lastProgressBytes >= 256L * 1024L || now - lastProgressAt >= 180L) {
                            try { callback.onProgress(completedFiles + 1, candidates.size, completedBytes, expectedBytes) } catch (_: RemoteException) { }
                            lastProgressAt = now
                            lastProgressBytes = completedBytes
                        }
                    }
                }
                zip.closeEntry()
                val after = current.canonicalFile
                if (!after.isFile || after.length() != before.first || after.lastModified() != before.second) {
                    throw IOException("File berubah ketika sedang dicadangkan: $relative. Backup dibatalkan.")
                }
                completedFiles++
                try { callback.onFileEvent("BACKUP", SkinBackupArchive.livePath(relative) ?: relative) } catch (_: RemoteException) { }
                try { callback.onProgress(completedFiles, candidates.size, completedBytes, expectedBytes) } catch (_: RemoteException) { }
                lastProgressAt = SystemClock.elapsedRealtime()
                lastProgressBytes = completedBytes
            }
            zip.finish()
            zip.flush()
        }
        if (completedFiles != candidates.size || completedBytes != expectedBytes) {
            throw IOException("Backup belum lengkap: ${completedFiles}/${candidates.size} file.")
        }
        return JSONObject()
            .put("created", true)
            .put("files", completedFiles)
            .put("bytes", completedBytes)
            .put("verified", true)
            .put("entryPaths", JSONArray().apply { candidates.keys.forEach { put(it) } })
            .toString()
    }

    @Synchronized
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
        val root = checkedAssetRoot(destination)
        if (!root.exists() && !root.mkdirs()) throw IOException("Tidak bisa membuat folder assets.")
        if (!root.isDirectory) throw IOException("Tujuan assets bukan direktori.")

        var archiveEntries = 0
        val scannedPaths = LinkedHashMap<String, ZipIntegrity.Fingerprint>()
        var selectedFileCount = 0
        var totalBytes = 0L
        openZipArchive(countZipFd).use { archive ->
            archive.forEachEntry { entry, input ->
                archiveEntries++
                if (archiveEntries > maxEntries) throw IOException("ZIP berisi terlalu banyak item.")
                val match = matchPath(entry.name, entry.isDirectory)
                if (entry.isDirectory || match == null || match.category !in selected || match.relativeParts.isEmpty()) return@forEachEntry
                val path = canonicalOutput(root, match.relativeParts).path
                val key = path.lowercase(Locale.ROOT)
                if (scannedPaths.containsKey(key)) throw IOException("Duplicate asset path: $path")
                val fingerprint = ZipIntegrity.read(input, entry, maxBytes - totalBytes)
                scannedPaths[key] = fingerprint
                val size = fingerprint.size
                selectedFileCount++
                try { callback.onFileEvent("SCAN", match.relativeParts.joinToString("/")) } catch (_: RemoteException) { }
                totalBytes += size
                if (totalBytes > maxBytes) throw IOException("Ukuran asset ZIP melebihi batas 2 GB.")
            }
        }
        if (selectedFileCount == 0) throw IOException("Folder yang dipilih tidak berisi file yang bisa diekstrak.")

        var extracted = 0
        var skipped = 0
        var processed = 0
        var bytesProcessed = 0L
        var lastProgressAt = 0L
        var lastProgressBytes = 0L
        if (root.listFiles()?.any { it.name.startsWith(".ryuza-install-rollback-") || it.name.startsWith(".ryuza-restore-rollback-") } == true) {
            throw IOException("Unresolved installation rollback exists. Recover original assets before installing again.")
        }
        val rollbackRoot = File(root, ".ryuza-install-rollback-${System.nanoTime()}")
        val transaction = InstallRollback(rollbackRoot) { from, to -> Os.rename(from.absolutePath, to.absolutePath) }
        val writtenPaths = HashSet<String>()
        try {
        openZipArchive(extractZipFd).use { archive ->
            archive.forEachEntry { entry, input ->
                val match = matchPath(entry.name, entry.isDirectory)
                if (entry.isDirectory || match == null || match.category !in selected || match.relativeParts.isEmpty()) return@forEachEntry
                val outFile = canonicalOutput(root, match.relativeParts)
                val pathKey = outFile.path.lowercase(Locale.ROOT)
                val expected = scannedPaths[pathKey] ?: throw IOException("ZIP changed during installation: ${entry.name}")
                if (!writtenPaths.add(pathKey)) throw IOException("ZIP changed during installation: ${entry.name}")
                if (outFile.exists()) {
                    if (outFile.isDirectory) throw IOException("Konflik: tujuan file merupakan folder (${match.relativeParts.last()}).")
                    if (!overwriteExisting) {
                        val actual = ZipIntegrity.read(input, entry, maxBytes - bytesProcessed)
                        if (actual != expected) throw IOException("ZIP changed during installation: ${entry.name}")
                        bytesProcessed += actual.size
                        skipped++
                        processed++
                        try { callback.onFileEvent("SKIP", match.relativeParts.joinToString("/")) } catch (_: RemoteException) { }
                        try { callback.onProgress(processed, selectedFileCount, bytesProcessed, totalBytes) } catch (_: RemoteException) { }
                        return@forEachEntry
                    }
                }
                outFile.parentFile?.let { if (!it.exists() && !it.mkdirs()) throw IOException("Gagal membuat subfolder assets.") }
                val temporaryOutput = File(outFile.parentFile, ".${outFile.name}.ryuza-${System.nanoTime()}.part")
                try {
                    FileOutputStream(temporaryOutput).buffered().use { output ->
                        val actual = ZipIntegrity.read(input, entry, maxBytes - bytesProcessed) { buffer, read ->
                            bytesProcessed += read.toLong()
                            output.write(buffer, 0, read)
                            val now = SystemClock.elapsedRealtime()
                            if (bytesProcessed - lastProgressBytes >= 512L * 1024L || now - lastProgressAt >= 200L) {
                                try { callback.onProgress(processed + 1, selectedFileCount, bytesProcessed, totalBytes) } catch (_: RemoteException) { }
                                lastProgressAt = now
                                lastProgressBytes = bytesProcessed
                            }
                        }
                        if (actual != expected) throw IOException("ZIP changed during installation: ${entry.name}")
                    }
                    // Recheck a possible race before the atomic same-directory rename.
                    if (outFile.exists() && !overwriteExisting) {
                        temporaryOutput.delete()
                        skipped++
                        processed++
                        try { callback.onFileEvent("SKIP", match.relativeParts.joinToString("/")) } catch (_: RemoteException) { }
                        try { callback.onProgress(processed, selectedFileCount, bytesProcessed, totalBytes) } catch (_: RemoteException) { }
                        return@forEachEntry
                    }
                    transaction.replace(outFile, temporaryOutput, match.relativeParts.joinToString("/"))
                } catch (error: Exception) {
                    try { temporaryOutput.delete() } catch (_: Exception) { }
                    throw IOException("Gagal mengekstrak '${entry.name}' (metode ${entry.method}): ${error.message ?: error.javaClass.simpleName}", error)
                } finally {
                    try { if (temporaryOutput.exists()) temporaryOutput.delete() } catch (_: Exception) { }
                }
                extracted++
                processed++
                try { callback.onFileEvent("INSTALL", match.relativeParts.joinToString("/")) } catch (_: RemoteException) { }
                try { callback.onProgress(processed, selectedFileCount, bytesProcessed, totalBytes) } catch (_: RemoteException) { }
                lastProgressAt = SystemClock.elapsedRealtime()
                lastProgressBytes = bytesProcessed
            }
        }
        if (extracted == 0 && skipped == 0) throw IOException("Tidak ada file yang cocok dengan folder pilihan.")
        if (writtenPaths != scannedPaths.keys || bytesProcessed != totalBytes) throw IOException("ZIP changed during installation.")
        } catch (error: Exception) {
            try { transaction.rollback() } catch (rollbackError: Exception) {
                throw IOException("Installation failed; rollback incomplete. Recovery files: ${rollbackRoot.absolutePath}. ${rollbackError.message}", error)
            }
            throw IOException("Installation failed; changed files rolled back: ${error.message}", error)
        }
        transaction.finish()
        return "Selesai: $extracted file diekstrak, $skipped dilewati ke ${root.path}."
    }


    /**
     * Restores an app-created backup using exact relative paths (Art/, Audio/, UI/).
     * This deliberately does not use the general script ZIP matcher: backup archives
     * already contain paths relative to the assets root, and restoring them must not
     * depend on heuristics intended for third-party script ZIP layouts.
     *
     * All files are staged and CRC-verified before any live asset is changed. During
     * commit, existing files are moved to a rollback directory. If any replacement or
     * post-write verification fails, committed files are rolled back in reverse order.
     */
    @Synchronized
    override fun restoreBackup(
        backupZipFd: ParcelFileDescriptor,
        destination: String,
        callback: IExtractCallback
    ): String {
        var stageRoot: File? = null
        var rollbackRoot: File? = null
        var preserveRollbackRoot = false
        val committed = mutableListOf<Triple<File, File?, Boolean>>()
        try {
            val root = checkedAssetRoot(destination)
            if (!root.exists() && !root.mkdirs()) throw IOException("Folder assets tidak dapat dibuat untuk pemulihan.")
            if (!root.isDirectory || !root.canWrite()) throw IOException("Folder assets tidak dapat ditulis oleh layanan Shizuku.")

            val token = System.nanoTime().toString()
            stageRoot = File(root, ".ryuza-restore-stage-$token")
            rollbackRoot = File(root, ".ryuza-restore-rollback-$token")
            if (!stageRoot.mkdirs()) throw IOException("Folder staging pemulihan tidak dapat dibuat.")
            if (!rollbackRoot.mkdirs()) throw IOException("Folder rollback pemulihan tidak dapat dibuat.")

            data class StagedRestoreFile(
                val relativePath: String,
                val stagedFile: File,
                val size: Long,
                val crc: Long
            )

            val stagedFiles = mutableListOf<StagedRestoreFile>()
            val seen = HashSet<String>()
            var totalBytes = 0L
            var restorePathBudget = 0L
            var restoreEntries = 0
            var lastProgressAt = 0L
            var lastProgressBytes = 0L
            val buffer = ByteArray(64 * 1024)

            openZipArchive(backupZipFd).use { archive ->
                archive.forEachEntry { entry, input ->
                    if (++restoreEntries > maxEntries) throw IOException("Backup memiliki terlalu banyak item.")
                    if (entry.isDirectory) return@forEachEntry
                    if (stagedFiles.size >= maxEntries) throw IOException("Backup memiliki terlalu banyak file.")
                    val normalized = entry.name.replace('\\', '/')
                    if (normalized.startsWith("/") || normalized.contains('\\') ||
                        normalized.split('/').any { it.isBlank() || it == "." || it == ".." }) {
                        throw IOException("Path backup tidak aman: ${entry.name}")
                    }
                    val livePath = SkinBackupArchive.livePath(normalized)
                        ?: throw IOException("Path backup tidak didukung: ${entry.name}")
                    restorePathBudget += normalized.length.toLong() * 6 + 8
                    if (restorePathBudget > 63L * 1024 * 1024) throw IOException("Restore manifest exceeds safe size limit.")
                    val parts = normalized.split('/')
                    if (!seen.add(livePath.lowercase(Locale.ROOT))) {
                        throw IOException("Backup memiliki path tujuan duplikat: $normalized")
                    }

                    val stagedFile = canonicalOutput(stageRoot!!, parts)
                    stagedFile.parentFile?.let {
                        if (!it.exists() && !it.mkdirs()) throw IOException("Subfolder staging tidak dapat dibuat untuk $normalized")
                    }
                    val tempFile = File.createTempFile(".ryuza-stage-", ".part", stagedFile.parentFile)
                    val crc = java.util.zip.CRC32()
                    var fileBytes = 0L
                    FileOutputStream(tempFile).buffered().use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read == 0) continue
                            fileBytes += read.toLong()
                            totalBytes += read.toLong()
                            if (totalBytes > maxBytes) throw IOException("Ukuran backup melebihi batas aman 2 GB.")
                            output.write(buffer, 0, read)
                            crc.update(buffer, 0, read)
                            val now = SystemClock.elapsedRealtime()
                            if (totalBytes - lastProgressBytes >= 256L * 1024L || now - lastProgressAt >= 180L) {
                                try { callback.onProgress(stagedFiles.size + 1, -1, totalBytes, -1L) } catch (_: RemoteException) { }
                                lastProgressAt = now
                                lastProgressBytes = totalBytes
                            }
                        }
                    }
                    if (entry.size >= 0L && fileBytes != entry.size) {
                        throw IOException("Ukuran file backup tidak cocok: $normalized")
                    }
                    if (entry.crc >= 0L && crc.value != entry.crc) {
                        throw IOException("CRC file backup tidak cocok: $normalized")
                    }
                    if (!tempFile.renameTo(stagedFile)) throw IOException("Gagal menyiapkan file pemulihan: $normalized")
                    stagedFiles.add(StagedRestoreFile(normalized, stagedFile, fileBytes, crc.value))
                }
            }

            if (stagedFiles.isEmpty()) throw IOException("Backup tidak berisi file asset yang didukung.")
            val available = availableSpace(root)
            if (available <= 0L) throw IOException("Ruang penyimpanan tujuan tidak tersedia.")

            var restoredBytes = 0L
            try {
                stagedFiles.forEachIndexed { index, staged ->
                    val parts = (SkinBackupArchive.livePath(staged.relativePath)
                        ?: throw IOException("Path pemulihan tidak didukung: ${staged.relativePath}")).split('/')
                    val target = canonicalOutput(root, parts)
                    target.parentFile?.let {
                        if (!it.exists() && !it.mkdirs()) throw IOException("Subfolder tujuan tidak dapat dibuat: ${it.path}")
                    }
                    if (target.exists() && !target.isFile) {
                        throw IOException("Tujuan pemulihan bukan file biasa: ${staged.relativePath}")
                    }
                    val hadOriginal = target.exists()
                    val rollbackFile = if (hadOriginal) canonicalOutput(rollbackRoot!!, parts) else null
                    if (rollbackFile != null) {
                        rollbackFile.parentFile?.let {
                            if (!it.exists() && !it.mkdirs()) throw IOException("Folder rollback tidak dapat dibuat.")
                        }
                    }
                    if (hadOriginal) {
                        try {
                            android.system.Os.rename(target.absolutePath, rollbackFile!!.absolutePath)
                        } catch (moveOldError: Exception) {
                            // The original still exists at its live path, so it must not be
                            // registered for rollback or later cleanup must not delete it.
                            throw IOException("Tidak dapat mengamankan file lama ${staged.relativePath}: ${moveOldError.message}", moveOldError)
                        }
                    }
                    // Register after the original was safely moved, but before placing the
                    // staged file, so a failed install can restore the original immediately.
                    committed.add(Triple(target, rollbackFile, hadOriginal))
                    try {
                        android.system.Os.rename(staged.stagedFile.absolutePath, target.absolutePath)
                    } catch (moveError: Exception) {
                        // Leave the previous file in rollbackRoot. The outer transaction
                        // handler restores it together with every earlier committed path.
                        throw IOException("Gagal memulihkan file ${staged.relativePath}: ${moveError.message}", moveError)
                    }

                    val verifyCrc = java.util.zip.CRC32()
                    var verifySize = 0L
                    FileInputStream(target).buffered().use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read == 0) continue
                            verifyCrc.update(buffer, 0, read)
                            verifySize += read.toLong()
                        }
                    }
                    if (verifySize != staged.size || verifyCrc.value != staged.crc) {
                        throw IOException("Verifikasi setelah pemulihan gagal: ${staged.relativePath}")
                    }
                    restoredBytes += verifySize
                    try { callback.onProgress(index + 1, stagedFiles.size, restoredBytes, totalBytes) } catch (_: RemoteException) { }
                }
            } catch (commitError: Exception) {
                var rollbackFailure: String? = null
                committed.asReversed().forEach { (target, oldFile, hadOriginal) ->
                    try {
                        if (hadOriginal) {
                            if (oldFile == null || !oldFile.isFile) throw IOException("File rollback asli tidak ditemukan: ${target.name}")
                            target.parentFile?.let { if (!it.exists()) it.mkdirs() }
                            // Atomic replacement; do not delete the current file first.
                            android.system.Os.rename(oldFile.absolutePath, target.absolutePath)
                        } else if (target.exists() && !target.delete()) {
                            throw IOException("Tidak dapat menghapus file hasil pemulihan ${target.name}")
                        }
                    } catch (rollbackError: Exception) {
                        rollbackFailure = rollbackError.message ?: rollbackError.javaClass.simpleName
                    }
                }
                if (rollbackFailure != null) {
                    // Keep the remaining rollback files on disk. Deleting this directory
                    // would destroy the last local recovery copy for a failed rollback.
                    preserveRollbackRoot = true
                    throw IOException("Pemulihan gagal dan rollback belum tuntas: $rollbackFailure. File pengaman dipertahankan di ${rollbackRoot?.absolutePath}.", commitError)
                }
                throw IOException("Pemulihan gagal. Semua file yang sempat berubah sudah dikembalikan: ${commitError.message}", commitError)
            }

            return JSONObject()
                .put("restored", true)
                .put("restoredFiles", stagedFiles.size)
                .put("restoredBytes", restoredBytes)
                .put("verified", true)
                .put("paths", JSONArray().apply { stagedFiles.forEach { put(it.relativePath) } })
                .toString()
        } catch (error: Exception) {
            try { backupZipFd.close() } catch (_: Exception) { }
            throw IllegalStateException(error.message ?: "Pemulihan backup gagal.", error)
        } finally {
            try { stageRoot?.deleteRecursively() } catch (_: Exception) { }
            if (!preserveRollbackRoot) {
                try { rollbackRoot?.deleteRecursively() } catch (_: Exception) { }
            }
        }
    }

    @Synchronized
    override fun restoreBackupToFile(backupZipFd: ParcelFileDescriptor, destination: String, resultFd: ParcelFileDescriptor, callback: IExtractCallback) {
        try {
            writeManifestResult(resultFd, restoreBackup(backupZipFd, destination, callback))
        } finally {
            try { resultFd.close() } catch (_: Exception) { }
            try { backupZipFd.close() } catch (_: Exception) { }
        }
    }

    /**
     * Shizuku calls this reserved transaction when the UserService is removed or
     * replaced. The old empty implementation left the shell-side process alive,
     * which could make a later bind reuse a stale/unresponsive extractor.
     */
    override fun destroy() {
        serviceShuttingDown = true
        try {
            System.exit(0)
        } catch (_: Throwable) {
            android.os.Process.killProcess(android.os.Process.myPid())
        }
    }
}

package com.zipbuddy.extractor

import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipInputStream

/** Runs through Shizuku so the app can write into Android/data without SAF destination picking. */
class ExtractUserService : IExtractService.Stub() {
    override fun extract(zipFd: ParcelFileDescriptor, destination: String): String {
        val root = File(destination).canonicalFile
        if (!root.exists() && !root.mkdirs()) throw IOException("Tidak bisa membuat folder assets")
        if (!root.isDirectory) throw IOException("Tujuan assets bukan direktori")

        var extracted = 0
        var skipped = 0
        var totalBytes = 0L
        val maxTotalBytes = 2L * 1024L * 1024L * 1024L
        val maxEntries = 100_000
        var seenEntries = 0
        val markers = listOf("artuiaudioastcinpack", "artuiaudio")

        ZipInputStream(FileInputStream(zipFd.fileDescriptor).buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                seenEntries++
                if (seenEntries > maxEntries) throw IOException("ZIP berisi terlalu banyak item")

                val normalized = entry.name.replace('\\', '/')
                if (normalized.startsWith("/") || normalized.split('/').any { it == ".." }) {
                    throw IOException("Arsip memiliki jalur file tidak aman")
                }

                val parts = normalized.split('/').filter { it.isNotEmpty() }
                val markerIndex = parts.indexOfFirst { part ->
                    val key = part.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
                    markers.any { marker -> key.contains(marker) }
                }
                if (markerIndex < 0) {
                    skipped++
                    zip.closeEntry()
                    continue
                }

                // Remove the matched asset-pack directory from the output path so its
                // contents are placed directly inside the game's assets directory.
                val relativeParts = parts.drop(markerIndex + 1).toMutableList()
                if (relativeParts.isEmpty() && !entry.isDirectory) {
                    relativeParts.add(parts[markerIndex])
                }
                if (entry.isDirectory || relativeParts.isEmpty()) {
                    zip.closeEntry()
                    continue
                }

                val relativePath = relativeParts.joinToString("/")
                val outFile = File(root, relativePath).canonicalFile
                val rootPrefix = root.path + File.separator
                if (!outFile.path.startsWith(rootPrefix)) throw IOException("Jalur ZIP keluar dari folder assets")

                outFile.parentFile?.let {
                    if (!it.exists() && !it.mkdirs()) throw IOException("Gagal membuat subfolder assets")
                }
                FileOutputStream(outFile).buffered().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                        if (totalBytes > maxTotalBytes) throw IOException("Ukuran hasil ekstrak melebihi batas 2 GB")
                        output.write(buffer, 0, read)
                    }
                }
                extracted++
                zip.closeEntry()
            }
        }

        if (extracted == 0) {
            return "Tidak menemukan art_ui_audio_astcinpack atau art_ui_audio di dalam ZIP. Tidak ada file yang diekstrak."
        }
        return "Selesai! $extracted file asset berhasil diekstrak ke ${root.path}. Item lain dilewati: $skipped."
    }

    override fun destroy() {
        // Shizuku calls this when the user service is removed.
    }
}

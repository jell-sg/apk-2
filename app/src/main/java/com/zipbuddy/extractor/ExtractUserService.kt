package com.zipbuddy.extractor

import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipInputStream

/** Runs as Shizuku shell/root user so it can write to Android/data without SAF folder picking. */
class ExtractUserService : IExtractService.Stub() {
    override fun extract(zipFd: ParcelFileDescriptor, destination: String): String {
        val root = File(destination).canonicalFile
        if (!root.exists() && !root.mkdirs()) throw IOException("Tidak bisa membuat folder tujuan")
        if (!root.isDirectory) throw IOException("Folder tujuan bukan direktori")

        var count = 0
        var totalBytes = 0L
        val maxTotalBytes = 2L * 1024L * 1024L * 1024L
        ZipInputStream(FileInputStream(zipFd.fileDescriptor).buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                if (name.startsWith("/") || name.split('/').any { it == ".." }) {
                    throw IOException("Arsip memiliki jalur file tidak aman")
                }
                val outFile = File(root, name).canonicalFile
                val rootPath = root.path + File.separator
                if (outFile.path != root.path && !outFile.path.startsWith(rootPath)) {
                    throw IOException("Jalur ZIP keluar dari folder tujuan")
                }

                if (entry.isDirectory) {
                    if (!outFile.exists() && !outFile.mkdirs()) throw IOException("Gagal membuat folder: $name")
                } else {
                    outFile.parentFile?.let { if (!it.exists() && !it.mkdirs()) throw IOException("Gagal membuat folder") }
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
                    count++
                }
                zip.closeEntry()
            }
        }
        return "$count file berhasil diekstrak ke ${root.path}"
    }

    override fun destroy() {
        // Shizuku calls this when the user service is removed.
    }
}

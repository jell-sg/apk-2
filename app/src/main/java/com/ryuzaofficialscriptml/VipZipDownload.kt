package com.ryuzaofficialscriptml

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URI
import java.util.zip.ZipFile
import java.util.zip.CRC32

/** Downloads only HTTPS archives, including bounded HTTPS redirects. Never forwards Firebase credentials. */
internal object VipZipDownload {
    const val MAX_BYTES = 512L * 1024 * 1024
    private const val MAX_REDIRECTS = 5
    class Failure(val code: String, val status: Int = 0) : IOException(code)

    private fun checkedUrl(value: String): URL {
        val uri = try { URI(value) } catch (_: Exception) { throw Failure("VIP_LINK_INVALID") }
        if (!uri.scheme.equals("https", true) || uri.host.isNullOrBlank() || uri.rawUserInfo != null)
            throw Failure("VIP_LINK_INVALID")
        return try { uri.toURL() } catch (_: Exception) { throw Failure("VIP_LINK_INVALID") }
    }

    /** Check actual uncompressed bytes, not only the ZIP central directory. */
    fun verifyArchive(file: File) {
        try {
            ZipFile(file).use { zip ->
                if (zip.size() == 0) throw Failure("VIP_NOT_ZIP")
                if (zip.size() > 100_000) throw Failure("VIP_ZIP_TOO_MANY_ENTRIES")
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                var files = 0
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    if (Thread.currentThread().isInterrupted) throw InterruptedException()
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    files++
                    val crc = CRC32()
                    var size = 0L
                    zip.getInputStream(entry).use { input ->
                        while (true) {
                            if (Thread.currentThread().isInterrupted) throw InterruptedException()
                            val n = input.read(buffer)
                            if (n < 0) break
                            if (n == 0) continue
                            size += n; total += n
                            if (total > 2L * 1024 * 1024 * 1024) throw Failure("VIP_ZIP_EXPANDED_TOO_LARGE")
                            crc.update(buffer, 0, n)
                        }
                    }
                    if (entry.size != size || entry.crc != crc.value) throw Failure("VIP_ZIP_CORRUPT")
                }
                if (files == 0) throw Failure("VIP_NOT_ZIP")
            }
        } catch (e: Failure) { throw e }
        catch (e: IOException) { throw Failure("VIP_ZIP_CORRUPT") }
    }

    fun fetch(link: String, file: File, progress: (Long, Long) -> Unit = { _, _ -> },
              connect: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
              verifying: () -> Unit = {}) {
        var url = checkedUrl(link)
        val visited = hashSetOf<String>()
        val part = File(file.parentFile, file.name + ".part")
        var success = false
        try {
            for (hop in 0..MAX_REDIRECTS) {
                if (Thread.currentThread().isInterrupted) throw InterruptedException()
                if (!visited.add(url.toExternalForm().substringBefore('#'))) throw Failure("VIP_REDIRECT_LIMIT")
                val c = connect(url)
                try {
                    c.instanceFollowRedirects = false
                    c.requestMethod = "GET"
                    c.connectTimeout = 15000
                    c.readTimeout = 30000
                    c.useCaches = false
                    c.setRequestProperty("Accept", "application/zip, application/octet-stream, */*")
                    c.setRequestProperty("Accept-Encoding", "identity")
                    val status = c.responseCode
                    if (status in listOf(301, 302, 303, 307, 308)) {
                        if (hop == MAX_REDIRECTS) throw Failure("VIP_REDIRECT_LIMIT")
                        val location = c.getHeaderField("Location")?.takeIf { it.isNotBlank() }
                            ?: throw Failure("VIP_REDIRECT_INVALID")
                        val next = try { URL(url, location) } catch (_: Exception) { throw Failure("VIP_REDIRECT_INVALID") }
                        url = checkedUrl(next.toExternalForm())
                        continue
                    }
                    if (status != 200) throw Failure("VIP_HTTP", status)
                    val length = c.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                    if (length > MAX_BYTES) throw Failure("VIP_ZIP_TOO_LARGE")
                    c.inputStream.buffered().use { src ->
                        val prefix = ByteArray(4)
                        var offset = 0
                        while (offset < prefix.size) {
                            val n = src.read(prefix, offset, prefix.size - offset)
                            if (n < 0) break
                            if (n > 0) offset += n
                        }
                        // A normal nonempty ZIP begins with a local file header. Do not save HTML landing pages.
                        if (offset != 4 || !prefix.contentEquals(byteArrayOf(0x50, 0x4b, 0x03, 0x04)))
                            throw Failure("VIP_NOT_ZIP")
                        part.outputStream().buffered().use { out ->
                            out.write(prefix)
                            val buf = ByteArray(65536)
                            var total = 4L
                            var lastReport = 0L
                            progress(total, length)
                            while (true) {
                                if (Thread.currentThread().isInterrupted) throw InterruptedException()
                                val n = src.read(buf)
                                if (n < 0) break
                                total += n
                                if (total > MAX_BYTES) throw Failure("VIP_ZIP_TOO_LARGE")
                                out.write(buf, 0, n)
                                val now = System.nanoTime()
                                if (now - lastReport >= 250_000_000L) { progress(total, length); lastReport = now }
                            }
                            if (length >= 0 && total != length) throw Failure("VIP_DOWNLOAD_INCOMPLETE")
                            progress(total, length)
                        }
                    }
                    verifying()
                    verifyArchive(part)
                    if (!part.renameTo(file)) throw Failure("VIP_SAVE_FAILED")
                    success = true
                    return
                } finally { c.disconnect() }
            }
            throw Failure("VIP_REDIRECT_LIMIT")
        } finally { part.delete(); if (!success) file.delete() }
    }
}

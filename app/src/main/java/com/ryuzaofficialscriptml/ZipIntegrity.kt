package com.ryuzaofficialscriptml

import java.io.IOException
import java.io.InputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry

/** Read the actual bytes, rather than trusting ZIP central-directory size or CRC. */
internal object ZipIntegrity {
    data class Fingerprint(val size: Long, val crc: Long)
    fun read(input: InputStream, entry: ZipEntry, remaining: Long,
             onBytes: (ByteArray, Int) -> Unit = { _, _ -> }): Fingerprint {
        require(remaining >= 0L)
        if (entry.size > remaining) throw IOException("ZIP exceeds uncompressed size limit: ${entry.name}")
        val crc = CRC32()
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            if (n == 0) continue
            if (n.toLong() > remaining - total) throw IOException("ZIP exceeds uncompressed size limit: ${entry.name}")
            total += n
            crc.update(buffer, 0, n)
            onBytes(buffer, n)
        }
        if (entry.size >= 0L && entry.size != total) throw IOException("ZIP entry size mismatch: ${entry.name}")
        if (entry.crc >= 0L && entry.crc != crc.value) throw IOException("ZIP entry CRC mismatch: ${entry.name}")
        return Fingerprint(total, crc.value)
    }
}

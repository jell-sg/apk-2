package com.ryuzaofficialscriptml

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry

fun main() {
    val bytes = "original asset".toByteArray()
    val crc = CRC32().apply { update(bytes) }.value
    val entry = ZipEntry("UI/android/test.bytes").apply { size = bytes.size.toLong(); this.crc = crc }
    val out = ByteArrayOutputStream()
    val fp = ZipIntegrity.read(ByteArrayInputStream(bytes), entry, bytes.size.toLong()) { b,n -> out.write(b,0,n) }
    check(fp.size == bytes.size.toLong() && fp.crc == crc && out.toByteArray().contentEquals(bytes))
    val badCrc = ZipEntry(entry).apply { this.crc = crc xor 1 }
    check(runCatching { ZipIntegrity.read(ByteArrayInputStream(bytes), badCrc, 100) }.isFailure)
    val badSize = ZipEntry(entry).apply { size += 1 }
    check(runCatching { ZipIntegrity.read(ByteArrayInputStream(bytes), badSize, 100) }.isFailure)
    check(runCatching { ZipIntegrity.read(ByteArrayInputStream(bytes), entry, 1) }.isFailure)
    var written = 0
    check(runCatching { ZipIntegrity.read(ByteArrayInputStream(bytes), ZipEntry("unknown"), 1) { _,n -> written += n } }.isFailure)
    check(written == 0)
    val changed = bytes.copyOf().apply { this[0] = 42 }
    check(ZipIntegrity.read(ByteArrayInputStream(changed), ZipEntry("unknown"), 100) != fp)
    check(ZipIntegrity.read(ByteArrayInputStream(byteArrayOf()), ZipEntry("empty"), 0).size == 0L)
    println("PASS: valid bytes, CRC mismatch, size mismatch, declared limit, unknown-size limit before write, changed content, empty entry")
}

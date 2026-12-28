package com.ryuzaofficialscriptml
import java.io.*
import java.net.*
import java.util.zip.*

private class Fake(url: URL, val code: Int, val headers: Map<String,String>, val bytes: ByteArray): HttpURLConnection(url) {
    override fun connect() {}
    override fun disconnect() {}
    override fun usingProxy() = false
    override fun getResponseCode() = code
    override fun getHeaderField(name: String?) = headers[name]
    override fun getInputStream() = ByteArrayInputStream(bytes)
}
fun main() {
    val data = ByteArrayOutputStream().also { out -> ZipOutputStream(out).use { it.putNextEntry(ZipEntry("Art/example.bytes"));it.write(byteArrayOf(1,2,3));it.closeEntry() } }.toByteArray()
    val dir = java.nio.file.Files.createTempDirectory("vip-download-test").toFile()
    val out = File(dir,"test.zip")
    var calls=0
    fun response(u: URL, code: Int=200, headers: Map<String,String> = emptyMap(), bytes: ByteArray=data) = Fake(u,code,headers,bytes)
    fun testFail(expected: String, start: String="https://example.test/start", connect: (URL)->HttpURLConnection) {
        try { VipZipDownload.fetch(start,out,connect=connect); error("expected $expected") }
        catch(e: VipZipDownload.Failure) { check(e.code==expected) { "${e.code} != $expected" } }
        check(!out.exists() && !File(dir,"test.zip.part").exists())
    }
    try {
        VipZipDownload.fetch("https://example.test/start",out,connect={u-> calls++; if(calls==1) response(u,302,mapOf("Location" to "https://cdn.example.test/file.zip")) else {check(u.host=="cdn.example.test");response(u,headers=mapOf("Content-Length" to data.size.toString()))}})
        check(calls==2 && out.readBytes().contentEquals(data));out.delete()
        VipZipDownload.fetch("https://example.test/start",out,connect={u-> if(u.path=="/start")response(u,307,mapOf("Location" to "/file.zip")) else response(u)})
        check(out.readBytes().contentEquals(data));out.delete()
        testFail("VIP_NOT_ZIP"){u->response(u,bytes="<html>download page</html>".toByteArray())}
        testFail("VIP_HTTP"){u->response(u,403)}
        testFail("VIP_HTTP"){u->response(u,404)}
        testFail("VIP_LINK_INVALID"){u->response(u,302,mapOf("Location" to "http://example.test/file.zip"))}
        testFail("VIP_REDIRECT_LIMIT"){u->response(u,302,mapOf("Location" to "/start"))}
        testFail("VIP_REDIRECT_LIMIT"){u->response(u,302,mapOf("Location" to "/${u.path.length}x${u.path.substring(1)}"))}
        testFail("VIP_REDIRECT_INVALID"){u->response(u,302)}
        testFail("VIP_ZIP_TOO_LARGE"){u->response(u,headers=mapOf("Content-Length" to (VipZipDownload.MAX_BYTES+1).toString()))}
        testFail("VIP_DOWNLOAD_INCOMPLETE"){u->response(u,headers=mapOf("Content-Length" to (data.size+1).toString()))}
        testFail("VIP_ZIP_CORRUPT"){u->response(u,bytes=data.copyOf(10))}
        // Corrupt only the stored payload while keeping central directory and CRC metadata intact.
        val stored = ByteArrayOutputStream().also { buffer ->
            ZipOutputStream(buffer).use { zip ->
                val bytes = byteArrayOf(11, 22, 33, 44)
                val entry = ZipEntry("Art/stored.bytes").apply {
                    method = ZipEntry.STORED; size = bytes.size.toLong(); compressedSize = size
                    crc = CRC32().apply { update(bytes) }.value
                }
                zip.putNextEntry(entry); zip.write(bytes); zip.closeEntry()
            }
        }.toByteArray()
        val payloadStart = 30 + (stored[26].toInt() and 255) + ((stored[27].toInt() and 255) shl 8) +
            (stored[28].toInt() and 255) + ((stored[29].toInt() and 255) shl 8)
        val damaged = stored.copyOf().apply { this[payloadStart] = 99 }
        testFail("VIP_ZIP_CORRUPT") { u -> response(u, bytes = damaged) }
        VipZipDownload.fetch("https://example.test/stored", out, connect = { u -> response(u, bytes = stored) })
        check(out.readBytes().contentEquals(stored)); out.delete()
        val onlyDirectory = ByteArrayOutputStream().also { buffer -> ZipOutputStream(buffer).use { zip -> zip.putNextEntry(ZipEntry("Art/")); zip.closeEntry() } }.toByteArray()
        testFail("VIP_NOT_ZIP") { u -> response(u, bytes = onlyDirectory) }
        println("15 transport/ZIP cases passed (including CRC corruption and directory-only archive)")
    } finally {dir.deleteRecursively()}
}

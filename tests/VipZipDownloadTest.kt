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
        println("12 transport/ZIP cases passed")
    } finally {dir.deleteRecursively()}
}

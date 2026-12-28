package com.ryuzaofficialscriptml

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import java.nio.file.Files

private fun zip(file: File, entries: Map<String, String>) {
    ZipOutputStream(file.outputStream()).use { out ->
        entries.forEach { (path, data) -> out.putNextEntry(ZipEntry(path)); out.write(data.toByteArray()); out.closeEntry() }
    }
}
private fun read(file: File): Map<String, String> = ZipFile(file).use { archive ->
    archive.entries().asSequence().associate { it.name to archive.getInputStream(it).bufferedReader().use { r -> r.readText() } }
}
fun main() {
    val dir = Files.createTempDirectory("ryuza-backup-test").toFile()
    try {
        val first = File(dir,"first.zip"); val next = File(dir,"next.zip"); val output = File(dir,"merged.zip")
        zip(first, linkedMapOf("Art/hero/a.bin" to "original", "UI/icon.bin" to "old-ui"))
        zip(next, linkedMapOf("Art/hero/a.bin" to "modified", "Audio/hero/a.bin" to "original-audio"))
        SkinBackupArchive.mergeFirst(first,next,output)
        check(read(output) == mapOf("Art/hero/a.bin" to "original", "UI/icon.bin" to "old-ui", "Audio/hero/a.bin" to "original-audio"))
        check(read(first)["Art/hero/a.bin"] == "original")
        zip(next, mapOf("Art/hero/a.bin" to "modified again")); SkinBackupArchive.mergeFirst(first,next,output)
        check(read(output) == read(first))
        zip(next, mapOf("PACK/Art/hero/a.bin" to "modified", "PACK/root.bin" to "flat")); SkinBackupArchive.mergeFirst(first,next,output)
        check(read(output)["Art/hero/a.bin"] == "original" && read(output)["PACK/root.bin"] == "flat" && read(output).size == 3)
        check(SkinBackupArchive.livePath("PACK/root.bin") == "root.bin")
        check(SkinBackupArchive.livePath("Audio/hero/a.bin") == "Audio/hero/a.bin")
        for (path in listOf("../bad", "Art/../bad", "/UI/x", "UI/./x", "PACK/", "PACK/.ryuza-install-stage-1/x", "UI\\bad", "Unknown/x")) check(SkinBackupArchive.livePath(path) == null)
        zip(next, mapOf("Art/HERO/a.bin" to "collision")); check(runCatching { SkinBackupArchive.mergeFirst(first,next,output) }.isFailure); check(!output.exists())
        zip(next, mapOf("Art/../bad" to "invalid")); check(runCatching { SkinBackupArchive.mergeFirst(first,next,output) }.isFailure); check(!output.exists())
        zip(next, linkedMapOf("Art/new.bin" to "new", "PACK/Art/new.bin" to "duplicate"))
        check(runCatching { SkinBackupArchive.mergeFirst(first,next,output) }.isFailure); check(!output.exists())
        zip(next, mapOf("PACK/AstcInPack/UI/android/icon.bin" to "original icon")); SkinBackupArchive.mergeFirst(first,next,output)
        check(SkinBackupArchive.livePath("PACK/AstcInPack/UI/android/icon.bin") == "AstcInPack/UI/android/icon.bin")
        check(read(output)["PACK/AstcInPack/UI/android/icon.bin"] == "original icon")
        println("PASS: original preserved, new paths merged, repeated install, PACK mapping, invalid paths, case collisions, duplicate within one archive, AstcInPack")
    } finally { dir.deleteRecursively() }
}

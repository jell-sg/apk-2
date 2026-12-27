package com.ryuzaofficialscriptml
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
fun main() {
    val dir=Files.createTempDirectory("rollback-test").toFile()
    try {
        val target=File(dir,"old").apply { writeText("original") }
        val added=File(dir,"new")
        val rollback=File(dir,"rollback")
        val tx=InstallRollback(rollback) { from,to -> Files.move(from.toPath(),to.toPath(),StandardCopyOption.REPLACE_EXISTING); Unit }
        tx.replace(target,File(dir,"stage1").apply{writeText("modified")},"Art/old")
        tx.replace(added,File(dir,"stage2").apply{writeText("added")},"Art/new")
        tx.rollback(); check(target.readText()=="original" && !added.exists() && !rollback.exists())
        val fail=InstallRollback(rollback) { from,to -> if(from.name=="bad") throw IOException("injected failure"); Files.move(from.toPath(),to.toPath(),StandardCopyOption.REPLACE_EXISTING); Unit }
        check(runCatching { fail.replace(target,File(dir,"bad").apply{writeText("bad")},"Art/old") }.isFailure)
        fail.rollback(); check(target.readText()=="original")
        val success=InstallRollback(rollback) { from,to -> Files.move(from.toPath(),to.toPath(),StandardCopyOption.REPLACE_EXISTING); Unit }
        success.replace(target,File(dir,"stage3").apply{writeText("success")},"Art/old"); success.finish(); check(target.readText()=="success" && !rollback.exists())
        println("Rollback: overwrite, new file, injected rename failure, commit PASS")
    } finally { dir.deleteRecursively() }
}

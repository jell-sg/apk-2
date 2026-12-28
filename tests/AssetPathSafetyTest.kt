package com.ryuzaofficialscriptml

import java.io.File
import java.nio.file.Files

fun main() {
    val temp = Files.createTempDirectory("ryuza-path-audit").toFile().canonicalFile
    try {
        val root = File(temp, "assets").apply { mkdir() }.canonicalFile
        val art = File(root, "UI").apply { mkdir() }
        val protected = File(root, ".ryuza-install-rollback-test").apply { mkdir() }
        val outside = File(temp, "outside").apply { mkdir() }
        check(AssetPathSafety.resolve(root, listOf("UI", "android", "icon.bin")) == File(root, "UI/android/icon.bin"))
        check(AssetPathSafety.resolve(root, listOf("AstcInPack", "UI", "android", "icon.bin")) != AssetPathSafety.resolve(root, listOf("UI", "android", "icon.bin")))
        for (parts in listOf(emptyList(),listOf("..","x"),listOf("UI","."),listOf(".ryuza-install-rollback-test","x"),listOf("UI/x"),listOf("UI\\x"),listOf("UI", "\u0000"))) {
            check(runCatching { AssetPathSafety.resolve(root, parts) }.isFailure)
        }
        Files.createSymbolicLink(File(root,"alias").toPath(),art.toPath())
        Files.createSymbolicLink(File(root,"recovery-alias").toPath(),protected.toPath())
        Files.createSymbolicLink(File(root,"escape").toPath(),outside.toPath())
        for (name in listOf("alias","recovery-alias","escape")) check(runCatching { AssetPathSafety.resolve(root, listOf(name,"x")) }.isFailure)
        println("PASS: normal paths, separate AstcInPack, 7 invalid inputs, 3 symlink aliases")
    } finally { temp.deleteRecursively() }
}

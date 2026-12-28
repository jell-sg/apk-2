package com.ryuzaofficialscriptml

import java.io.File
import java.io.IOException

/** In-process transaction; recovery copies survive a failed rollback. */
internal class InstallRollback(private val root: File, private val move: (File, File) -> Unit) {
    private data class Change(val target: File, val original: File?)
    private val changes = mutableListOf<Change>()
    init { if (!root.mkdir()) throw IOException("Cannot create installation rollback directory") }
    fun replace(target: File, staged: File, relative: String) {
        val original = if (target.exists()) {
            if (!target.isFile) throw IOException("Target is not a regular file: $relative")
            val saved = File(root, relative).canonicalFile
            if (!saved.path.startsWith(root.canonicalPath + File.separator)) throw IOException("Invalid rollback path")
            if (!saved.parentFile!!.isDirectory && !saved.parentFile!!.mkdirs()) throw IOException("Cannot create rollback directory")
            if (saved.exists()) throw IOException("Duplicate rollback path")
            move(target, saved)
            saved
        } else null
        changes.add(Change(target, original))
        move(staged, target)
    }
    fun rollback() {
        var failure: Exception? = null
        for (change in changes.asReversed()) {
            try {
                if (change.original != null) {
                    if (!change.original.isFile) throw IOException("Missing original: ${change.original}")
                    move(change.original, change.target)
                } else if (change.target.exists() && !change.target.delete()) throw IOException("Cannot remove ${change.target}")
            } catch (error: Exception) { failure = error }
        }
        if (failure != null) throw IOException("Rollback incomplete", failure)
        finish()
    }
    fun finish() { if (root.exists()) root.deleteRecursively() }
}

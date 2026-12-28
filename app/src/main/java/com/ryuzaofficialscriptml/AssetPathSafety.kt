package com.ryuzaofficialscriptml

import java.io.File
import java.io.IOException

/** Resolve a real path without allowing a ZIP entry to alias another file or recovery folder. */
internal object AssetPathSafety {
    fun resolve(root: File, relativeParts: List<String>): File {
        if (relativeParts.isEmpty() || relativeParts.any { part ->
            part.isBlank() || part == "." || part == ".." || part.startsWith(".ryuza-", ignoreCase = true) ||
                part.contains('/') || part.contains('\\') || part.contains('\u0000')
        }) throw IOException("Unsafe asset path: ${relativeParts.joinToString("/")}")
        val relativePath = relativeParts.joinToString("/")
        val requested = File(root, relativePath)
        val outFile = requested.canonicalFile
        if (outFile != requested.absoluteFile) throw IOException("Asset path alias is not supported: $relativePath")
        if (!outFile.path.startsWith(root.path + File.separator)) throw IOException("Asset path escapes destination")
        return outFile
    }
}

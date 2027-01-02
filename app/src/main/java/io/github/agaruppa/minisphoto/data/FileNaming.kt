package io.github.agaruppa.minisphoto.data

import java.io.File

/**
 * Restores always land on a fresh name so an existing file at the original
 * path can never be overwritten by a trash or vault copy.
 */
fun uniqueDestinationFile(
    dir: File,
    fileName: String,
    isDirectory: Boolean = false,
): File {
    val safeName = sanitizeDestinationFileName(fileName)
    val candidate = File(dir, safeName)
    if (!candidate.exists()) return candidate

    val lastDot = if (isDirectory) -1 else safeName.lastIndexOf('.')
    val base = if (lastDot > 0) safeName.substring(0, lastDot) else safeName
    val extension = if (lastDot > 0 && lastDot < safeName.lastIndex) safeName.substring(lastDot + 1) else ""
    var index = 1
    while (true) {
        val name = if (extension.isEmpty()) "$base ($index)" else "$base ($index).$extension"
        val next = File(dir, name)
        if (!next.exists()) return next
        index++
    }
}

private fun sanitizeDestinationFileName(raw: String): String {
    val cleaned = buildString(raw.length) {
        for (ch in raw) {
            append(if (ch.isISOControl() || ch == '/' || ch == '\\') '_' else ch)
        }
    }.trim()
    return when {
        cleaned.isBlank() || cleaned == "." || cleaned == ".." -> "media"
        cleaned.contains("..") -> cleaned.replace("..", "_").ifBlank { "media" }
        else -> cleaned
    }
}

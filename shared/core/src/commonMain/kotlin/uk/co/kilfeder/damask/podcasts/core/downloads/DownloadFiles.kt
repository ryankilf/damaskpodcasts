package uk.co.kilfeder.damask.podcasts.core.downloads

import okio.FileSystem
import okio.Path.Companion.toPath
import uk.co.kilfeder.damask.podcasts.core.model.EpisodeKey

private const val PART = ".part"
private const val MAX_NAME = 60
private const val MAX_EXTENSION = 5
private const val HEX = 16

/**
 * The downloads folder: one file per finished download, and a `.part` file for one on its way.
 * Names come from the episode's key, so the same episode always lands in the same file.
 */
class DownloadFiles(private val directory: String, private val fileSystem: FileSystem = FileSystem.SYSTEM) {

    /** Where [key]'s finished audio goes; [url]'s extension is kept so players can tell the format. */
    fun fileFor(key: EpisodeKey, url: String): String {
        val safe = "${key.showId.value}_${key.guid}".replace(Regex("[^A-Za-z0-9]+"), "_").take(MAX_NAME)
        val hash = "${key.showId.value}/${key.guid}".hashCode().toUInt().toString(HEX)
        val extension = url.substringBefore('?').substringAfterLast('/').substringAfterLast('.', "")
            .lowercase().takeIf { it.isNotEmpty() && it.length <= MAX_EXTENSION && it.all(Char::isLetterOrDigit) }
            ?: "audio"
        return "$directory/${safe}_$hash.$extension"
    }

    fun partFor(file: String): String = file + PART

    /** Makes a finished part file the download. */
    fun finish(part: String, file: String) {
        fileSystem.delete(file.toPath(), mustExist = false)
        fileSystem.atomicMove(part.toPath(), file.toPath())
    }

    fun delete(path: String) = fileSystem.delete(path.toPath(), mustExist = false)

    fun sizeOf(path: String): Long? = fileSystem.metadataOrNull(path.toPath())?.size

    /** Files in the folder that [keep] doesn't name: left by a crash, or by a deleted download. */
    fun strays(keep: Set<String>): List<String> {
        val dir = directory.toPath()
        if (fileSystem.metadataOrNull(dir)?.isDirectory != true) return emptyList()
        val kept = keep.map { it.toPath().normalized() }.toSet()
        return fileSystem.list(dir).filter { it.normalized() !in kept }.map { it.toString() }
    }
}

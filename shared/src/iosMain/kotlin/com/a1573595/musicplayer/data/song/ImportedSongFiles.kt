@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.a1573595.musicplayer.data.song

import com.a1573595.musicplayer.domain.song.Song
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.autoreleasepool
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import platform.AVFAudio.AVAudioFile
import platform.AVFoundation.AVMetadataCommonKeyArtist
import platform.AVFoundation.AVMetadataCommonKeyTitle
import platform.AVFoundation.AVMetadataItem
import platform.AVFoundation.AVMetadataKeySpaceCommon
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.commonMetadata
import platform.AVFoundation.metadataItemsFromArray
import platform.AVFoundation.playable
import platform.AVFoundation.stringValue
import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLAddedToDirectoryDateKey
import platform.Foundation.NSURLCreationDateKey
import platform.Foundation.NSURLResourceKey
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.precomposedStringWithCanonicalMapping
import platform.Foundation.timeIntervalSince1970

private const val IdPrefix = "file:"

/** Shorter audio is not listed: it cannot be told apart from what a damaged file still plays. */
internal const val MinPlayableSeconds = 1

internal data class DatedSong(val song: Song, val addedAt: Double)

internal data class ImportResult(val imported: Int, val failed: Int)

/** The songs in the app's Documents folder. A song's id is `file:` and its path in that folder. */
internal class ImportedSongFiles(private val folder: String = documentsFolder()) {
    private val fileManager = NSFileManager.defaultManager
    private val oneAtATime = Dispatchers.IO.limitedParallelism(1)

    fun songs(unknownArtist: String): List<DatedSong> =
        paths().mapNotNull { path -> autoreleasepool { datedSong(path, unknownArtist) } }.toList()

    fun urlOf(song: Song): NSURL? =
        if (song.id.startsWith(IdPrefix)) url(song.id.removePrefix(IdPrefix)) else null

    /**
     * Moves the songs into the folder, and deletes every copy that did not get there. A file that is there
     * already, under its own name or a numbered one, counts as imported.
     */
    suspend fun import(copies: List<NSURL>): ImportResult = withContext(oneAtATime) {
        val imported = copies.count { copy -> autoreleasepool { import(copy) } }
        ImportResult(imported, failed = copies.size - imported)
    }

    private fun import(copy: NSURL): Boolean = try {
        playableSeconds(copy) != null && (hasSameFile(copy) || fileManager.moveItemAtURL(copy, freeUrl(copy), null))
    } finally {
        fileManager.removeItemAtURL(copy, null)
    }

    private fun hasSameFile(copy: NSURL): Boolean {
        val (name, extension) = copy.nameAndExtension()
        val numberedName = Regex("${Regex.escape(name)}( \\d+)?${Regex.escape(extension)}")

        return paths().any {
            numberedName.matches(it.substringAfterLast('/').composed()) &&
                fileManager.contentsEqualAtPath("$folder/$it", copy.path!!)
        }
    }

    private fun freeUrl(copy: NSURL): NSURL {
        val (name, extension) = copy.nameAndExtension()
        val names = sequenceOf("$name$extension") + generateSequence(2) { it + 1 }.map { "$name $it$extension" }

        return url(names.first { !fileManager.fileExistsAtPath("$folder/$it") })
    }

    private fun paths(): Sequence<String> {
        val paths = fileManager.enumeratorAtPath(folder) ?: return emptySequence()

        return generateSequence { paths.nextObject() as? String }
            // The Files app moves deleted files to Documents/.Trash.
            .filterNot { ".Trash" in it.split('/') }
    }

    private fun url(path: String) = NSURL.fileURLWithPath("$folder/$path")

    private fun datedSong(path: String, unknownArtist: String): DatedSong? {
        val url = url(path)
        val seconds = playableSeconds(url) ?: return null
        val asset = AVURLAsset(url, null)

        val song = Song(
            id = IdPrefix + path,
            name = asset.commonText(AVMetadataCommonKeyTitle)
                ?: path.substringAfterLast('/').substringBeforeLast('.'),
            author = asset.commonText(AVMetadataCommonKeyArtist) ?: unknownArtist,
            duration = (seconds * 1000).toLong()
        )
        val addedAt = url.date(NSURLAddedToDirectoryDateKey) ?: url.date(NSURLCreationDateKey)
        return DatedSong(song, addedAt ?: 0.0)
    }
}

/**
 * Null when the system cannot play the file, or less than a second of it.
 *
 * AVURLAsset calls a damaged MP3 playable and guesses its length from its size. AVAudioFile counts the
 * audio that is really there.
 */
internal fun playableSeconds(url: NSURL): Double? {
    val file = try {
        AVAudioFile(url, null)
    } catch (_: NullPointerException) {
        // Kotlin turns a failed Objective-C initializer into this exception.
        return null
    }
    return (file.length / file.fileFormat.sampleRate).takeIf { it >= MinPlayableSeconds }
}

/** AVAudioFile is documented for files only, so an address in the music library is left to AVFoundation. */
internal fun canPlay(url: NSURL): Boolean =
    if (url.fileURL) playableSeconds(url) != null else AVURLAsset(url, null).playable

/** The extension keeps its dot, and is empty when there is none. */
private fun NSURL.nameAndExtension(): Pair<String, String> {
    val fileName = lastPathComponent!!.composed()
    val name = fileName.substringBeforeLast('.')
    return name to fileName.removePrefix(name)
}

/** An accent can be stored in one character or two. The file system treats both as the same name. */
private fun String.composed() = NSString.create(string = this).precomposedStringWithCanonicalMapping

private fun AVURLAsset.commonText(key: String?): String? =
    AVMetadataItem.metadataItemsFromArray(commonMetadata, key, AVMetadataKeySpaceCommon)
        .firstNotNullOfOrNull { (it as AVMetadataItem).stringValue?.takeIf(String::isNotBlank) }

private fun NSURL.date(key: NSURLResourceKey): Double? = memScoped {
    val date = alloc<ObjCObjectVar<Any?>>()
    getResourceValue(date.ptr, key, null)
    (date.value as? NSDate)?.timeIntervalSince1970
}

private fun documentsFolder(): String =
    NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).first() as String

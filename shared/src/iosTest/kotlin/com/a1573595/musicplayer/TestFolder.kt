@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.a1573595.musicplayer

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSDate
import platform.Foundation.NSFileCreationDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFilePosixPermissions
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.writeToFile
import kotlin.random.Random
import kotlin.test.assertTrue

/** A real folder for one test. Its songs are silent MP3 files made on the spot. */
class TestFolder {
    val path: String = NSTemporaryDirectory() + "MusicPlayer-" + NSUUID().UUIDString
    private val fileManager = NSFileManager.defaultManager

    init {
        createFolder("")
    }

    fun createFolder(relativePath: String) {
        assertTrue(fileManager.createDirectoryAtPath("$path/$relativePath", true, null, null))
    }

    fun addSong(
        relativePath: String,
        title: String? = null,
        artist: String? = null,
        seconds: Double = 2.0,
        createdAt: Double? = null
    ) {
        val frame = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0) + ByteArray(413)
        var bytes = id3Tag(title, artist)
        repeat((seconds * 44100 / 1152).toInt() + 1) { bytes += frame }
        write(relativePath, bytes)

        if (createdAt != null) {
            val attributes =
                mapOf<Any?, Any?>(NSFileCreationDate to NSDate.dateWithTimeIntervalSince1970(createdAt))
            assertTrue(fileManager.setAttributes(attributes, "$path/$relativePath", null))
        }
    }

    fun addNoise(relativePath: String, seed: Int = 1) =
        write(relativePath, Random(seed).nextBytes(20_000))

    fun files(): Set<String> = fileManager.contentsOfDirectoryAtPath(path, null).orEmpty().map { it as String }.toSet()

    fun setWritable(isWritable: Boolean) {
        val permissions = mapOf<Any?, Any?>(NSFilePosixPermissions to if (isWritable) 0x1ED else 0x16D)
        assertTrue(fileManager.setAttributes(permissions, path, null))
    }

    fun delete() {
        fileManager.removeItemAtPath(path, null)
    }

    private fun write(relativePath: String, bytes: ByteArray) {
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        assertTrue(data.writeToFile("$path/$relativePath", true))
    }

    private fun id3Tag(title: String?, artist: String?): ByteArray {
        val frames = id3Frame("TIT2", title) + id3Frame("TPE1", artist)
        if (frames.isEmpty()) return frames

        val size = ByteArray(4) { (frames.size shr (7 * (3 - it)) and 0x7F).toByte() }
        return "ID3".encodeToByteArray() + byteArrayOf(3, 0, 0) + size + frames
    }

    private fun id3Frame(id: String, text: String?): ByteArray {
        if (text == null) return byteArrayOf()

        val utf16 = text.flatMap { listOf(it.code.toByte(), (it.code shr 8).toByte()) }.toByteArray()
        val body = byteArrayOf(1, 0xFF.toByte(), 0xFE.toByte()) + utf16
        val size = ByteArray(4) { (body.size shr (8 * (3 - it))).toByte() }
        return id.encodeToByteArray() + size + byteArrayOf(0, 0) + body
    }
}

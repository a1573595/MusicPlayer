package com.a1573595.musicplayer

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

class TestAudioFile private constructor(
    private val context: Context,
    val uri: Uri,
    val title: String
) {
    fun delete() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.delete(uri, null, null)
        } else {
            InstrumentationRegistry.getInstrumentation().shell("content delete --uri $uri")
            File(context.getExternalFilesDir(null), "$title.wav").delete()
        }
    }

    companion object {
        fun insert(
            context: Context,
            title: String = "E2E Test Song",
            artist: String = "E2E Test Artist",
            durationSeconds: Int = 1,
            content: ByteArray = silentWav(durationSeconds)
        ): TestAudioFile {
            val displayName = "${title.replace(' ', '_')}_${System.currentTimeMillis()}.wav"
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                return insertWithShell(context, displayName, durationSeconds, content)
            }

            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Audio.Media.TITLE, title)
                put(MediaStore.Audio.Media.ARTIST, artist)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                put(MediaStore.Audio.Media.DURATION, durationSeconds * 1000L)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/MusicPlayerE2E")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val uri = checkNotNull(
                resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            ) {
                "Failed to insert E2E audio into MediaStore"
            }

            resolver.openOutputStream(uri)?.use { output ->
                output.write(content)
            } ?: error("Failed to open output stream for E2E audio")

            values.clear()
            values.put(MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)

            return TestAudioFile(
                context = context,
                uri = uri,
                title = resolver.queryTitle(uri) ?: title
            )
        }

        /** Before Android 10, adding to MediaStore takes a permission that the app does not have. */
        private fun insertWithShell(
            context: Context,
            displayName: String,
            durationSeconds: Int,
            content: ByteArray
        ): TestAudioFile {
            val media = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            val file = File(context.getExternalFilesDir(null), displayName).apply { writeBytes(content) }
            val title = file.nameWithoutExtension
            val values = listOf(
                "_data:s:${file.path}",
                "title:s:$title",
                "artist:s:E2E",
                "mime_type:s:audio/wav",
                "is_music:i:1",
                "duration:i:${durationSeconds * 1000}"
            )
            InstrumentationRegistry.getInstrumentation()
                .shell("content insert --uri $media " + values.joinToString(" ") { "--bind $it" })

            val id = context.contentResolver
                .query(media, arrayOf("_id"), "_data = ?", arrayOf(file.path), null)
                ?.use { if (it.moveToFirst()) it.getLong(0) else null }

            return TestAudioFile(
                context = context,
                uri = ContentUris.withAppendedId(media, checkNotNull(id) { "Failed to insert $title into MediaStore" }),
                title = title
            )
        }

        private fun android.content.ContentResolver.queryTitle(uri: Uri): String? {
            return query(uri, arrayOf(MediaStore.Audio.Media.TITLE), null, null, null)?.use {
                if (it.moveToFirst()) {
                    it.getString(it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE))
                } else {
                    null
                }
            }
        }

        private fun silentWav(durationSeconds: Int): ByteArray {
            val sampleRate = 8000
            val bitsPerSample = 16
            val channels = 1
            val dataSize = sampleRate * channels * bitsPerSample / 8 * durationSeconds
            val bytes = ByteArray(44 + dataSize)

            bytes.writeAscii(0, "RIFF")
            bytes.writeIntLE(4, 36 + dataSize)
            bytes.writeAscii(8, "WAVE")
            bytes.writeAscii(12, "fmt ")
            bytes.writeIntLE(16, 16)
            bytes.writeShortLE(20, 1)
            bytes.writeShortLE(22, channels)
            bytes.writeIntLE(24, sampleRate)
            bytes.writeIntLE(28, sampleRate * channels * bitsPerSample / 8)
            bytes.writeShortLE(32, channels * bitsPerSample / 8)
            bytes.writeShortLE(34, bitsPerSample)
            bytes.writeAscii(36, "data")
            bytes.writeIntLE(40, dataSize)

            return bytes
        }

        private fun ByteArray.writeAscii(offset: Int, value: String) {
            value.forEachIndexed { index, char ->
                this[offset + index] = char.code.toByte()
            }
        }

        private fun ByteArray.writeIntLE(offset: Int, value: Int) {
            this[offset] = value.toByte()
            this[offset + 1] = (value shr 8).toByte()
            this[offset + 2] = (value shr 16).toByte()
            this[offset + 3] = (value shr 24).toByte()
        }

        private fun ByteArray.writeShortLE(offset: Int, value: Int) {
            this[offset] = value.toByte()
            this[offset + 1] = (value shr 8).toByte()
        }
    }
}

package com.sohail.motorolamusic

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

data class LyricLine(
    val timestampMs: Long?,
    val text: String,
)

enum class LyricsSource(val label: String) {
    SAVED_CUSTOM("CUSTOM LYRICS"),
    LOCAL_FILE("LOCAL .LRC"),
    EMBEDDED_TAG("EMBEDDED TAG"),
    NONE("NO LYRICS"),
}

data class LyricsData(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val rawText: String,
    val source: LyricsSource,
)

object LrcParser {

    private val timestampRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetRegex = Regex("""^\[offset:([+-]?\d+)]$""", RegexOption.IGNORE_CASE)
    private val metadataTagRegex = Regex(
        """^\[(ti|ar|al|au|by|length|re|ve|tool|id):.*]$""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(
        rawText: String,
        source: LyricsSource,
    ): LyricsData {
        val normalized = rawText.replace("\r\n", "\n").replace('\r', '\n').trim()
        if (normalized.isBlank()) {
            return LyricsData(
                lines = emptyList(),
                isSynced = false,
                rawText = "",
                source = LyricsSource.NONE,
            )
        }

        var offsetMs = 0L
        val timedLines = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<LyricLine>()

        for (rawLine in normalized.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue

            val offsetMatch = offsetRegex.matchEntire(trimmed)
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }

            if (metadataTagRegex.matches(trimmed)) {
                continue
            }

            val matches = timestampRegex.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val content = timestampRegex.replace(trimmed, "").trim()
                if (content.isNotEmpty()) {
                    for (match in matches) {
                        val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                        val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                        val fractionRaw = match.groupValues[3]
                        val fractionMs = when (fractionRaw.length) {
                            0 -> 0L
                            1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100L
                            2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10L
                            else -> fractionRaw.take(3).toLongOrNull() ?: 0L
                        }
                        val timestamp = (minutes * 60_000L + seconds * 1_000L + fractionMs - offsetMs)
                            .coerceAtLeast(0L)
                        timedLines.add(LyricLine(timestampMs = timestamp, text = content))
                    }
                }
            } else {
                plainLines.add(LyricLine(timestampMs = null, text = trimmed))
            }
        }

        return if (timedLines.isNotEmpty()) {
            timedLines.sortBy { it.timestampMs ?: 0L }
            LyricsData(
                lines = timedLines,
                isSynced = true,
                rawText = normalized,
                source = source,
            )
        } else if (plainLines.isNotEmpty()) {
            LyricsData(
                lines = plainLines,
                isSynced = false,
                rawText = normalized,
                source = source,
            )
        } else {
            LyricsData(
                lines = emptyList(),
                isSynced = false,
                rawText = "",
                source = LyricsSource.NONE,
            )
        }
    }

    fun findActiveLineIndex(
        lines: List<LyricLine>,
        positionMs: Long,
    ): Int {
        if (lines.isEmpty()) return -1
        val target = positionMs + 150L
        var active = -1
        for (i in lines.indices) {
            val ts = lines[i].timestampMs ?: continue
            if (ts <= target) {
                active = i
            } else {
                break
            }
        }
        return active
    }
}

object AudioLyricsExtractor {

    private const val MAX_TAG_READ_BYTES = 2 * 1024 * 1024

    fun extractFromStream(inputStream: InputStream): String? {
        val header = ByteArray(16)
        val headerRead = readFully(inputStream, header, 0, header.size)
        if (headerRead < 10) return null

        // 1. ID3v2 tag (MP3 / tagged WAV / AIFF)
        if (header[0] == 'I'.code.toByte() &&
            header[1] == 'D'.code.toByte() &&
            header[2] == '3'.code.toByte()
        ) {
            val majorVersion = header[3].toInt() and 0xFF
            val flags = header[5].toInt() and 0xFF
            val tagSize = readSynchsafeInt(header, 6).coerceIn(0, MAX_TAG_READ_BYTES)
            if (tagSize <= 0) return null

            val payload = ByteArray(tagSize)
            val bufferedFromHeader = (headerRead - 10).coerceAtLeast(0)
            if (bufferedFromHeader > 0) {
                System.arraycopy(header, 10, payload, 0, minOf(bufferedFromHeader, tagSize))
            }
            val remaining = tagSize - bufferedFromHeader
            val extraRead = if (remaining > 0) {
                readFully(inputStream, payload, bufferedFromHeader, remaining)
            } else {
                0
            }
            val totalSize = bufferedFromHeader + extraRead
            return parseId3v2Lyrics(payload, totalSize, majorVersion, flags)
        }

        // 2. FLAC Vorbis comment
        if (header[0] == 'f'.code.toByte() &&
            header[1] == 'L'.code.toByte() &&
            header[2] == 'a'.code.toByte() &&
            header[3] == 'C'.code.toByte()
        ) {
            val rest = readUpTo(inputStream, 512 * 1024)
            val combined = ByteArray(headerRead + rest.size)
            System.arraycopy(header, 0, combined, 0, headerRead)
            System.arraycopy(rest, 0, combined, headerRead, rest.size)
            return parseFlacLyrics(combined)
        }

        // 3. OGG Vorbis comment
        if (header[0] == 'O'.code.toByte() &&
            header[1] == 'g'.code.toByte() &&
            header[2] == 'g'.code.toByte() &&
            header[3] == 'S'.code.toByte()
        ) {
            val rest = readUpTo(inputStream, 128 * 1024)
            val combined = ByteArray(headerRead + rest.size)
            System.arraycopy(header, 0, combined, 0, headerRead)
            System.arraycopy(rest, 0, combined, headerRead, rest.size)
            return parseVorbisCommentStrings(combined)
        }

        // 4. MP4 / M4A container (ftyp)
        if (header[4] == 'f'.code.toByte() &&
            header[5] == 't'.code.toByte() &&
            header[6] == 'y'.code.toByte() &&
            header[7] == 'p'.code.toByte()
        ) {
            val rest = readUpTo(inputStream, MAX_TAG_READ_BYTES)
            val combined = ByteArray(headerRead + rest.size)
            System.arraycopy(header, 0, combined, 0, headerRead)
            System.arraycopy(rest, 0, combined, headerRead, rest.size)
            return parseMp4Lyrics(combined)
        }

        return null
    }

    internal fun parseId3v2Lyrics(
        data: ByteArray,
        length: Int,
        majorVersion: Int,
        flags: Int,
    ): String? {
        if (majorVersion < 3 || length <= 10) return null

        var pos = 0
        // Skip ID3v2.3/2.4 extended header if present
        if ((flags and 0x40) != 0) {
            val extSize = if (majorVersion >= 4) {
                readSynchsafeInt(data, 0)
            } else {
                readInt32BE(data, 0) + 4
            }
            if (extSize > 0 && extSize < length) {
                pos = extSize
            }
        }

        var fallbackUnsynced: String? = null
        var fallbackTxxx: String? = null

        while (pos + 10 <= length) {
            if (data[pos] == 0.toByte()) break
            val frameId = String(data, pos, 4, StandardCharsets.ISO_8859_1)
            val frameSize = if (majorVersion >= 4) {
                readSynchsafeInt(data, pos + 4)
            } else {
                readInt32BE(data, pos + 4)
            }
            pos += 10
            if (frameSize <= 0 || pos + frameSize > length) break

            when (frameId) {
                "SYLT" -> {
                    val synced = decodeSyltFrame(data, pos, frameSize)
                    if (!synced.isNullOrBlank()) return synced
                }

                "USLT" -> {
                    if (fallbackUnsynced == null) {
                        fallbackUnsynced = decodeUsltFrame(data, pos, frameSize)
                    }
                }

                "TXXX" -> {
                    if (fallbackTxxx == null) {
                        fallbackTxxx = decodeTxxxLyricsFrame(data, pos, frameSize)
                    }
                }
            }
            pos += frameSize
        }

        return fallbackUnsynced ?: fallbackTxxx
    }

    private fun decodeUsltFrame(
        data: ByteArray,
        start: Int,
        size: Int,
    ): String? {
        if (size < 5) return null
        val encoding = data[start].toInt() and 0xFF
        val charset = id3Charset(encoding)
        val isUtf16 = encoding == 1 || encoding == 2
        val afterLang = start + 4 // skip encoding(1) + language(3)
        val end = start + size
        val textStart = skipNullTerminated(data, afterLang, end, isUtf16)
        if (textStart >= end) return null
        return String(data, textStart, end - textStart, charset)
            .trim('\u0000', ' ', '\n', '\r')
            .takeIf { it.isNotBlank() }
    }

    private fun decodeSyltFrame(
        data: ByteArray,
        start: Int,
        size: Int,
    ): String? {
        if (size < 7) return null
        val encoding = data[start].toInt() and 0xFF
        val charset = id3Charset(encoding)
        val isUtf16 = encoding == 1 || encoding == 2
        val timestampFormat = data[start + 4].toInt() and 0xFF
        // Only millisecond timestamps (format == 2) map reliably to LRC.
        if (timestampFormat != 2) return null

        val end = start + size
        var cursor = skipNullTerminated(data, start + 6, end, isUtf16)
        if (cursor >= end) return null

        val builder = StringBuilder()
        while (cursor < end) {
            val textEnd = findStringEnd(data, cursor, end, isUtf16)
            val lineText = String(data, cursor, textEnd - cursor, charset)
                .replace("\u0000", "")
                .trim()
            val afterNull = textEnd + if (isUtf16) 2 else 1
            if (afterNull + 4 > end) break
            val ms = readUInt32BE(data, afterNull)
            cursor = afterNull + 4

            if (lineText.isNotEmpty()) {
                val mins = ms / 60_000L
                val secs = (ms % 60_000L) / 1_000L
                val hundredths = (ms % 1_000L) / 10L
                builder.append("[%02d:%02d.%02d]%s\n".format(mins, secs, hundredths, lineText))
            }
        }
        return builder.toString().trim().takeIf { it.isNotEmpty() }
    }

    private fun decodeTxxxLyricsFrame(
        data: ByteArray,
        start: Int,
        size: Int,
    ): String? {
        if (size < 3) return null
        val encoding = data[start].toInt() and 0xFF
        val charset = id3Charset(encoding)
        val isUtf16 = encoding == 1 || encoding == 2
        val end = start + size
        val descEnd = findStringEnd(data, start + 1, end, isUtf16)
        val desc = String(data, start + 1, descEnd - (start + 1), charset)
            .replace("\u0000", "")
            .trim()
        if (!desc.equals("LYRICS", ignoreCase = true) &&
            !desc.equals("UNSYNCEDLYRICS", ignoreCase = true) &&
            !desc.equals("SYNCEDLYRICS", ignoreCase = true)
        ) {
            return null
        }
        val valueStart = descEnd + if (isUtf16) 2 else 1
        if (valueStart >= end) return null
        return String(data, valueStart, end - valueStart, charset)
            .trim('\u0000', ' ', '\n', '\r')
            .takeIf { it.isNotBlank() }
    }

    private fun parseFlacLyrics(data: ByteArray): String? {
        var pos = 4
        while (pos + 4 <= data.size) {
            val headerByte = data[pos].toInt() and 0xFF
            val isLast = (headerByte and 0x80) != 0
            val blockType = headerByte and 0x7F
            val blockSize = ((data[pos + 1].toInt() and 0xFF) shl 16) or
                ((data[pos + 2].toInt() and 0xFF) shl 8) or
                (data[pos + 3].toInt() and 0xFF)
            pos += 4
            if (pos + blockSize > data.size) break
            if (blockType == 4) {
                return parseVorbisCommentBlock(data, pos, pos + blockSize)
            }
            pos += blockSize
            if (isLast) break
        }
        return null
    }

    private fun parseVorbisCommentBlock(
        data: ByteArray,
        start: Int,
        end: Int,
    ): String? {
        var pos = start
        if (pos + 4 > end) return null
        val vendorLen = readInt32LE(data, pos)
        pos += 4
        if (vendorLen < 0 || pos + vendorLen + 4 > end) return null
        pos += vendorLen
        val count = readInt32LE(data, pos).coerceAtMost(512)
        pos += 4
        var commentIndex = 0
        while (commentIndex < count) {
            if (pos + 4 > end) break
            val len = readInt32LE(data, pos)
            pos += 4
            if (len < 0 || pos + len > end) break
            val entry = String(data, pos, len, StandardCharsets.UTF_8)
            pos += len
            commentIndex++
            val eqIdx = entry.indexOf('=')
            if (eqIdx > 0) {
                val key = entry.substring(0, eqIdx).trim()
                if (key.equals("LYRICS", ignoreCase = true) ||
                    key.equals("UNSYNCEDLYRICS", ignoreCase = true) ||
                    key.equals("SYNCEDLYRICS", ignoreCase = true)
                ) {
                    val value = entry.substring(eqIdx + 1).trim()
                    if (value.isNotBlank()) return value
                }
            }
        }
        return null
    }

    private fun parseVorbisCommentStrings(data: ByteArray): String? {
        val text = String(data, StandardCharsets.UTF_8)
        for (marker in listOf("LYRICS=", "lyrics=", "UNSYNCEDLYRICS=", "unsyncedlyrics=")) {
            val idx = text.indexOf(marker)
            if (idx >= 4) {
                val len = readInt32LE(data, idx - 4)
                if (len in (marker.length + 1)..256_000 && idx + len <= data.size) {
                    val entry = String(data, idx, len, StandardCharsets.UTF_8)
                    val value = entry.substringAfter('=').trim()
                    if (value.isNotBlank()) return value
                }
            }
        }
        return null
    }

    private fun parseMp4Lyrics(data: ByteArray): String? {
        val marker = byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte())
        var i = 4
        while (i + 16 < data.size) {
            if (data[i] == marker[0] &&
                data[i + 1] == marker[1] &&
                data[i + 2] == marker[2] &&
                data[i + 3] == marker[3]
            ) {
                val atomSize = readInt32BE(data, i - 4)
                val atomEnd = (i - 4 + atomSize).coerceAtMost(data.size)
                if (atomSize > 16 && i + 12 < atomEnd) {
                    // Check child "data" atom
                    val dataPos = i + 4
                    if (dataPos + 16 <= atomEnd &&
                        data[dataPos + 4] == 'd'.code.toByte() &&
                        data[dataPos + 5] == 'a'.code.toByte() &&
                        data[dataPos + 6] == 't'.code.toByte() &&
                        data[dataPos + 7] == 'a'.code.toByte()
                    ) {
                        val dataSize = readInt32BE(data, dataPos)
                        val valueStart = dataPos + 16
                        val valueEnd = (dataPos + dataSize).coerceAtMost(atomEnd)
                        if (valueStart < valueEnd) {
                            return String(data, valueStart, valueEnd - valueStart, StandardCharsets.UTF_8)
                                .trim()
                                .takeIf { it.isNotBlank() }
                        }
                    }
                }
            }
            i++
        }
        return null
    }

    private fun id3Charset(encoding: Int): Charset {
        return when (encoding) {
            1 -> StandardCharsets.UTF_16
            2 -> StandardCharsets.UTF_16BE
            3 -> StandardCharsets.UTF_8
            else -> StandardCharsets.ISO_8859_1
        }
    }

    private fun skipNullTerminated(
        data: ByteArray,
        start: Int,
        end: Int,
        isUtf16: Boolean,
    ): Int {
        val strEnd = findStringEnd(data, start, end, isUtf16)
        return (strEnd + if (isUtf16) 2 else 1).coerceAtMost(end)
    }

    private fun findStringEnd(
        data: ByteArray,
        start: Int,
        end: Int,
        isUtf16: Boolean,
    ): Int {
        var idx = start
        if (isUtf16) {
            while (idx + 1 < end) {
                if (data[idx] == 0.toByte() && data[idx + 1] == 0.toByte()) {
                    return idx
                }
                idx += 2
            }
            return end
        } else {
            while (idx < end) {
                if (data[idx] == 0.toByte()) return idx
                idx++
            }
            return end
        }
    }

    private fun readSynchsafeInt(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0x7F) shl 21) or
            ((data[offset + 1].toInt() and 0x7F) shl 14) or
            ((data[offset + 2].toInt() and 0x7F) shl 7) or
            (data[offset + 3].toInt() and 0x7F)
    }

    private fun readInt32BE(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
    }

    private fun readUInt32BE(data: ByteArray, offset: Int): Long {
        return readInt32BE(data, offset).toLong() and 0xFFFFFFFFL
    }

    private fun readInt32LE(data: ByteArray, offset: Int): Int {
        return (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8) or
            ((data[offset + 2].toInt() and 0xFF) shl 16) or
            ((data[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun readFully(
        stream: InputStream,
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        var total = 0
        while (total < length) {
            val read = stream.read(buffer, offset + total, length - total)
            if (read <= 0) break
            total += read
        }
        return total
    }

    private fun readUpTo(stream: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        var remaining = maxBytes
        while (remaining > 0) {
            val read = stream.read(chunk, 0, minOf(chunk.size, remaining))
            if (read <= 0) break
            out.write(chunk, 0, read)
            remaining -= read
        }
        return out.toByteArray()
    }
}

class LyricsRepository(private val context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(
        "motorola_music_lyrics",
        Context.MODE_PRIVATE,
    )

    fun hasCustomLyrics(trackId: Long): Boolean {
        if (trackId <= 0L) return false
        return !preferences.getString(keyFor(trackId), null).isNullOrBlank()
    }

    fun saveCustomLyrics(trackId: Long, rawText: String) {
        if (trackId <= 0L) return
        val cleaned = rawText.trim()
        preferences.edit {
            if (cleaned.isEmpty()) {
                remove(keyFor(trackId))
            } else {
                putString(keyFor(trackId), cleaned)
            }
        }
    }

    fun clearCustomLyrics(trackId: Long) {
        if (trackId <= 0L) return
        preferences.edit {
            remove(keyFor(trackId))
        }
    }

    suspend fun loadLyrics(
        trackId: Long,
        contentUri: Uri?,
    ): LyricsData = withContext(Dispatchers.IO) {
        // 1. User-saved or imported lyrics for this track
        if (trackId > 0L) {
            val saved = preferences.getString(keyFor(trackId), null)
            if (!saved.isNullOrBlank()) {
                val parsed = LrcParser.parse(saved, LyricsSource.SAVED_CUSTOM)
                if (parsed.lines.isNotEmpty()) return@withContext parsed
            }
        }

        // 2. Sidecar .lrc or .txt file next to the audio file
        if (contentUri != null) {
            val sidecarText = findSidecarLyrics(contentUri)
            if (!sidecarText.isNullOrBlank()) {
                val parsed = LrcParser.parse(sidecarText, LyricsSource.LOCAL_FILE)
                if (parsed.lines.isNotEmpty()) return@withContext parsed
            }

            // 3. Embedded audio tags (ID3v2 SYLT/USLT, FLAC/OGG Vorbis, M4A ©lyr)
            val embeddedText = try {
                context.contentResolver.openInputStream(contentUri)?.use { stream ->
                    AudioLyricsExtractor.extractFromStream(stream)
                }
            } catch (_: Exception) {
                null
            }
            if (!embeddedText.isNullOrBlank()) {
                val parsed = LrcParser.parse(embeddedText, LyricsSource.EMBEDDED_TAG)
                if (parsed.lines.isNotEmpty()) return@withContext parsed
            }
        }

        LyricsData(
            lines = emptyList(),
            isSynced = false,
            rawText = "",
            source = LyricsSource.NONE,
        )
    }

    private fun findSidecarLyrics(contentUri: Uri): String? {
        return try {
            @Suppress("DEPRECATION")
            val dataCol = MediaStore.Audio.Media.DATA
            val filePath = context.contentResolver.query(
                contentUri,
                arrayOf(dataCol),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(dataCol)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            } ?: return null

            val audioFile = File(filePath)
            val parent = audioFile.parentFile ?: return null
            val baseName = audioFile.nameWithoutExtension
            for (ext in listOf("lrc", "LRC", "txt")) {
                val candidate = File(parent, "$baseName.$ext")
                if (candidate.exists() && candidate.isFile && candidate.canRead()) {
                    val content = candidate.readText(StandardCharsets.UTF_8)
                    if (content.isNotBlank()) return content
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun keyFor(trackId: Long): String = "lyrics_$trackId"
}

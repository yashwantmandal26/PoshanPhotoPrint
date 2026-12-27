package com.poshan.photoprint

import java.io.*
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

internal fun File.digest256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buffer = ByteArray(65536)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

// PPP1 records contain an exact range from the installed APK or inline bytes (-1).
// Never unpack ZIP paths or execute patch instructions as code.
internal fun applyPatch(old: File, delta: File, target: File, size: Long) {
    require(size in 1..150_000_000L)
    val buffer = ByteArray(65536)
    RandomAccessFile(old, "r").use { source ->
        DataInputStream(GZIPInputStream(delta.inputStream().buffered()).buffered()).use { patch ->
            require(patch.readInt() == 0x50505031)
            target.outputStream().buffered().use { out ->
                var left = size
                var records = 0
                while (left > 0) {
                    require(++records <= 100_000)
                    val offset = patch.readInt()
                    var length = patch.readInt()
                    require(length > 0 && length <= left)
                    if (offset != -1) {
                        require(offset >= 0 && offset.toLong() + length <= source.length())
                        source.seek(offset.toLong())
                    }
                    left -= length
                    while (length > 0) {
                        val count = minOf(length, buffer.size)
                        if (offset == -1) patch.readFully(buffer, 0, count)
                        else source.readFully(buffer, 0, count)
                        out.write(buffer, 0, count)
                        length -= count
                    }
                }
                require(patch.read() == -1)
            }
        }
    }
}

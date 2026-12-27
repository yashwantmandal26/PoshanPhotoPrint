package com.poshan.photoprint

import java.io.DataOutputStream
import java.io.File
import java.util.zip.GZIPOutputStream
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class UpdateFilesTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun reconstructsAndBoundsChecks() {
        val old = folder.newFile().apply { writeText("abcdef") }
        val patch = folder.newFile()
        val target = folder.newFile()
        DataOutputStream(GZIPOutputStream(patch.outputStream())).use {
            it.writeInt(0x50505031)
            it.writeInt(2); it.writeInt(4)
            it.writeInt(-1); it.writeInt(2); it.writeBytes("XY")
            it.writeInt(0); it.writeInt(2)
        }
        applyPatch(old, patch, target, 8)
        assertEquals("cdefXYab", target.readText())
        assertThrows(IllegalArgumentException::class.java) { applyPatch(old, patch, target, 7) }
        old.writeText("abc")
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", old.digest256())
        assertThrows(IllegalArgumentException::class.java) { applyPatch(old, patch, target, 8) }
    }

    @Test fun releaseFixture() {
        val fixtures = File("build/patch-test")
        if (!fixtures.isDirectory) return
        val result = folder.newFile()
        val expected = File(fixtures, "new.apk")
        applyPatch(File(fixtures, "old.apk"), File(fixtures, "delta.ppp"), result, expected.length())
        assertEquals(expected.digest256(), result.digest256())
    }
}

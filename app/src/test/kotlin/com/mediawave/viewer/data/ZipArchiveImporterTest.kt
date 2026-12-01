package com.mediawave.viewer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipArchiveImporterTest {

    private fun buildZipBytes(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, bytes) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    @Test
    fun extractsMultiMemberArchiveAndBlocksZipSlip() {
        val tempRoot = File.createTempFile("zip_test_root", "").apply {
            delete()
            mkdirs()
        }
        val extractDir = File(tempRoot, "extracted")
        try {
            val zipBytes = buildZipBytes(
                mapOf(
                    "../escaped_evil.txt" to "should not exist".toByteArray(),
                    "__MACOSX/MemberA/._325263_0_20230430113234.txt" to "junk".toByteArray(),
                    "GroupA/MemberA/325263_0_20230430113234.txt" to "こんにちは%%%！".toByteArray(StandardCharsets.UTF_8),
                    "GroupA/MemberA/325264_3_20230430120000.mp4" to byteArrayOf(0, 1, 2, 3),
                    "GroupA/MemberB/400001_0_20230501010000.txt" to "おはよう".toByteArray(StandardCharsets.UTF_8)
                )
            )

            val ok = ZipArchiveImporter.extractZipSafely(ByteArrayInputStream(zipBytes), extractDir)
            assertTrue(ok)
            // Zip Slip target must NEVER be created outside extractDir
            assertFalse(File(tempRoot, "escaped_evil.txt").exists())

            val rooms = ZipArchiveImporter.scanExtractedDirectory(extractDir, "GroupA")
            assertEquals(2, rooms.size)

            val roomA = rooms.first { it.room.title == "MemberA" }
            assertEquals("GroupA", roomA.room.tagLabel)
            assertEquals(2, roomA.messages.size)
            assertTrue(roomA.messages[0] is TimelineMessage.TextBubble)
            // type=3 .mp4 must be classified as VoiceWaveformBubble, NOT VideoCardBubble
            assertTrue(roomA.messages[1] is TimelineMessage.VoiceWaveformBubble)
            assertEquals(1, roomA.audioItems.size)
            assertTrue(roomA.room.folderUri!!.startsWith(ZipArchiveImporter.ZIP_DIR_URI_PREFIX))
        } finally {
            tempRoot.deleteRecursively()
        }
    }
}

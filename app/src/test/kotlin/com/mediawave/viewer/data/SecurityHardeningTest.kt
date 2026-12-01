package com.mediawave.viewer.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class SecurityHardeningTest {

    @Test
    fun googleMediaUrlAllowlistAcceptsOnlyOfficialHttpsHosts() {
        assertTrue(GoogleDriveFolderImporter.isAllowedGoogleMediaUrl("https://www.googleapis.com/drive/v3/files/abc?alt=media"))
        assertTrue(GoogleDriveFolderImporter.isAllowedGoogleMediaUrl("https://lh3.googleusercontent.com/d/xyz=s220"))
        assertTrue(GoogleDriveFolderImporter.isAllowedGoogleMediaUrl("https://drive.google.com/uc?id=123"))

        // Reject cleartext HTTP, arbitrary hosts, spoofing suffixes, and non-HTTP schemes
        assertFalse(GoogleDriveFolderImporter.isAllowedGoogleMediaUrl("http://www.googleapis.com/drive/v3/files/abc"))
        assertFalse(GoogleDriveFolderImporter.isAllowedGoogleMediaUrl("https://evil.example.com/steal"))
        assertFalse(GoogleDriveFolderImporter.isAllowedGoogleMediaUrl("https://www.googleapis.com.evil.com/files"))
        assertFalse(GoogleDriveFolderImporter.isAllowedGoogleMediaUrl("https://evilgoogleusercontent.com/thumb"))
        assertFalse(GoogleDriveFolderImporter.isAllowedGoogleMediaUrl("file:///etc/passwd"))
        assertFalse(GoogleDriveFolderImporter.isAllowedGoogleMediaUrl(""))
    }

    @Test
    fun sanitizeExtensionBlocksPathTraversalAndSpecialChars() {
        assertEquals("mp4", GoogleDriveFolderImporter.sanitizeExtension("MP4"))
        assertEquals("sharedpref", GoogleDriveFolderImporter.sanitizeExtension("../../shared_prefs/secret"))
        assertEquals("bin", GoogleDriveFolderImporter.sanitizeExtension("../..///"))
        assertEquals("bin", GoogleDriveFolderImporter.sanitizeExtension(null))
        assertTrue(GoogleDriveFolderImporter.sanitizeExtension("a".repeat(50)).length <= 10)
    }

    @Test
    fun escapeDriveQueryLiteralEscapesBackslashBeforeSingleQuote() {
        assertEquals("""abc\\\'def""", GoogleDriveFolderImporter.escapeDriveQueryLiteral("""abc\'def"""))
        assertEquals("""test\'s folder""", GoogleDriveFolderImporter.escapeDriveQueryLiteral("test's folder"))
    }

    @Test
    fun readBytesBoundedEnforcesUpperLimit() {
        val small = byteArrayOf(1, 2, 3, 4)
        assertArrayEquals(small, GoogleDriveFolderImporter.readBytesBounded(ByteArrayInputStream(small), 4))

        val tooLarge = ByteArray(1025) { 7 }
        assertNull(GoogleDriveFolderImporter.readBytesBounded(ByteArrayInputStream(tooLarge), 1024))
    }
}

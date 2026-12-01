package com.mediawave.viewer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleDriveFolderImporterTest {

    @Test
    fun extractFolderIdFromInput_parsesFullUrlsAndRawIds() {
        assertEquals(
            "1AbCdEfGhIjKlMnOpQrStUvWxYz",
            GoogleDriveFolderImporter.extractFolderIdFromInput(
                "https://drive.google.com/drive/folders/1AbCdEfGhIjKlMnOpQrStUvWxYz?usp=sharing"
            )
        )
        assertEquals(
            "1AbCdEfGhIjKlMnOpQrStUvWxYz",
            GoogleDriveFolderImporter.extractFolderIdFromInput(
                "https://drive.google.com/drive/u/0/folders/1AbCdEfGhIjKlMnOpQrStUvWxYz"
            )
        )
        assertEquals(
            "1AbCdEfGhIjKlMnOpQrStUvWxYz",
            GoogleDriveFolderImporter.extractFolderIdFromInput(
                "https://drive.google.com/open?id=1AbCdEfGhIjKlMnOpQrStUvWxYz"
            )
        )
        assertEquals(
            "1AbCdEfGhIjKlMnOpQrStUvWxYz",
            GoogleDriveFolderImporter.extractFolderIdFromInput("  1AbCdEfGhIjKlMnOpQrStUvWxYz  ")
        )
    }

    @Test
    fun isGoogleDriveUri_recognizesDriveAndVideoDriveUris() {
        assertTrue(GoogleDriveFolderImporter.isGoogleDriveUri("gdrive://file/12345?ext=jpg"))
        assertTrue(GoogleDriveFolderImporter.isGoogleDriveUri("video#gdrive://file/12345?ext=mp4"))
        assertFalse(GoogleDriveFolderImporter.isGoogleDriveUri("content://com.android.externalstorage/doc"))
        assertFalse(GoogleDriveFolderImporter.isGoogleDriveUri("stitch/rooms_0.jpg"))
    }

    @Test
    fun parseRfc3339Millis_parsesValidTimestamps() {
        val millisWithMs = GoogleDriveFolderImporter.parseRfc3339Millis("2025-01-29T12:34:56.789Z")
        assertTrue(millisWithMs > 0L)

        val millisNoMs = GoogleDriveFolderImporter.parseRfc3339Millis("2025-01-29T12:34:56Z")
        assertTrue(millisNoMs > 0L)

        assertEquals(0L, GoogleDriveFolderImporter.parseRfc3339Millis(""))
    }

    @Test
    fun driveTextUri_buildsDetectsAndExtractsFileId() {
        val uri = GoogleDriveFolderImporter.buildDriveTextUri("1TextFileId_abc-123")
        assertEquals("gdrive://text/1TextFileId_abc-123", uri)
        assertTrue(GoogleDriveFolderImporter.isDriveTextUri(uri))
        assertEquals("1TextFileId_abc-123", GoogleDriveFolderImporter.extractDriveTextFileId(uri))
        assertFalse(GoogleDriveFolderImporter.isDriveTextUri("通常のテキストメッセージ"))
        assertEquals(null, GoogleDriveFolderImporter.extractDriveTextFileId("通常のテキストメッセージ"))
    }
}

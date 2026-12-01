package com.mediawave.viewer.ui.components

import com.mediawave.viewer.ui.theme.AppAccentColor
import org.junit.Assert.assertEquals
import org.junit.Test

class ArchiveUserNameFormatterTest {

    @Test
    fun replacesHalfWidthAndFullWidthPlaceholdersWithConfiguredName() {
        assertEquals(
            "おはよう！たろう、今日もよろしくねたろう！",
            formatArchiveUserNameText("おはよう！%%%、今日もよろしくね％％％！", "たろう")
        )
    }

    @Test
    fun trimsWhitespaceAroundUserName() {
        assertEquals(
            "ありがとう、さくら！",
            formatArchiveUserNameText("ありがとう、%%%！", "  さくら  ")
        )
    }

    @Test
    fun fallsBackToAnataWhenUserNameIsBlank() {
        assertEquals(
            "おつかれさま、あなた！あなたもゆっくり休んでね",
            formatArchiveUserNameText("おつかれさま、%%%！％％％もゆっくり休んでね", "   ")
        )
        assertEquals(
            "やっほー、あなた",
            formatArchiveUserNameText("やっほー、％％％", "")
        )
    }

    @Test
    fun leavesTextUntouchedWhenNoPlaceholderExists() {
        val original = "今日はライブだったよ！100%楽しかった！"
        assertEquals(original, formatArchiveUserNameText(original, "たろう"))
    }

    @Test
    fun lavenderAccentLabelIsPurple() {
        assertEquals("パープル", AppAccentColor.LAVENDER.label)
    }
}

package com.mediawave.viewer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconManagerTest {

    @Test
    fun all13IconsHaveUniqueIdsAndAliasClassNames() {
        assertEquals(13, AppIconChoice.entries.size)
        val ids = AppIconChoice.entries.map { it.id }.toSet()
        val aliases = AppIconChoice.entries.map { it.aliasClassName }.toSet()
        assertEquals(13, ids.size)
        assertEquals(13, aliases.size)
        assertEquals(1, AppIconChoice.byStyle(AppIconStyle.DEFAULT).size)
        assertEquals(6, AppIconChoice.byStyle(AppIconStyle.PASTEL).size)
        assertEquals(6, AppIconChoice.byStyle(AppIconStyle.CLEAN).size)
        assertTrue(AppIconChoice.entries.all { it.aliasClassName.startsWith("com.mediawave.viewer.Launcher") })
    }

    @Test
    fun fromIdFallsBackToDawnTrio() {
        assertEquals(AppIconChoice.DAWN_TRIO, AppIconChoice.fromId(null))
        assertEquals(AppIconChoice.DAWN_TRIO, AppIconChoice.fromId("unknown_id"))
        assertEquals(AppIconChoice.PASTEL_SAKURA, AppIconChoice.fromId("pastel_sakura"))
        assertEquals(AppIconChoice.CLEAN_SKY, AppIconChoice.fromId("clean_sky"))
    }
}

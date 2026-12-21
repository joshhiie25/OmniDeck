package org.omnideck.app

import org.junit.Assert.*
import org.junit.Test

class ArcadeTest {
    private val dat = """
        clrmamepro (
        	name "MAME - Consolidated ROM Sets"
        )

        game (
        	name "005"
        	year "1981"
        	rom ( name 005.zip size 29769 crc D123FE67 )
        )

        game (
        	name "1941: Counter Attack (World)"
        	year "1990"
        	rom ( name 1941.zip size 1419821 crc DE03FB24 )
        )
    """.trimIndent().lineSequence()

    @Test fun datMapsSetNamesToTitles() {
        val m = Arcade.parseDat(dat)
        assertEquals(2, m.size)
        assertEquals("005", m["005"])
        assertEquals("1941: Counter Attack (World)", m["1941"])
        assertNull(m["clrmamepro"])
    }

    @Test fun thumbnailNamesFollowLibretroRules() {
        assertEquals(listOf("1941 - Counter Attack (World)", "1941_ Counter Attack (World)"), Arcade.thumbNames("1941: Counter Attack (World)"))
        assertEquals(listOf("Kick_Ride"), Arcade.thumbNames("Kick/Ride"))
    }
}

package org.omnideck.app

import org.junit.Test
import org.junit.Assert.*

class MediaTest {
    @Test fun titles(){
        val index=TitleIndex("""name "Pilot Hero (Europe)"
name "Pilot Hero 2 (USA)"
name "Frog Story - Super Sky Race - Blue (Japan)"
name "Frog Story - Super Sky Race - Red (Japan)""" .lineSequence())
        assertEquals("Pilot Hero (Europe)",index.find("PilotHero 1 [GBA] Español"))
        assertEquals("Frog Story - Super Sky Race - Blue (Japan)",index.find("Frog Sky Race Blue v4 [NDS] Español"))
        assertNull(index.find("Pilot Hero 3"))
        assertNull(index.find("Frog Sky Race"))
    }
    @Test fun matchByContent(){
        val data=mutableMapOf<String,MutableMap<String,String>>()
        val ids=setOf("AABBCCDD")
        readCatalog("""game (
    name "Test (Europe)"
    region "Europe"
    rom ( name "Test.gbc" size 32768 crc aabbccdd )
)
game (
    name "Other"
    rom ( crc 12345678 )
)""".lineSequence(),ids,data)
        readCatalog("""game (
    genre "Puzzle"
    rom ( crc AABBCCDD )
)""".lineSequence(),ids,data)
        assertEquals(1,data.size)
        assertEquals("Test (Europe)",data["AABBCCDD"]?.get("name"))
        assertEquals("Puzzle",data["AABBCCDD"]?.get("genre"))
        assertEquals("Europe",data["AABBCCDD"]?.get("region"))
    }
}

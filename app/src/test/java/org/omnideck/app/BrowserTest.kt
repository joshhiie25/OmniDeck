package org.omnideck.app

import org.junit.Assert.*
import org.junit.Test

class BrowserTest {
    @Test fun libraryAndAvailability(){
        val cards=systemCards(mapOf("GB" to 1,"GBC" to 2,"NDS" to 2,"GBA" to 1),
            mapOf("NDS" to setOf("me.magnum.melondualds")),listOf("arm64-v8a")){"auto"}
        assertEquals(setOf("GB","NDS","GBA"),cards.take(3).map{it.id}.toSet())
        assertEquals(3,cards.single{it.id=="GB"}.games)
        assertEquals(1,cards.single{it.id=="SNES"}.downloads)
        assertEquals("WatermelonDS",cards.single{it.id=="NDS"}.active)
        assertEquals(1,cards.single{it.id=="NDS"}.downloads)
        assertEquals("GBA",cards.single{it.missing && it.games>0}.id)
    }
    @Test fun pendingAndAsk(){
        val cards=systemCards(emptyMap(),emptyMap(),listOf("armeabi-v7a")){if(it=="SNES")"com.explusalpha.Snes9x" else "ask"}
        assertEquals(2,cards.single{it.id=="SNES"}.downloads)
        assertEquals("Snes9x EX",cards.single{it.missing}.pending)
    }
}

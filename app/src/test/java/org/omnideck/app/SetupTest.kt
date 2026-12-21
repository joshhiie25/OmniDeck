package org.omnideck.app

import org.junit.Assert.*
import org.junit.Test

class SetupTest {
    @Test fun welcomeOnlyOnFirstOpening(){
        assertTrue(firstOpening(false,false,false))
        assertFalse(firstOpening(true,false,false))
        assertFalse(firstOpening(false,true,false))
        assertFalse(firstOpening(false,false,true))
        assertFalse(firstOpening(true,true,true))
    }
    @Test fun adaptiveProfile(){
        assertEquals(0,grade(2048,8,false,true))
        assertEquals(0,grade(8192,8,true,true))
        assertEquals(0,grade(8192,2,false,true))
        assertEquals(1,grade(3900,4,false,true))
        assertEquals(1,grade(8100,8,false,false))
        assertEquals(2,grade(15183,8,false,true))
    }
    @Test fun architectureAndSources(){
        assertFalse(compatible("com.explusalpha.Snes9x",listOf("arm64-v8a")))
        assertTrue(compatible("com.explusalpha.Snes9x",listOf("arm64-v8a","armeabi-v7a")))
        assertFalse(downloadable("org.mupen64plusae.v3.fzurita.pro"))
        assertFalse(downloadable("unknown"))
        for(system in listOf("NDS","SNES"))assertEquals(2,profiles.getValue(system).count{downloadable(it.id)})
        assertEquals("Snes9xEX.zip",releaseFile("com.explusalpha.Snes9x"))
        assertEquals("Snes9xEXPlus.zip",releaseFile("com.explusalpha.Snes9xPlus"))
    }
    @Test fun deferredSelection(){
        val choice="com.explusalpha.Snes9x"
        val first=setOf("com.explusalpha.Snes9xPlus")
        assertNull(resolveProfile("SNES",choice,first))
        assertEquals(choice,resolveProfile("SNES",choice,first+choice)?.id)
        assertEquals(first.single(),resolveProfile("SNES","auto",first+choice)?.id)
        assertNull(resolveProfile("SNES","ask",first+choice))
    }

    // El repositorio de fotos usa estos mismos nombres.
    @Test fun photoNamesMatchTheRepository(){
        assertEquals("ayn-thor",photoName("AYN Thor"))
        assertEquals("retroid-pocket-2-plus",photoName("Retroid Pocket 2+"))
    }
}

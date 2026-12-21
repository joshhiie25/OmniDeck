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

    @Test fun automaticDownloadsRequireGamesAndCompatibleMissingApps(){
        val abis=listOf("arm64-v8a")
        val installed=mapOf("NDS" to setOf("me.magnum.melonds"))
        val choices=mapOf("MD" to "ask","SNES" to "com.explusalpha.Snes9x")
        val plan=emulatorPlan(setOf("GBA","PSP","NDS","MD","SNES","PS1","WIIU"),
            {choices[it] ?: "auto"},{installed[it].orEmpty()},abis,29).toMap()
        assertEquals(mapOf("GBA" to "com.explusalpha.GbaEmu","PSP" to "org.ppsspp.ppsspp","PS1" to duckStationId),
            plan.mapValues{it.value.id})
        assertTrue(emulatorPlan(emptySet(),{"auto"},{emptySet()},abis,36).isEmpty())
    }
    @Test fun newEmulatorsRespectLibraryAndArchitecture(){
        val systems=setOf("GC","WII","3DS","DC")
        val arm64=emulatorPlan(systems,{"auto"},{emptySet()},listOf("arm64-v8a"),36)
        assertEquals(listOf(dolphinId,dolphinId,azaharId,flycastId),arm64.map{it.second.id})
        val arm32=emulatorPlan(systems,{"auto"},{emptySet()},listOf("armeabi-v7a"),36)
        assertEquals(listOf(flycastId),arm32.map{it.second.id})
        val installed=emulatorPlan(systems,{"auto"},{setOf(dolphinId,azaharPlayId)},listOf("arm64-v8a"),36)
        assertEquals(listOf(flycastId),installed.map{it.second.id})
    }
    @Test fun dsRecommendationFollowsAttachedDisplays(){
        val candidates=setOf("me.magnum.melondualds","me.magnum.melonds")
        assertEquals("me.magnum.melondualds",resolveProfile("NDS","auto",candidates,dual=true)?.id)
        assertEquals("me.magnum.melonds",resolveProfile("NDS","auto",candidates,dual=false)?.id)
        assertEquals("me.magnum.melondualds",resolveProfile("NDS","me.magnum.melondualds",candidates,dual=false)?.id)
    }

    // El repositorio de fotos usa estos mismos nombres.
    @Test fun photoNamesMatchTheRepository(){
        assertEquals("ayn-thor",photoName("AYN Thor"))
        assertEquals("retroid-pocket-2-plus",photoName("Retroid Pocket 2+"))
    }
}

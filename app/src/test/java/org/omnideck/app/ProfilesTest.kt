package org.omnideck.app

import org.junit.Assert.*
import org.junit.Test

class ProfilesTest {
    @Test fun automaticUsesOnlyCompatibleProfiles(){
        val both=setOf("me.magnum.melonds","me.magnum.melondualds")
        assertEquals("WatermelonDS",resolveProfile("NDS","auto",both)?.name)
        assertNull(resolveProfile("GBA","auto",both))
        assertNull(resolveProfile("N64","auto",emptySet()))
    }
    @Test fun manualChoiceDoesNotSilentlyFallback(){
        val both=setOf("me.magnum.melonds","me.magnum.melondualds")
        assertEquals("melonDS",resolveProfile("NDS","me.magnum.melonds",both)?.name)
        assertNull(resolveProfile("NDS","me.magnum.melonds",both.minus("me.magnum.melonds")))
        assertNull(resolveProfile("NDS","ask",both))
    }
    @Test fun allExternalSystemsHaveProfiles(){
        assertEquals(systems.keys-setOf("GB","GBC","PS1"),profiles.keys)
        val manifest=java.io.File("src/main/AndroidManifest.xml").readText()
        profiles.forEach { (system,apps) ->
            assertTrue(sourceFor(system).startsWith("https://"))
            apps.forEach { assertTrue(manifest.contains("\""+it.id+"\"")) }
        }
    }
}

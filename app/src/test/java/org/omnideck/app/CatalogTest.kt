package org.omnideck.app

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.ByteArrayInputStream

class CatalogTest {
    private val assets=File("src/test/fixtures/gameboy")
    @Test fun cartridges() {
        val files=assets.listFiles()!!.filter{it.name.startsWith("arcade") && it.extension in setOf("gb","gbc")}.sortedBy{it.name}
        assertEquals(6, files.size)
        assertEquals(6, files.map {sha(it.readBytes())}.toSet().size)
        for ((i,f) in files.withIndex()) {
            val bytes=f.inputStream().use {it.readCart()}
            assertEquals(if (i%2==0) "GBC" else "GB", inspect(bytes))
            assertEquals(inspect(bytes),systemFor(f.name))
            assertEquals(64,sha(bytes).length)
            val sum=bytes.indices.filter { it!=0x14e && it!=0x14f }.sumOf{bytes[it].toInt() and 255} and 65535
            assertEquals(sum, ((bytes[0x14e].toInt() and 255) shl 8) or (bytes[0x14f].toInt() and 255))
        }
    }
    @Test fun wrongHeader() {
        val data=File(assets,"arcade2.gbc").readBytes()
        data[0x134]=0
        assertThrows(IllegalArgumentException::class.java) { inspect(data) }
    }
    @Test fun invalidSizes() {
        for(n in listOf(0,512,16384,32767,32769,8388609))
            assertThrows(IllegalArgumentException::class.java){inspect(ByteArray(n))}
        assertThrows(IllegalArgumentException::class.java){ByteArrayInputStream(ByteArray(8388609)).readCart()}
    }
    @Test fun extensionCases() {
        assertEquals("GBC",systemFor("Mi.Juego.GbC"))
        assertEquals("SNES",systemFor("Rally.SMC"))
        assertNull(systemFor("Cover.jpg"))
        assertNull(systemFor("cart.gb.zip"))
        assertNull(systemFor("iso"))
        assertNull(systemFor("unknown.bin"))
    }
    @Test fun portableDiscsUseFolderHint(){
        val psp=systemForFolder("PlayStation Portable")
        assertEquals("PSP",psp)
        for(extension in listOf("iso","chd","cso","zso","pbp","zip"))
            assertEquals("PSP",systemFor("Ridge Racer.$extension",psp))
        assertEquals("Patapon 3",pspSearchTitle("Patapon 3 [PSP] Español"))
        assertEquals("PS2",systemFor("Game.cso","PS2"))
        assertEquals("PS1",systemFor("Game.pbp","PS1"))
        assertNull(systemFor("Game.iso",null))
    }
    @Test fun accentedSearch(){
        assertEquals("sol de ambar","Sol de Ámbar".normalized())
        assertEquals("orbita","ÓRBITA".normalized())
    }
}

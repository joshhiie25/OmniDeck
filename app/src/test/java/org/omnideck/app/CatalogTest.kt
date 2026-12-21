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
    @Test fun newDiscSystemsUseExplicitFormatsAndFolderHints(){
        assertEquals("GC",systemFor("game.gcm"))
        assertEquals("WII",systemFor("game.wbfs"))
        assertEquals("3DS",systemFor("game.3ds"))
        assertEquals("DC",systemFor("game.gdi"))
        assertEquals("GC",systemFor("game.rvz",systemForFolder("GameCube")))
        assertEquals("WII",systemFor("game.rvz",systemForFolder("Wii")))
        assertNull(systemFor("game.rvz"))
        assertEquals("DC",systemFor("game.chd",systemForFolder("Sega Dreamcast")))
        assertEquals("PS2",systemFor("game.iso",systemForFolder("PS2")))
        assertEquals("NGC",systemFor("game.ngc"))
    }
    @Test fun dreamcastDescriptorsIdentifyTrackFiles(){
        assertEquals(listOf("Game (Track 01).bin"),dreamcastTracks("FILE \"Game (Track 01).bin\" BINARY","cue"))
        assertEquals(listOf("track01.bin","Track 02.raw"),dreamcastTracks(
            "2\n1 0 4 2352 track01.bin 0\n2 450 0 2352 \"Track 02.raw\" 0","gdi"))
    }
    @Test fun saturnAndVitaUseTheirOwnFormats(){
        assertEquals("SAT",systemFor("game.cue",systemForFolder("Sega Saturn")))
        assertEquals("SAT",systemFor("game.chd",systemForFolder("saturn")))
        assertNull(systemFor("track.bin",systemForFolder("saturn")))
        assertEquals("VITA",systemFor("game.vpk"))
        assertEquals("VITA",systemFor("game.psvita"))
        assertNull(systemFor("game.zip",systemForFolder("psvita")))
    }
    @Test fun segaCartridgesAndNaomiSetsHaveSeparateSystems(){
        assertEquals("SMS",systemFor("game.sms"))
        assertEquals("GG",systemFor("game.gg"))
        assertEquals("SMS",systemFor("game.zip",systemForFolder("mastersystem")))
        assertEquals("GG",systemFor("game.zip",systemForFolder("gamegear")))
        assertEquals("NAOMI",systemFor("cvs2.zip",systemForFolder("naomi")))
        assertEquals("NAOMI",systemFor("cvs2.7z",systemForFolder("naomi")))
        assertNull(systemFor("naomi.zip",systemForFolder("naomi")))
        assertNull(systemFor("gdl-0008.chd",systemForFolder("naomi")))
        assertEquals("ARC",systemFor("cvs2.zip",systemForFolder("mame")))
    }
    @Test fun atariAnd32xKeepTheirOwnFormatsAndEasyRpgDetectsProjectData(){
        assertEquals("A26",systemFor("demo.a26"))
        assertEquals("A26",systemFor("demo.bin",systemForFolder("Atari 2600")))
        assertEquals("32X",systemFor("demo.32x"))
        assertEquals("32X",systemFor("demo.bin",systemForFolder("Sega 32X")))
        assertEquals("RPG",systemFor("RPG_RT.ldb"))
        assertEquals("RPG",systemFor("demo.zip",systemForFolder("EasyRPG")))
        assertNull(systemFor("other.ldb"))
    }
    @Test fun atari7800AndMsxUseFolderHintsOnlyForSharedExtensions(){
        assertEquals("A78",systemFor("game.a78"))
        assertEquals("A78",systemFor("game.bin",systemForFolder("Atari 7800")))
        assertEquals("A26",systemFor("game.bin",systemForFolder("Atari 2600")))
        assertEquals("MSX",systemFor("game.mx2"))
        assertEquals("MSX",systemFor("game.dsk",systemForFolder("msx2")))
        assertEquals("COL",systemFor("game.col"))
        assertEquals("COL",systemFor("game.rom",systemForFolder("ColecoVision")))
        assertNull(systemFor("game.rom"))
        assertNull(systemFor("game.dsk",systemForFolder("ColecoVision")))
    }
    @Test fun cdAndAtomiswaveFormatsDoNotMixWithCartridgesOrBios(){
        assertEquals("SCD",systemFor("disc.iso",systemForFolder("Mega CD")))
        assertEquals("SCD",systemFor("disc.cue",systemForFolder("segacd")))
        assertNull(systemFor("track.bin",systemForFolder("segacd")))
        assertEquals("PCECD",systemFor("disc.chd",systemForFolder("TurboGrafx-CD")))
        assertEquals("PCE",systemFor("game.pce"))
        assertEquals("AW",systemFor("game.zip",systemForFolder("Atomiswave")))
        assertNull(systemFor("awbios.zip",systemForFolder("Atomiswave")))
    }
    @Test fun vitaTitleIdCanBeReadFromMetadata(){
        val sfo=java.nio.ByteBuffer.allocate(55).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        sfo.putInt(0x46535000).putInt(0x101).putInt(36).putInt(45).putInt(1)
        sfo.putShort(0).putShort(0x204).putInt(10).putInt(10).putInt(0)
        sfo.put("TITLE_ID\u0000PCSA00001\u0000".toByteArray(Charsets.US_ASCII))
        assertEquals("PCSA00001",vitaTitleIdFromSfo(sfo.array()))
        assertEquals("PCSA00001",parseVitaTitleId(" pcsa00001\n"))
        assertNull(parseVitaTitleId("PCSA00001 -unexpected"))
        assertNull(vitaTitleIdFromSfo(sfo.array().copyOf(45)))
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

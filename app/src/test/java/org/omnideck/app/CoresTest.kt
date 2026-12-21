package org.omnideck.app

import org.junit.Test
import org.junit.Assert.*

class CoresTest {
    @Test fun extensionsMapToSystems() {
        assertEquals("NES",systemFor("Mario.NES")); assertEquals("MD",systemFor("Sonic.md")); assertEquals("MD",systemFor("Sonic.gen"))
        assertEquals("SNES",systemFor("Zelda.sfc"))
    }
    @Test fun everyInternalSystemIdentifiesItsCore() {
        assertEquals(setOf("Gearboy","mGBA","FCEUmm","bsnes","ClownMDEmu","PCSX ReARMed","SMS Plus GX"),internalSystems.map(::coreName).toSet())
        assertEquals("SMS Plus GX",coreName("SMS")); assertEquals("SMS Plus GX",coreName("GG"))
        assertEquals("ClownMDEmu",coreName("MD")); assertEquals("bsnes",coreName("SNES")); assertEquals("FCEUmm",coreName("NES"))
    }
    @Test fun cueListsItsFilesWithAndWithoutQuotes() {
        assertEquals(listOf("Juego (Track 1).bin","t2.bin"),cueFiles("FILE \"Juego (Track 1).bin\" BINARY\r\n  TRACK 01 MODE2/2352\nFILE sub/t2.bin BINARY\n"))
        assertEquals("PS1",systemFor("a.cue","PS1")); assertEquals(null,systemFor("a.bin","PS1")); assertEquals(null,systemFor("a.cue",null))
    }
    @Test fun playtimeReadsNaturally() {
        assertEquals("menos de 1 min",playtimeText(59_000)); assertEquals("35 min",playtimeText(35*60_000L)); assertEquals("1 h 20 min",playtimeText(80*60_000L))
    }
    @Test fun nesNeedsInesOrUnifHeader() {
        assertTrue(inspectNes(byteArrayOf(0x4E,0x45,0x53,0x1A)+ByteArray(20)))
        assertTrue(inspectNes(byteArrayOf(0x55,0x4E,0x49,0x46)+ByteArray(20)))
        assertFalse(inspectNes(ByteArray(24)))
    }
    @Test fun sizeLimitsForSnesAndMegaDrive() {
        assertFalse(inspectSnes(ByteArray(1000))); assertTrue(inspectSnes(ByteArray(32768)))
        assertFalse(inspectMd(ByteArray(100))); assertTrue(inspectMd(ByteArray(1024))); assertFalse(inspectMd(ByteArray(33554433)))
    }
}

class ExternalSystemsTest {
    @org.junit.Test fun switchAndWiiUFilesAreRecognised() {
        for(n in listOf("a.nsp","a.XCI","a.nro")) org.junit.Assert.assertEquals("NSW",systemFor(n))
        for(n in listOf("a.wua","a.wud","a.wux","a.wuhb","a.rpx")) org.junit.Assert.assertEquals("WIIU",systemFor(n))
        org.junit.Assert.assertNull(systemFor("a.iso"))
    }
    @org.junit.Test fun externalEmulatorsWithSupportedSourcesAreDownloadable() {
        org.junit.Assert.assertTrue(downloadable("dev.eden.eden_emulator"))
        org.junit.Assert.assertTrue(downloadable("info.cemu.cemu"))
        org.junit.Assert.assertTrue(downloadable("com.seleuco.mame4d2024"))
        org.junit.Assert.assertTrue(downloadable("com.explusalpha.MdEmu"))
    }
    @org.junit.Test fun everySystemHasAName() {
        for(s in profiles.keys) org.junit.Assert.assertTrue(s in systems)
    }
}

class ZipLibraryTest {
    @org.junit.Test fun zipsTakeTheSystemOfTheirFolder() {
        org.junit.Assert.assertEquals("NES",systemFor("Mario.zip",systemForFolder("NES")))
        org.junit.Assert.assertEquals("MD",systemFor("Sonic.zip",systemForFolder("Genesis")))
        org.junit.Assert.assertEquals("MD",systemFor("Sonic.bin",systemForFolder("megadrive")))
        org.junit.Assert.assertNull(systemFor("Sonic.bin",systemForFolder("psx")))
        org.junit.Assert.assertNull(systemFor("Juego.zip",null))
        org.junit.Assert.assertEquals("ARC",systemFor("pacman.zip",systemForFolder("mame")))
        org.junit.Assert.assertEquals("ARC",systemFor("kof97.7z",systemForFolder("NeoGeo")))
        org.junit.Assert.assertNull(systemFor("neogeo.zip",systemForFolder("neogeo")))
        org.junit.Assert.assertNull(systemFor("a.7z",systemForFolder("nes")))
        org.junit.Assert.assertEquals("GBC",systemFor("a.gbc",systemForFolder("nes")))
    }
    @org.junit.Test fun romIsTakenFromTheZip() {
        val rom=ByteArray(40000){ (it%251).toByte() }
        val out=java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use{ z->
            z.putNextEntry(java.util.zip.ZipEntry("leeme.txt")); z.write("hola".toByteArray()); z.closeEntry()
            z.putNextEntry(java.util.zip.ZipEntry("juego.sfc")); z.write(rom); z.closeEntry()
        }
        org.junit.Assert.assertArrayEquals(rom,romFromZip(out.toByteArray()))
        org.junit.Assert.assertArrayEquals(rom,romFromZip(rom))
    }
}

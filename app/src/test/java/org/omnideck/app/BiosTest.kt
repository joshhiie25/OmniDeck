package org.omnideck.app

import org.junit.Test
import org.junit.Assert.*

class BiosTest {
    private val gba=biosSpecFor("GBA_BIOS.BIN")!!
    @Test fun findsKnownNamesIgnoringCase() {
        assertNotNull(biosSpecFor("Bios7.bin")); assertNull(biosSpecFor("otra.bin"))
    }
    @Test fun md5MatchesKnownVector() = assertEquals("d41d8cd98f00b204e9800998ecf8427e",md5(ByteArray(0)))
    @Test fun checksSizeBeforeHash() {
        assertEquals(BiosStatus.WrongSize,verifyBios(gba,ByteArray(100)))
        assertEquals(BiosStatus.UnknownVersion,verifyBios(gba,ByteArray(16384)))
    }
    @Test fun firmwareAcceptsAnyKnownSizeButNoHash() {
        val fw=biosSpecFor("firmware.bin")!!
        assertEquals(BiosStatus.UnknownVersion,verifyBios(fw,ByteArray(262144)))
        assertEquals(BiosStatus.WrongSize,verifyBios(fw,ByteArray(1000)))
    }
    @Test fun onlyGbaAndPlayStationBiosAreUsedByAnInternalCore() =
        assertEquals(listOf("gba_bios.bin","scph5501.bin","scph1001.bin"),biosCatalog.filter{it.internal}.map{it.file})
}

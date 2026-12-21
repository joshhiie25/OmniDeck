package org.omnideck.app

import org.junit.Assert.*
import org.junit.Test

class MenuMusicOrderTest {
    @Test fun sequentialOrderContinuesAcrossBundledAndImportedTracks(){
        assertEquals(4,nextMenuSong(6,3,1))
        assertEquals(0,nextMenuSong(6,5,1))
        assertEquals(5,nextMenuSong(6,0,-1))
    }

    @Test fun shufflingKeepsEachTrackOnceAndChangesFromTheCurrentTrack(){
        val sources=listOf(1,2,3,4,"content://song/5","content://song/6")
        val order=shuffledMenuOrder(sources,3)
        assertEquals(sources.size,order.size)
        assertEquals(sources.toSet(),order.toSet())
        assertEquals(3,order.last())
        assertNotEquals(3,order[nextMenuSong(order.size,order.lastIndex,1)!!])
        assertEquals(0,nextMenuSong(1,0,1))
        assertNull(nextMenuSong(0,-1,1))
    }
}

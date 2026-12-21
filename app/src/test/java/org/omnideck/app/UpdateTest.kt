package org.omnideck.app

import org.junit.Test
import org.junit.Assert.*

class UpdateTest {
    private val sha="a".repeat(64)
    private fun release(tag:String,name:String="OmniDeck-${tag.removePrefix("v")}-alpha.apk",draft:Boolean=false,
        url:String="https://github.com/o/r/releases/download/$tag/$name",digest:String="sha256:$sha")=
        """{"tag_name":"$tag","draft":$draft,"assets":[{"name":"$name","browser_download_url":"$url","digest":"$digest","size":1000}]}"""

    @Test fun comparesVersionsNumerically() {
        assertTrue(isNewer("0.8.20","0.8.21")); assertTrue(isNewer("0.8.9","v0.8.10")); assertTrue(isNewer("0.8.20","0.9"))
        assertFalse(isNewer("0.8.20","0.8.20")); assertFalse(isNewer("0.9","0.8.99")); assertFalse(isNewer("0.8.20","nada"))
        assertEquals(listOf(0,8,21),parseVersion("v0.8.21-alpha"))
    }
    @Test fun picksNewestValidApk() {
        val json="["+release("v0.8.21")+","+release("v0.8.23")+","+release("v0.8.19")+"]"
        assertEquals("0.8.23",pickUpdate(json,"o/r","0.8.20")?.version)
        assertNull(pickUpdate(json,"o/r","0.8.23"))
    }
    @Test fun findsNextAlphaOfTheSameVersion(){
        val json=listOf(1,2,10).joinToString(",", "[", "]"){n->
            release("v0.10.1-alpha.$n",name="OmniDeck-0.10.1-alpha.$n.apk")
        }
        assertEquals("0.10.1-alpha.10",pickUpdate(json,"o/r","0.10.1-alpha.2")?.version)
        assertNull(pickUpdate(json,"o/r","0.10.1-alpha.10"))
    }
    @Test fun rejectsUntrustedReleases() {
        assertNull(pickUpdate("["+release("v0.9",draft=true)+"]","o/r","0.8.20"))
        assertNull(pickUpdate("["+release("v0.9",url="https://evil.example/OmniDeck-0.9-alpha.apk")+"]","o/r","0.8.20"))
        assertNull(pickUpdate("["+release("v0.9",url="https://github.com/otro/r/releases/download/v0.9/x.apk")+"]","o/r","0.8.20"))
        assertNull(pickUpdate("["+release("v0.9",digest="")+"]","o/r","0.8.20"))
        assertNull(pickUpdate("["+release("v0.9",name="Otro.apk")+"]","o/r","0.8.20"))
    }
}

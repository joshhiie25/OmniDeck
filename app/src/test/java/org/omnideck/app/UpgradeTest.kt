package org.omnideck.app

import org.junit.Test
import org.junit.Assert.*
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.*

class UpgradeTest {
    @get:Rule val tmp=TemporaryFolder()
    private val id="demo-"+"0".repeat(64)
    private val files=mapOf("sav" to byteArrayOf(1,2),"rtc" to byteArrayOf(3),"gear3823" to ByteArray(240000){it.toByte()})
    private fun encoded()=ByteArrayOutputStream().also{packSave(id,files,it)}.toByteArray()
    @Test fun restoreAndUndo(){
        val dir=tmp.newFolder()
        val original=mapOf("sav" to byteArrayOf(42))
        restoreParts(dir,id,original)
        restoreParts(dir,id,unpackSave(id,encoded().inputStream()))
        val result=loadParts(dir,id)
        files.forEach{(k,v)->assertArrayEquals(v,result[k])}
        val old=File(dir,"$id.previous").inputStream().use{unpackSave(id,it)}
        assertArrayEquals(original["sav"],old["sav"])
        restoreParts(dir,id,old)
        assertArrayEquals(original["sav"],loadParts(dir,id)["sav"])
    }
    @Test fun invalidCopies(){
        val bytes=encoded()
        assertThrows(IllegalArgumentException::class.java){unpackSave("wrong",bytes.inputStream())}
        assertThrows(EOFException::class.java){unpackSave(id,bytes.dropLast(1).toByteArray().inputStream())}
        bytes[bytes.lastIndex]=1
        assertThrows(IllegalArgumentException::class.java){unpackSave(id,bytes.inputStream())}
        assertThrows(IllegalArgumentException::class.java){packSave(id,emptyMap(),ByteArrayOutputStream())}
    }
    @Test fun keymap(){
        assertEquals(mapOf(256 to 99,1 to 100),parseKeymap(keymapString(mapOf(256 to 99,1 to 100))))
        assertEquals(mapOf(8 to 5),parseKeymap("x,8=5,3=,=4"))
        assertEquals(emptyMap<Int,Int>(),parseKeymap(""))
    }
    @Test fun newSystems(){
        for(sys in listOf("PCE","LNX","NGP","NGC","WS","WSC")){
            assertEquals(sys,systemFor("A."+sys))
            assertTrue(profiles.containsKey(sys))
            assertTrue(platforms.containsKey(sys))
        }
    }
    @Test fun largeLibrary(){
        val games=List(10000){Game(it.toString(),"Ámbar $it",if(it%2==0)"GBA" else "LNX","")}
        val index=SearchIndex(games)
        assertEquals(1,games.count{index.matches(it,"ambar 9999")})
        assertEquals(5000,games.count{index.matches(it,"gba")})
        assertEquals(5000,games.count{index.matches(it,"lynx")})
        assertEquals(10000,games.sortedBy{index.title(it)}.size)
    }
    @Test fun summaryTrim(){
        assertEquals("Corto.",Hasheous.trim("Corto."))
        val long="Primera frase larga. ".repeat(60)
        val cut=Hasheous.trim(long,100)
        assertTrue(cut.length<=101 && cut.endsWith("."))
    }
}

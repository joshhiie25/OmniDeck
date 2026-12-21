package org.omnideck.app

import java.io.*
import java.util.zip.*
import org.junit.Test
import org.junit.Assert.*

class TransferTest {
    @Test fun digestAndProgress(){
        var received=0L
        val bytes=ByteArrayOutputStream()
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            transfer("abc".byteInputStream(),bytes,3){received=it})
        assertEquals(3L,received)
        assertEquals("abc",bytes.toString())
    }
    @Test fun rejectEmptyOrLarge(){
        for(data in listOf("","1234")) assertThrows(IllegalArgumentException::class.java){
            transfer(data.byteInputStream(),ByteArrayOutputStream(),3)
        }
    }
    @Test fun interruptedConnectionIsNotReportedAsVerification(){
        val broken=object:InputStream(){override fun read():Int=throw java.net.SocketTimeoutException()}
        val e=assertThrows(IOException::class.java){transfer(broken,ByteArrayOutputStream())}
        assertTrue(downloadError(e).startsWith("Conexión interrumpida"))
        assertTrue(downloadError(IllegalArgumentException("SHA-256 incorrecto")).startsWith("No se pudo verificar"))
    }
    @Test fun staleFilesAreOnlyTemporaryDownloads(){
        val dir=java.nio.file.Files.createTempDirectory("cache").toFile()
        val names=listOf("pending1.part","verify2.apk","other.apk","pending3.txt")
        names.forEach{File(dir,it).writeText("x")}
        File(dir,"packages").mkdir()
        assertEquals(setOf("pending1.part","verify2.apk"),staleDownloadFiles(dir).map{it.name}.toSet())
        dir.deleteRecursively()
    }
    private fun archive(vararg names:String):InputStream{
        val bytes=ByteArrayOutputStream()
        ZipOutputStream(bytes).use{z->names.forEach{z.putNextEntry(ZipEntry(it));z.write(42);z.closeEntry()}}
        return bytes.toByteArray().inputStream()
    }
    @Test fun singleApk(){
        val out=ByteArrayOutputStream()
        unpack(archive("GbaEmu-123.apk"),out)
        assertArrayEquals(byteArrayOf(42),out.toByteArray())
    }
    @Test fun invalidArchive(){
        for(input in listOf(archive("../x.apk"),archive("a.apk","b.apk"),archive("other.txt"),archive())){
            assertThrows(IllegalArgumentException::class.java){unpack(input,ByteArrayOutputStream())}
        }
    }
}

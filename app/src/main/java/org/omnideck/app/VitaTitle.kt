package org.omnideck.app

import android.content.Context
import android.net.Uri
import java.io.DataInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.zip.ZipFile

private val titleIdFormat=Regex("[A-Z]{4}[0-9]{5}")

internal fun parseVitaTitleId(value:String):String? =
    value.trim().uppercase(Locale.ROOT).takeIf(titleIdFormat::matches)

internal fun vitaTitleIdFromSfo(bytes:ByteArray):String?{
    val sfo=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    if(bytes.size<20 || sfo.getInt(0)!=0x46535000)return null
    val keyStart=sfo.getInt(8)
    val valueStart=sfo.getInt(12)
    val count=sfo.getInt(16)
    if(count !in 1..((bytes.size-20)/16) || keyStart !in (20+count*16)..valueStart ||
        valueStart !in keyStart..bytes.size)return null
    for(i in 0 until count){
        val entry=20+i*16
        val key=keyStart+(sfo.getShort(entry).toInt() and 0xffff)
        if(key !in keyStart..(valueStart-9) || bytes[key+8]!=0.toByte())continue
        if(String(bytes,key,8,Charsets.US_ASCII)!="TITLE_ID")continue
        val offset=sfo.getInt(entry+12)
        val size=sfo.getInt(entry+4)
        if(size !in 9..32 || offset !in 0..(bytes.size-valueStart-size))return null
        return parseVitaTitleId(String(bytes,valueStart+offset,size,Charsets.US_ASCII).substringBefore('\u0000'))
    }
    return null
}

internal fun Context.vitaTitleId(uri:Uri):String?{
    if(uri.lastPathSegment.orEmpty().endsWith(".psvita",ignoreCase=true)){
        return contentResolver.openInputStream(uri)?.buffered()?.use { input->
            val bytes=ByteArray(64)
            var count=0
            while(count<bytes.size){
                val next=input.read(bytes,count,bytes.size-count)
                if(next<0)break
                count+=next
            }
            if(count==bytes.size)null else parseVitaTitleId(String(bytes,0,count,Charsets.UTF_8))
        }
    }
    return contentResolver.openFileDescriptor(uri,"r")?.use { descriptor->
        ZipFile("/proc/self/fd/${descriptor.fd}").use { zip->
            val entry=zip.getEntry("sce_sys/param.sfo") ?: return null
            if(entry.size !in 20..65536)return null
            val bytes=ByteArray(entry.size.toInt())
            DataInputStream(zip.getInputStream(entry)).use{it.readFully(bytes)}
            vitaTitleIdFromSfo(bytes)
        }
    }
}

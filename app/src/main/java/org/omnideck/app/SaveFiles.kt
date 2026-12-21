package org.omnideck.app

import java.io.*
import java.security.MessageDigest
import java.nio.file.Files
import java.nio.file.StandardCopyOption
private fun replaceFile(from:File,to:File){
    Files.move(from.toPath(),to.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
}


internal val extensions=listOf("sav","rtc","gear3823")
private const val maxPart=4194304
internal fun packSave(id:String,parts:Map<String,ByteArray>,output:OutputStream){
    require(parts.isNotEmpty() && parts.keys.all { it in extensions })
    val out=DataOutputStream(output)
    out.writeUTF("OmniDeck/Gearboy/3.8.23/1")
    out.writeUTF(id)
    for(ext in extensions){
        val data=parts[ext]
        if(data==null){out.writeInt(0);continue}
        require(data.size in 1..maxPart)
        out.writeInt(data.size)
        out.write(MessageDigest.getInstance("SHA-256").digest(data))
        out.write(data)
    }
    out.flush()
}
internal fun unpackSave(id:String,input:InputStream):Map<String,ByteArray>{
    val stream=DataInputStream(input)
    require(stream.readUTF()=="OmniDeck/Gearboy/3.8.23/1"){"Formato incompatible"}
    require(stream.readUTF()==id){"La copia pertenece a otro juego"}
    val parts=mutableMapOf<String,ByteArray>()
    for(ext in extensions){
        val n=stream.readInt()
        if(n==0)continue
        require(n in 1..maxPart)
        val hash=ByteArray(32).also{stream.readFully(it)}
        val bytes=ByteArray(n).also{stream.readFully(it)}
        require(hash.contentEquals(MessageDigest.getInstance("SHA-256").digest(bytes))){"La copia está dañada"}
        parts[ext]=bytes
    }
    require(parts.isNotEmpty() && stream.read()==-1)
    return parts
}
internal fun loadParts(dir:File,id:String)=extensions.mapNotNull{ext->
    val f=File(dir,"$id.$ext")
    if(f.isFile)ext to f.readBytes() else null
}.toMap()
internal fun restoreParts(dir:File,id:String,parts:Map<String,ByteArray>){
    require(id.matches(Regex("(demo-)?[0-9a-f]{64}")) && parts.keys.all{it in extensions})
    dir.mkdirs()
    val old=loadParts(dir,id)
    if(old.isNotEmpty()){
        val backup=File.createTempFile("previous-",".odeck",dir)
        backup.outputStream().use{packSave(id,old,it)}
        replaceFile(backup,File(dir,"$id.previous"))
    }
    fun write(ext:String,data:ByteArray){
        val tmp=File.createTempFile("restore-",".tmp",dir)
        try{tmp.writeBytes(data);replaceFile(tmp,File(dir,"$id.$ext"))}finally{tmp.delete()}
    }
    val done=mutableListOf<String>()
    try{
        for((ext,data) in parts){write(ext,data);done.add(ext)}
    }catch(e:Exception){
        for(ext in done)old[ext]?.let{write(ext,it)} ?: File(dir,"$id.$ext").delete()
        throw e
    }
}


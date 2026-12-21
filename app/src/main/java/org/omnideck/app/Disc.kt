package org.omnideck.app

import android.content.Context
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract as Docs
import android.system.Os
import androidx.core.net.toUri
import java.io.File

/**
 * Discos de PlayStation sin copiarlos: cada archivo del disco se abre por SAF y se expone al núcleo como un enlace
 * simbólico a /proc/self/fd/N dentro de una carpeta temporal. El .cue se copia (es pequeño) y apunta a esos enlaces.
 * shortcut: los hermanos del .cue se buscan por la ruta del documento (SD/almacenamiento interno); otros proveedores no se admiten.
 */
internal class DiscSet(val path:String,private val files:List<ParcelFileDescriptor>,private val dir:File):AutoCloseable{
    override fun close(){ files.forEach{runCatching{it.close()}}; dir.deleteRecursively() }
}

private val cueFile=Regex("""(?im)^\s*FILE\s+(?:"([^"]+)"|(\S+))""")
/** Nombres de archivo que referencia un .cue. */
internal fun cueFiles(text:String)=cueFile.findAll(text).map{(it.groupValues[1].ifEmpty{it.groupValues[2]}).substringAfterLast('/').substringAfterLast('\\')}.distinct().toList()

internal fun sibling(ctx:Context,uri:android.net.Uri,name:String):android.net.Uri?{
    val doc=Docs.getDocumentId(uri)
    val parent=if('/' in doc) doc.substringBeforeLast('/') else doc.substringBefore(':')+":"
    val tree=Docs.buildTreeDocumentUri(uri.authority,Docs.getTreeDocumentId(uri))
    val fields=arrayOf(Docs.Document.COLUMN_DOCUMENT_ID,Docs.Document.COLUMN_DISPLAY_NAME)
    ctx.contentResolver.query(Docs.buildChildDocumentsUriUsingTree(tree,parent),fields,null,null,null)?.use{c->
        while(c.moveToNext()) if(c.getString(1).equals(name,ignoreCase=true)) return Docs.buildDocumentUriUsingTree(tree,c.getString(0))
    }
    return null
}

private val gdiTrack=Regex("""^\s*\d+\s+\d+\s+\d+\s+\d+\s+(.+?)\s+\d+\s*$""")

internal fun dreamcastTracks(text:String,extension:String):List<String> =
    if(extension=="cue")cueFiles(text)
    else text.lineSequence().mapNotNull{gdiTrack.matchEntire(it)?.groupValues?.get(1)}
        .map{it.trim().removeSurrounding("\"").substringAfterLast('/').substringAfterLast('\\')}
        .distinct().toList()

internal fun Context.discTrackUris(uri:android.net.Uri):List<android.net.Uri>{
    val extension=uri.lastPathSegment.orEmpty().substringAfterLast('.').lowercase()
    if(extension!="cue" && extension!="gdi")return emptyList()
    val limit=128*1024
    val text=contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
        val buffer=CharArray(limit+1)
        val count=reader.readFully(buffer)
        if(count>limit)null else String(buffer,0,count)
    } ?: return emptyList()
    return dreamcastTracks(text,extension).mapNotNull{sibling(this,uri,it)}
}

internal fun Context.naomiDiscUris(archive:android.net.Uri):List<android.net.Uri>{
    val folderName=Docs.getDocumentId(archive).substringAfterLast('/').substringAfterLast(':').substringBeforeLast('.')
    val folder=sibling(this,archive,folderName) ?: return emptyList()
    val members=Docs.buildChildDocumentsUriUsingTree(folder,Docs.getDocumentId(folder))
    val columns=arrayOf(Docs.Document.COLUMN_DOCUMENT_ID,Docs.Document.COLUMN_DISPLAY_NAME)
    return contentResolver.query(members,columns,null,null,null)?.use { cursor ->
        buildList{
            while(cursor.moveToNext()){
                if(cursor.getString(1).endsWith(".chd",ignoreCase=true))
                    add(Docs.buildDocumentUriUsingTree(folder,cursor.getString(0)))
            }
        }
    }.orEmpty()
}

private fun java.io.Reader.readFully(buffer:CharArray):Int{
    var total=0
    while(total<buffer.size){
        val count=read(buffer,total,buffer.size-total)
        if(count<=0)break
        total+=count
    }
    return total
}

internal fun prepareDisc(ctx:Context,g:Game):DiscSet{
    val uri=g.location.toUri()
    val dir=File(ctx.cacheDir,"disc").apply{deleteRecursively();mkdirs()}
    val opened=mutableListOf<ParcelFileDescriptor>()
    try{
        fun link(name:String,source:android.net.Uri){
            val pfd=requireNotNull(ctx.contentResolver.openFileDescriptor(source,"r")){"No se pudo abrir $name"}
            opened+=pfd
            Os.symlink("/proc/self/fd/${pfd.fd}",File(dir,name).path)
        }
        val name=File(g.location.toUri().lastPathSegment.orEmpty().substringAfterLast('/')).name.ifBlank{g.title}
        if(name.endsWith(".cue",ignoreCase=true)){
            val bytes=requireNotNull(ctx.contentResolver.openInputStream(uri)).use{it.readBytes()}
            require(bytes.size<=1048576){"El .cue es demasiado grande"}
            File(dir,name).writeBytes(bytes)
            val refs=cueFiles(bytes.toString(Charsets.UTF_8))
            for(ref in refs) {
                // Muchos .cue apuntan a un nombre de .bin que ya no existe: con un solo archivo se usa el que se llama igual que el .cue.
                val found=sibling(ctx,uri,ref) ?: if(refs.size==1) sibling(ctx,uri,name.substringBeforeLast('.')+"."+ref.substringAfterLast('.')) else null
                link(ref,found ?: error("Falta $ref junto al .cue"))
            }
        } else link(name,uri)
        return DiscSet(File(dir,name).path,opened,dir)
    }catch(e:Exception){ opened.forEach{runCatching{it.close()}}; dir.deleteRecursively(); throw e }
}

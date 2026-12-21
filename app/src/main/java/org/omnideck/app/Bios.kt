package org.omnideck.app

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract as Docs
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.runtime.*
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import java.io.File
import java.security.MessageDigest

/** BIOS que OmniDeck conoce. No se incluye ni se descarga ninguna: solo se detectan y verifican las del propio usuario. */
internal data class BiosSpec(val file:String,val system:String,val label:String,val sizes:Set<Int>,val md5:Set<String>,
                             val internal:Boolean,val note:String)

internal enum class BiosStatus(val text:String){
    Verified("Verificada"),
    UnknownVersion("Tamaño correcto · versión no reconocida"),
    WrongSize("Tamaño no válido"),
    Missing("No importada")
}

internal val biosCatalog=listOf(
    BiosSpec("gba_bios.bin","GBA","Game Boy Advance",setOf(16384),setOf("a860e8c0b6d573d191e4ec7db1b1e4f6"),true,
        "Opcional. mGBA funciona sin ella, pero con la original mejora la compatibilidad de algunos juegos."),
    BiosSpec("scph5501.bin","PS1","PlayStation · EE.UU.",setOf(524288),setOf("490f666e1afb15b7362b406ed1cea246"),true,
        "Opcional. Sin ella PCSX ReARMed usa una BIOS propia (HLE) que falla en algunos juegos."),
    BiosSpec("scph1001.bin","PS1","PlayStation · EE.UU. v2.0",setOf(524288),setOf("924e392ed05558ffdb115408c263dccf"),true,
        "Opcional. Alternativa a scph5501.bin."),
    BiosSpec("bios7.bin","NDS","Nintendo DS · ARM7",setOf(16384),setOf("df692a80a5b1bc90728bc3dfc76cd948"),false,
        "Para el emulador externo de DS: colócala en la carpeta que él indique."),
    BiosSpec("bios9.bin","NDS","Nintendo DS · ARM9",setOf(4096),setOf("a392174eb3e572fed6447e956bde4b25"),false,
        "Para el emulador externo de DS: colócala en la carpeta que él indique."),
    BiosSpec("firmware.bin","NDS","Nintendo DS · firmware",setOf(131072,262144,524288),emptySet(),false,
        "Para el emulador externo de DS: colócala en la carpeta que él indique.")
)

internal fun md5(bytes:ByteArray)=MessageDigest.getInstance("MD5").digest(bytes).joinToString(""){"%02x".format(it)}

internal fun verifyBios(spec:BiosSpec,bytes:ByteArray):BiosStatus = when {
    bytes.size !in spec.sizes -> BiosStatus.WrongSize
    md5(bytes) in spec.md5 -> BiosStatus.Verified
    else -> BiosStatus.UnknownVersion
}

internal fun biosSpecFor(name:String)=biosCatalog.firstOrNull{it.file.equals(name,ignoreCase=true)}

internal object BiosNative {
    init { System.loadLibrary("omnideck") }
    external fun setDir(path:String)
}
private fun biosDir(ctx:Context)=File(ctx.filesDir,"system")
private fun Context.biosRecords()=getSharedPreferences("bios",Context.MODE_PRIVATE)

/** Indica a los núcleos integrados dónde están las BIOS importadas. Llamar antes de abrir un juego. */
internal fun applyBios(ctx:Context){ BiosNative.setDir(biosDir(ctx).path) }

internal fun biosStatus(ctx:Context):Map<String,BiosStatus> = biosCatalog.associate{ spec->
    spec.file to (ctx.biosRecords().getString(spec.file,null)?.let{runCatching{BiosStatus.valueOf(it)}.getOrNull()} ?: BiosStatus.Missing)
}

internal fun clearBios(ctx:Context,system:String?=null){
    val entries=biosCatalog.filter{system==null || it.system==system}
    ctx.biosRecords().edit().apply{
        for(spec in entries){
            File(biosDir(ctx),spec.file).delete()
            remove(spec.file)
        }
    }.apply()
}

/** Busca las BIOS conocidas en [tree] (hasta 3 niveles de subcarpetas) y guarda las que usa un núcleo integrado. Devuelve cuántas halló. */
internal suspend fun importBios(ctx:Context,tree:Uri,system:String?=null):Int = withContext(Dispatchers.IO){
    val resolver=ctx.contentResolver
    val fields=arrayOf(Docs.Document.COLUMN_DOCUMENT_ID,Docs.Document.COLUMN_DISPLAY_NAME,Docs.Document.COLUMN_MIME_TYPE,Docs.Document.COLUMN_SIZE)
    val queue=ArrayDeque<Pair<String,Int>>().apply{add(Docs.getTreeDocumentId(tree) to 0)}
    val found=mutableMapOf<String,BiosStatus>()
    var visited=0
    while(queue.isNotEmpty() && visited++<500){
        ensureActive()
        val (dir,depth)=queue.removeFirst()
        resolver.query(Docs.buildChildDocumentsUriUsingTree(tree,dir),fields,null,null,null)?.use{ c->
            while(c.moveToNext()){
                val id=c.getString(0) ?: continue
                val name=c.getString(1) ?: continue
                if(c.getString(2)==Docs.Document.MIME_TYPE_DIR){ if(depth<3)queue.add(id to depth+1); continue }
                val spec=biosSpecFor(name) ?: continue
                if((system!=null && spec.system!=system) || spec.file in found || c.getLong(3) !in spec.sizes.map{it.toLong()}) continue
                val bytes=resolver.openInputStream(Docs.buildDocumentUriUsingTree(tree,id))?.use{it.readBytes()} ?: continue
                val status=verifyBios(spec,bytes)
                if(status==BiosStatus.WrongSize)continue
                found[spec.file]=status
                if(spec.internal) File(biosDir(ctx).apply{mkdirs()},spec.file).writeBytes(bytes)
            }
        }
    }
    ctx.biosRecords().edit().apply{ found.forEach{(file,status)->putString(file,status.name)} }.apply()
    found.size
}

@Composable fun BiosSection(system:String?=null){
    val entries=biosCatalog.filter{system==null || it.system==system}
    val host=LocalActivity.current ?: return
    val ctx=host.applicationContext
    var status by remember{mutableStateOf(biosStatus(ctx))}
    var message by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){ uri->
        if(uri==null)return@rememberLauncherForActivityResult
        busy=true; message="Buscando…"
        scope.launch{
            message=try{
                val n=importBios(ctx,uri,system)
                if(n==0)"No se encontró ninguna BIOS conocida en esa carpeta." else "Se encontraron $n archivo(s)."
            }catch(e:CancellationException){throw e}catch(e:Exception){"No se pudo leer la carpeta."}
            status=biosStatus(ctx); busy=false
        }
    }
    Option(Ic.FolderOpen,"Importar BIOS desde una carpeta",
        message.ifEmpty{"No se incluyen ni se descargan"}){
        if(!busy)picker.launch(null)
    }
    Column{
        entries.forEach{ spec->
            val st=status[spec.file] ?: BiosStatus.Missing
            Text("${spec.label} · ${spec.file}: ${st.text}"+(if(st==BiosStatus.Missing)"" else if(spec.internal)" · en uso por ${coreName(spec.system)}" else ""),
                color=if(st==BiosStatus.Verified || st==BiosStatus.UnknownVersion)Cyan else Muted,fontSize=13.sp,lineHeight=19.sp)
        }
    }
    var notes by remember{mutableStateOf(false)}
    Option(Ic.Info,"Notas de BIOS",""){notes=true}
    if(notes) AlertDialog(onDismissRequest={notes=false},title={Text("Notas de BIOS")},
        text={Text(entries.map{it.note}.distinct().joinToString(" "),fontSize=14.sp,lineHeight=20.sp,modifier=Modifier.verticalScroll(rememberScrollState()))},
        confirmButton={TextButton(onClick={notes=false}){Text("Cerrar")}})
    if(entries.any{status[it.file]!=null && status[it.file]!=BiosStatus.Missing})
        Option(Ic.FolderOff,"Quitar BIOS importadas",""){
            clearBios(ctx,system); status=biosStatus(ctx); message="BIOS quitadas."
        }
}

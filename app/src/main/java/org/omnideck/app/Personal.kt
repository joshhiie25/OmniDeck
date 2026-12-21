package org.omnideck.app

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.*
import java.io.File

@Composable fun SaveDialog(game:Game,close:()->Unit){
    val ctx=LocalContext.current
    val dir=File(ctx.filesDir,"saves")
    val id=game.id
    val previous=File(dir,"$id.previous")
    val scope=rememberCoroutineScope()
    var pending by remember {mutableStateOf<Map<String,ByteArray>?>(null)}
    var busy by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("Incluye memoria, reloj y guardado rápido cuando existen. Solo usa copias propias de este juego.")}
    fun runTask(action:suspend ()->Unit){
        busy=true
        scope.launch{
            try{action()}catch(e:CancellationException){throw e}
            catch(e:Exception){status="No se pudo completar. "+(e.message ?: "Comprueba el archivo.").take(120)}
            finally{busy=false}
        }
    }
    val export=rememberLauncherForActivityResult(CreateDocument("application/octet-stream")){uri->
        if(uri!=null)runTask{
            withContext(Dispatchers.IO){
                val parts=loadParts(dir,id)
                require(parts.isNotEmpty()){"Primero guarda una partida."}
                requireNotNull(ctx.contentResolver.openOutputStream(uri,"wt")).use{packSave(id,parts,it)}
            }
            status="Copia exportada."
        }
    }
    val picker=rememberLauncherForActivityResult(OpenDocument()){uri->
        if(uri!=null)runTask{
            pending=withContext(Dispatchers.IO){requireNotNull(ctx.contentResolver.openInputStream(uri)).use{unpackSave(id,it)}}
        }
    }
    AlertDialog(onDismissRequest={if(!busy)close()},containerColor=Panel,title={Text("Copias de partida")},
        text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){
            val data=pending
            when{
                busy->LinearProgressIndicator()
                data!=null->{
                    Text("Copia verificada para "+game.title+". Se reemplazarán estos datos locales: "+data.keys.joinToString()+". Se conservará una copia anterior si ya existen datos.")
                    Option(Ic.Restore,"Confirmar restauración","Los demás archivos no cambian."){
                        runTask{withContext(Dispatchers.IO){restoreParts(dir,id,data)};pending=null;status="Partida restaurada."}
                    }
                }
                else->{
                    Text(status,color=Muted)
                    if(extensions.any{File(dir,"$id.$it").isFile})Option(Ic.Save,"Exportar","Guardar archivo .odeck"){
                        export.launch("OmniDeck-"+game.title.replace(Regex("[^A-Za-z0-9 -]"),"_").take(55)+".odeck")
                    }
                    Option(Ic.Restore,"Importar","Verificar el archivo antes de reemplazar datos."){picker.launch(arrayOf("*/*"))}
                    if(previous.exists())Option(Ic.History,"Recuperar copia local","Datos previos a la última importación."){
                        runTask{pending=withContext(Dispatchers.IO){previous.inputStream().use{unpackSave(id,it)}}}
                    }
                }
            }
        }},confirmButton={TextButton(enabled=!busy,onClick={if(pending==null)close() else pending=null}){Text(if(pending==null)"Listo" else "Cancelar")}})
}

/** Fondo y color de acento: se ven todas las opciones y el cambio se aplica a toda la app al instante. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ThemePicker(model:LibraryModel){
    Label("FONDO")
    FlowRow(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        walls.forEachIndexed{ i,colors->
            val shape=androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
            Column(Modifier.width(112.dp).clip(shape).action(shape){model.pickWall(i)}.padding(4.dp),
                horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){
                Box(Modifier.fillMaxWidth().height(62.dp)
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(colors),shape)
                    .border(if(i==model.wall) 3.dp else 1.dp,if(i==model.wall) Cyan else Stroke,shape),
                    contentAlignment=androidx.compose.ui.Alignment.Center){
                    if(i==model.wall) Icon(Ic.Check,null,tint=Cyan)
                }
                Text(wallNames[i],color=if(i==model.wall) Cyan else Ice,fontSize=13.sp,maxLines=1)
            }
        }
    }
    Label("COLOR")
    FlowRow(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        accents.forEachIndexed{ i,c->
            Box(Modifier.size(52.dp).background(c,androidx.compose.foundation.shape.CircleShape)
                .border(if(i==model.accent) 3.dp else 0.dp,Ice,androidx.compose.foundation.shape.CircleShape)
                .action(androidx.compose.foundation.shape.CircleShape){model.pickAccent(i)},
                contentAlignment=androidx.compose.ui.Alignment.Center){
                if(i==model.accent) Icon(Ic.Check,accentNames[i],tint=Ink)
            }
        }
    }
}

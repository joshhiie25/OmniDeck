package org.omnideck.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray

internal data class MenuTrack(val uri:String,val title:String)
internal fun readMusicTracks(json:String?):List<MenuTrack>{
    val entries=runCatching{JSONArray(json.orEmpty())}.getOrNull() ?: return emptyList()
    return (0 until entries.length()).mapNotNull{index->
        val row=entries.optJSONObject(index) ?: return@mapNotNull null
        val uri=row.optString("uri").takeIf{it.startsWith("content:")} ?: return@mapNotNull null
        MenuTrack(uri,row.optString("title").ifBlank{"Pista importada"})
    }.distinctBy{it.uri}
}

@Composable internal fun MusicSettings(model:LibraryModel){
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(),model::addMusic)
    val context=LocalContext.current
    val included=remember(context){bundledMusic(context).keys}
    val custom=model.importedMusic.firstOrNull{it.uri==model.customMusic}
    val enabled=custom!=null || model.musicTrack in included
    val shape=RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().background(Panel,shape).border(1.dp,Stroke,shape).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Icon(Ic.MusicNote,null,tint=Cyan)
            Column(Modifier.weight(1f)){
                Text(custom?.title ?: if(enabled)"Pista "+model.musicTrack else "Música desactivada",
                    color=Ice,fontSize=18.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text("Música del menú",color=Muted,fontSize=13.sp)
            }
            Switch(checked=enabled,onCheckedChange={enable->
                val firstIncluded=included.firstOrNull()
                val firstImported=model.importedMusic.firstOrNull()
                when{
                    !enable->model.selectMusic(0)
                    firstIncluded!=null->model.selectMusic(firstIncluded)
                    firstImported!=null->model.chooseMusic(firstImported)
                    else->importer.launch(arrayOf("audio/*"))
                }
            })
        }
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Text("Volumen",color=Ice)
            Slider(model.musicVolume,model::updateMusicVolume,Modifier.weight(1f),enabled=enabled)
            Text("${(model.musicVolume*100).toInt()}%",color=Cyan)
        }
    }
    if(included.isNotEmpty()){
        Label("PISTAS INCLUIDAS")
        for(track in included){
            Option(Ic.MusicNote,"Pista $track","",custom==null && model.musicTrack==track){model.selectMusic(track)}
        }
    }
    Label("MIS PISTAS")
    Command(Ic.Add,"Añadir pistas",primary=false){importer.launch(arrayOf("audio/*"))}
    for(track in model.importedMusic){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Box(Modifier.weight(1f)){
                Option(Ic.AudioFile,track.title,"Del dispositivo",track.uri==model.customMusic){model.chooseMusic(track)}
            }
            Tool(Ic.RemoveCircleOutline,"Quitar ${track.title}"){model.removeMusic(track)}
        }
    }
}

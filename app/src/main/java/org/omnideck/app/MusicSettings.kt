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
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray

internal data class MenuTrack(val uri:String,val title:String,val artist:String="")
internal data class MenuSong(val source:Any,val title:String,val artist:String,val number:Int?=null)

internal fun nextMenuSong(size:Int,current:Int,direction:Int):Int?{
    if(size==0)return null
    if(current !in 0 until size)return if(direction<0)size-1 else 0
    return Math.floorMod(current+direction,size)
}

internal fun shuffledMenuOrder(sources:List<Any>,current:Any?):List<Any>{
    val remaining=sources.filterNot{it==current}.shuffled()
    return if(current in sources)remaining+listOfNotNull(current) else remaining
}

internal fun readMusicTracks(json:String?):List<MenuTrack>{
    val entries=runCatching{JSONArray(json.orEmpty())}.getOrNull() ?: return emptyList()
    return (0 until entries.length()).mapNotNull{index->
        val row=entries.optJSONObject(index) ?: return@mapNotNull null
        val uri=row.optString("uri").takeIf{it.startsWith("content:")} ?: return@mapNotNull null
        MenuTrack(uri,row.optString("title").ifBlank{"Pista importada"},row.optString("artist"))
    }.distinctBy{it.uri}
}

@Composable internal fun SpinningRecord(size:Dp,playing:Boolean){
    val angle=if(playing){
        val turn=rememberInfiniteTransition(label="Disco")
        val rotation by turn.animateFloat(0f,360f,
            infiniteRepeatable(tween(2200,easing=LinearEasing)),label="Giro")
        rotation
    }else 0f
    val accent=Cyan
    val line=Stroke
    Canvas(Modifier.size(size).background(Ink,CircleShape).border(1.dp,accent.copy(.48f),CircleShape).rotate(angle)){
        val r=this.size.minDimension/2
        for(fraction in listOf(.53f,.68f,.83f)){
            drawCircle(line,r*fraction,style=androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        }
        drawLine(accent.copy(.7f),center+Offset(r*.47f,0f),center+Offset(r*.82f,0f),2.dp.toPx())
        drawCircle(accent,r*.32f)
        drawCircle(line,r*.10f)
    }
}

@Composable internal fun MusicSettings(model:LibraryModel){
    val importer=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(),model::addMusic)
    val included=model.menuPlaylist.filter{it.number!=null}
    val song=model.currentSong
    val enabled=song!=null
    val shape=RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().background(Panel,shape).border(1.dp,Stroke,shape).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            SpinningRecord(56.dp,model.musicPlaying)
            Column(Modifier.weight(1f)){
                Text(song?.title ?: "Música desactivada",color=Ice,fontSize=18.sp,
                    fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(song?.artist?.ifBlank{"Mis pistas"} ?: "Música del menú",color=Muted,fontSize=13.sp,
                    maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            Switch(checked=enabled,onCheckedChange={enable->
                if(!enable)model.selectMusic(0)
                else if(model.menuPlaylist.isNotEmpty())model.stepMusic(1)
                else importer.launch(arrayOf("audio/*"))
            })
        }
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            IconButton(onClick={model.stepMusic(-1)},enabled=enabled){Icon(Ic.SkipPrevious,"Pista anterior")}
            IconButton(onClick={model.stepMusic(1)},enabled=enabled){Icon(Ic.SkipNext,"Siguiente pista")}
            Text(if(model.musicShuffle)"Aleatorio" else "En orden",Modifier.weight(1f),
                color=Muted,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Tool(Ic.Repeat,"En orden",active=!model.musicShuffle){model.updateMusicOrder(false)}
            Tool(Ic.Shuffle,"Aleatorio",active=model.musicShuffle){model.updateMusicOrder(true)}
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
            Option(Ic.MusicNote,track.title,"",song==track){track.number?.let(model::selectMusic)}
        }
    }
    Label("MIS PISTAS")
    Command(Ic.Add,"Añadir pistas",primary=false){importer.launch(arrayOf("audio/*"))}
    for(track in model.importedMusic){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Box(Modifier.weight(1f)){
                Option(Ic.AudioFile,track.title,track.artist,track.uri==song?.source){model.chooseMusic(track)}
            }
            Tool(Ic.RemoveCircleOutline,"Quitar ${track.title}"){model.removeMusic(track)}
        }
    }
}

package org.omnideck.app

import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay

@Composable internal fun GameVideo(model:LibraryModel,gameId:String,onPlaying:(Boolean)->Unit){
    val video=model.videos[gameId] ?: return
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Label("VIDEO")
        key(video){VideoPreview(video,onPlaying)}
    }
}

@Composable private fun VideoPreview(uri:String,onPlaying:(Boolean)->Unit){
    val context=LocalContext.current
    val notify by rememberUpdatedState(onPlaying)
    val playback=remember{VideoPlayback()}
    var fullscreen by remember{mutableStateOf(false)}
    DisposableEffect(uri){
        playback.open(context,uri)
        onDispose{playback.close();notify(false)}
    }
    LifecycleResumeEffect(playback){
        onPauseOrDispose{playback.pause()}
    }
    LaunchedEffect(playback.playing){notify(playback.playing)}
    LaunchedEffect(playback.playing){
        while(playback.playing){
            playback.refreshPosition()
            delay(240)
        }
    }
    if(fullscreen){
        Dialog(onDismissRequest={fullscreen=false},properties=DialogProperties(
            usePlatformDefaultWidth=false,decorFitsSystemWindows=false)){
            val view=LocalView.current
            DisposableEffect(view){
                val window=(view.parent as? DialogWindowProvider)?.window
                if(window!=null)WindowCompat.getInsetsController(window,view).hide(WindowInsetsCompat.Type.systemBars())
                onDispose{}
            }
            VideoFrame(playback,Modifier.fillMaxSize(),true){fullscreen=false}
        }
    }else{
        VideoFrame(playback,Modifier.widthIn(max=860.dp).fillMaxWidth().aspectRatio(16f/9)
            .clip(RoundedCornerShape(16.dp)),false){fullscreen=true}
    }
}

@Composable private fun VideoFrame(playback:VideoPlayback,modifier:Modifier,full:Boolean,expand:()->Unit){
    BoxWithConstraints(modifier.background(Color.Black),contentAlignment=Alignment.Center){
        val ratio=playback.aspect
        val frame=if(maxWidth/maxHeight>ratio)Modifier.fillMaxHeight().width(maxHeight*ratio)
            else Modifier.fillMaxWidth().height(maxWidth/ratio)
        if(!playback.failed)AndroidView(factory={context->
            TextureView(context).apply{
                surfaceTextureListener=object:TextureView.SurfaceTextureListener{
                    override fun onSurfaceTextureAvailable(texture:SurfaceTexture,w:Int,h:Int){playback.attach(texture)}
                    override fun onSurfaceTextureSizeChanged(texture:SurfaceTexture,w:Int,h:Int){}
                    override fun onSurfaceTextureUpdated(texture:SurfaceTexture){}
                    override fun onSurfaceTextureDestroyed(texture:SurfaceTexture):Boolean{
                        playback.detach(texture)
                        return true
                    }
                }
            }
        },modifier=frame)
        if(playback.failed)Text("No se puede reproducir este video.",color=Ice)
        else if(!playback.ready)CircularProgressIndicator(Modifier.size(30.dp),strokeWidth=2.dp)
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(.72f)).padding(8.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            if(playback.ready){
                Tool(if(playback.playing) Ic.Pause else Ic.PlayArrow,
                    if(playback.playing) "Pausar video" else "Reproducir video",size=40){
                    if(playback.playing)playback.pause() else playback.play()
                }
                if(playback.duration>0)Slider(value=playback.position.toFloat(),
                    valueRange=0f..playback.duration.toFloat(),onValueChange={playback.seek(it.toInt())},
                    modifier=Modifier.weight(1f))
                else Spacer(Modifier.weight(1f))
            }else Spacer(Modifier.weight(1f))
            if(full || !playback.failed)Tool(if(full) Ic.FullscreenExit else Ic.Fullscreen,
                if(full) "Salir de pantalla completa" else "Pantalla completa",size=40,onClick=expand)
        }
    }
}

private class VideoPlayback {
    private var player:MediaPlayer?=null
    private var texture:SurfaceTexture?=null
    private var surface:Surface?=null
    var ready by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var playing by mutableStateOf(false)
        private set
    var duration by mutableIntStateOf(0)
        private set
    var position by mutableIntStateOf(0)
        private set
    var aspect by mutableFloatStateOf(16f/9)
        private set

    fun open(context:android.content.Context,uri:String){
        val media=MediaPlayer()
        player=media
        try{
            media.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
            media.setDataSource(context,uri.toUri())
            media.setSurface(surface)
            media.setOnPreparedListener{mp->duration=mp.duration.coerceAtLeast(0);ready=true}
            media.setOnVideoSizeChangedListener{_,width,height->
                if(width>0 && height>0)aspect=(width.toFloat()/height).coerceIn(.25f,5f)
            }
            media.setOnCompletionListener{playing=false;position=duration}
            media.setOnErrorListener{_,_,_->ready=false;playing=false;failed=true;true}
            media.prepareAsync()
        }catch(_:Exception){failed=true;close()}
    }

    fun attach(next:SurfaceTexture){
        surface?.release()
        texture=next
        surface=Surface(next)
        runCatching{player?.setSurface(surface)}
    }

    fun detach(old:SurfaceTexture){
        if(texture!==old)return
        runCatching{player?.setSurface(null)}
        surface?.release()
        surface=null
        texture=null
    }

    fun play(){
        if(!ready)return
        runCatching{
            if(duration>0 && position>=duration)seek(0)
            player?.start()
            playing=true
        }.onFailure{failed=true;playing=false}
    }

    fun pause(){
        if(!playing)return
        runCatching{player?.pause()}
        playing=false
        refreshPosition()
    }

    fun seek(value:Int){
        if(!ready)return
        position=value.coerceIn(0,duration)
        runCatching{player?.seekTo(position)}
    }

    fun refreshPosition(){
        if(ready)runCatching{player?.currentPosition?.let{position=it.coerceIn(0,duration)}}
    }

    fun close(){
        playing=false
        ready=false
        player?.release()
        player=null
        surface?.release()
        surface=null
        texture=null
    }
}

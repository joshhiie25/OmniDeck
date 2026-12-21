package org.omnideck.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.core.net.toUri
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

internal fun bundledMusic(context: Context): Map<Int, Int> =
    (1..4).mapNotNull { track ->
        val id = context.resources.getIdentifier("pista_$track", "raw", context.packageName)
        if (id == 0) null else track to id
    }.toMap()

@Composable
internal fun MenuMusic(model:LibraryModel,pausedForVideo:Boolean=false){
    val context=LocalContext.current
    val song=model.currentSong
    val looping=model.menuPlaylist.size==1
    val music=remember(context){MenuPlayback(context){model.stepMusic(1)}}
    SideEffect{music.volume=model.musicVolume}
    LifecycleResumeEffect(song,looping,pausedForVideo){
        model.musicPlaying=when{
            song==null->{music.stop();false}
            pausedForVideo->{music.pause(180);false}
            else->music.play(song,looping)
        }
        onPauseOrDispose{
            model.musicPlaying=false
            music.pause(450)
        }
    }
    DisposableEffect(music){onDispose{music.close()}}
}

private class MenuPlayback(private val context:Context,private val advance:()->Unit){
    private class Playback(val resource:Any,val player:MediaPlayer){
        var gain=0f
        var animation:ValueAnimator?=null
    }

    private val sessions=mutableSetOf<Playback>()
    private var current:Playback?=null
    private var lastSong:Any?=null
    private var active=false
    var volume=.35f
        set(value){
            field=value
            sessions.forEach{it.player.setVolume(it.gain*value,it.gain*value)}
        }

    fun play(song:MenuSong,looping:Boolean):Boolean{
        val resource=song.source
        val previous=current
        if(previous?.resource==resource){
            active=true
            previous.player.isLooping=looping
            if(!previous.player.isPlaying)previous.player.start()
            fade(previous,1f,850)
            return true
        }
        stop(clearSong=false)
        val player=runCatching{
            when(resource){
                is String->MediaPlayer.create(context,resource.toUri())
                is Int->MediaPlayer.create(context,resource)
                else->null
            }
        }.getOrNull() ?: run{deckNotice("No se pudo reproducir la pista.");return false}
        val playback=Playback(resource,player)
        sessions.add(playback)
        current=playback
        player.isLooping=looping
        player.setOnCompletionListener{
            if(active && current===playback)advance()
        }
        player.setVolume(0f,0f)
        if(runCatching{player.start()}.isFailure){
            release(playback)
            deckNotice("No se pudo reproducir la pista.")
            return false
        }
        active=true
        fade(playback,1f,850)
        if(lastSong!=resource){
            android.os.Handler(android.os.Looper.getMainLooper()).post{
                if(active && current===playback)deckMusicNotice(song)
            }
        }
        lastSong=resource
        return true
    }

    fun stop(clearSong:Boolean=true){
        active=false
        if(clearSong)lastSong=null
        val retiring=current
        current=null
        retiring?.let{fade(it,0f,450)}
    }

    fun pause(duration:Long){
        active=false
        current?.let{fade(it,0f,duration,keep=true)}
    }

    private fun fade(playback:Playback,target:Float,durationMs:Long,keep:Boolean=false){
        playback.animation?.removeAllListeners()
        playback.animation?.cancel()
        playback.animation=ValueAnimator.ofFloat(playback.gain,target).apply{
            duration=durationMs
            addUpdateListener{
                playback.gain=it.animatedValue as Float
                val level=playback.gain*volume
                playback.player.setVolume(level,level)
            }
            addListener(object:AnimatorListenerAdapter(){
                override fun onAnimationEnd(animation:Animator){
                    playback.animation=null
                    if(target==0f){
                        if(keep)playback.player.pause() else release(playback)
                    }
                }
            })
            start()
        }
    }

    private fun release(playback:Playback){
        if(current===playback)current=null
        sessions.remove(playback)
        playback.player.release()
    }

    fun close(){
        for(playback in sessions.toList()){
            playback.animation?.removeAllListeners()
            playback.animation?.cancel()
            release(playback)
        }
    }
}

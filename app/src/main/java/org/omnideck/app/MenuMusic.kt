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
internal fun MenuMusic(track:Int,custom:String?,volume:Float,pausedForVideo:Boolean=false){
    val context=LocalContext.current
    val menuTracks=remember(context){bundledMusic(context)}
    val music=remember(context){MenuPlayback(context)}
    SideEffect{music.volume=volume}
    LifecycleResumeEffect(track,custom,pausedForVideo){
        if(pausedForVideo)music.pauseForVideo() else music.play(custom ?: menuTracks[track])
        onPauseOrDispose{music.fadeOut()}
    }
    DisposableEffect(music){onDispose{music.close()}}
}

private class MenuPlayback(private val context:Context){
    private class Playback(val resource:Any,val player:MediaPlayer){
        var gain=0f
        var animation:ValueAnimator?=null
    }

    private val sessions=mutableSetOf<Playback>()
    private var current:Playback?=null
    var volume=.35f
        set(value){
            field=value
            sessions.forEach{it.player.setVolume(it.gain*value,it.gain*value)}
        }

    fun play(resource:Any?){
        if(resource==null){fadeOut();return}
        val previous=current
        if(previous?.resource==resource){
            if(!previous.player.isPlaying)previous.player.start()
            fade(previous,1f,850)
            return
        }
        fadeOut()
        val player=runCatching{
            when(resource){
                is String->MediaPlayer.create(context,resource.toUri())
                is Int->MediaPlayer.create(context,resource)
                else->null
            }
        }.getOrNull() ?: run{deckNotice("No se pudo reproducir la pista.");return}
        val playback=Playback(resource,player)
        sessions.add(playback)
        current=playback
        player.isLooping=true
        player.setVolume(0f,0f)
        player.start()
        fade(playback,1f,850)
    }

    fun fadeOut(){
        current?.let{fade(it,0f,450)}
    }

    fun pauseForVideo(){
        current?.let{fade(it,0f,180,keep=true)}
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

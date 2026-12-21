package org.omnideck.app

import android.app.Notification
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.SnackbarDuration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest

private data class DeckNotice(
    override val message:String,
    val track:MenuSong?=null
):SnackbarVisuals{
    override val actionLabel:String?=null
    override val withDismissAction=false
    override val duration=SnackbarDuration.Short
}

private val notices=MutableSharedFlow<DeckNotice>(extraBufferCapacity=8,onBufferOverflow=BufferOverflow.DROP_OLDEST)
internal fun deckNotice(message:String){notices.tryEmit(DeckNotice(message))}
internal fun deckMusicNotice(track:MenuSong){notices.tryEmit(DeckNotice(track.title,track))}

@Composable internal fun DeckNoticeLayer(content:@Composable ()->Unit){
    val state=remember{SnackbarHostState()}
    LaunchedEffect(state){notices.collectLatest{state.showSnackbar(it)}}
    Box(Modifier.fillMaxSize()){
        content()
        SnackbarHost(state,Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(16.dp)){data->
            val shape=RoundedCornerShape(14.dp)
            Row(Modifier.widthIn(max=520.dp).background(Panel,shape).border(1.dp,Stroke,shape)
                .padding(horizontal=16.dp,vertical=12.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                val track=(data.visuals as? DeckNotice)?.track
                if(track==null){
                    Icon(Ic.Info,null,tint=Cyan)
                    Text(data.visuals.message,color=Ice)
                }else{
                    SpinningRecord(36.dp,true)
                    Column{
                        Text(track.title,color=Ice,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                        Text(track.artist.ifBlank{"Mis pistas"},color=Muted,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Conserva las interacciones nativas de Android y la identidad visual de OmniDeck. */
internal fun deckNotification(context:Context,channel:String)=Notification.Builder(context,channel)
    .setSmallIcon(R.drawable.notification_deck)
    .setColor(accents[context.getSharedPreferences("deck",Context.MODE_PRIVATE)
        .getInt("accent",0).coerceIn(accents.indices)].toArgb())

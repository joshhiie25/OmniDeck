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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest

private val notices=MutableSharedFlow<String>(extraBufferCapacity=8,onBufferOverflow=BufferOverflow.DROP_OLDEST)
internal fun deckNotice(message:String){notices.tryEmit(message)}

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
                Icon(Ic.Info,null,tint=Cyan)
                Text(data.visuals.message,color=Ice)
            }
        }
    }
}

/** Conserva las interacciones nativas de Android y la identidad visual de OmniDeck. */
internal fun deckNotification(context:Context,channel:String)=Notification.Builder(context,channel)
    .setSmallIcon(R.drawable.notification_deck)
    .setColor(accents[context.getSharedPreferences("deck",Context.MODE_PRIVATE)
        .getInt("accent",0).coerceIn(accents.indices)].toArgb())

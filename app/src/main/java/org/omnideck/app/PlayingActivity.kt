package org.omnideck.app

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.view.Display
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

/** Se queda en la segunda pantalla mientras un emulador externo ocupa la principal. */
class PlayingActivity:ComponentActivity() {
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        immersive()
        current=this
        val title=intent.getStringExtra("title").orEmpty()
        val system=intent.getStringExtra("system").orEmpty()
        val cover=intent.getStringExtra("cover")
        val emulator=intent.getStringExtra("emulator").orEmpty()
        val details=intent.getStringExtra("details")
        setContent{ DeckTheme{
            PlayingPanel(title,system,cover,emulator,details){
                ExternalReturn.restore(this@PlayingActivity,intent.getIntExtra("mainDisplay",Display.DEFAULT_DISPLAY))
            }
        }}
    }
    override fun onDestroy(){if(current===this)current=null;super.onDestroy()}
    companion object {
        var current:PlayingActivity?=null
        /** Abre la ficha en la segunda pantalla, si existe. Debe llamarse con OmniDeck en primer plano. */
        fun show(ctx:Context,game:Game,details:String?,emulator:String,main:Int,display:Int){
            runCatching{
                ctx.startActivity(Intent(ctx,PlayingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                    .putExtra("title",game.title).putExtra("system",systems[game.system] ?: game.system).putExtra("cover",game.cover)
                    .putExtra("emulator",emulator).putExtra("details",details).putExtra("mainDisplay",main),
                    ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle())
            }
        }
    }
}

@Composable internal fun PlayingPanel(title:String,system:String,cover:String?,emulator:String,details:String?=null,onReturn:()->Unit){
    val start=remember{SystemClock.elapsedRealtime()}
    var now by remember{mutableLongStateOf(start)}
    LaunchedEffect(Unit){while(true){delay(1000);now=SystemClock.elapsedRealtime()}}
    val seconds=(now-start)/1000
    Row(Modifier.fillMaxSize().background(Panel).safeDrawingPadding().padding(18.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(18.dp)){
        AsyncImage(cover,title,Modifier.weight(.4f).fillMaxHeight().clip(RoundedCornerShape(16.dp)),contentScale=ContentScale.Fit,
            placeholder=painterResource(R.drawable.brand),error=painterResource(R.drawable.brand))
        Column(Modifier.weight(.6f),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Label("JUGANDO   /   "+system)
            Text(title,color=Ice,fontSize=23.sp,fontWeight=FontWeight.Bold,maxLines=2)
            Text("%d:%02d:%02d".format(seconds/3600,seconds/60%60,seconds%60),color=Cyan,fontSize=18.sp,fontWeight=FontWeight.Bold)
            Text(emulator,color=Muted,fontSize=14.sp,maxLines=1)
            Command(Ic.PlayArrow,"Volver a OmniDeck",compact=true,onClick=onReturn)
            if(!details.isNullOrBlank())Text(details,color=Muted,fontSize=13.sp,maxLines=3)
        }
    }
}

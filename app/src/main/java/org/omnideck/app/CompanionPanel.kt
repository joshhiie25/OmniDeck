package org.omnideck.app

import android.app.Presentation
import android.hardware.display.DisplayManager
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

@Composable private fun PanelTile(icon:androidx.compose.ui.graphics.vector.ImageVector,label:String,
    modifier:Modifier,active:Boolean,progress:@Composable ()->Unit={},click:()->Unit){
    val shape=RoundedCornerShape(20.dp)
    val tint by animateColorAsState(if(active) Cyan else Ice,label="Sección")
    val fill by animateColorAsState(if(active) Cyan.copy(.15f) else Panel,label="Fondo de sección")
    Column(modifier.clip(shape).background(fill)
        .border(if(active) 2.dp else 1.dp,if(active) tint else Stroke,shape)
        .semantics{selected=active}.clickable(role=Role.Tab,onClick=click),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterVertically)){
        Icon(icon,null,Modifier.size(30.dp),tint=tint)
        Text(label,color=tint,fontSize=13.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
        progress()
    }
}

@Composable internal fun CompanionPanel(model:LibraryModel,page:Int,profile:Boolean,goto:(Int)->Unit,openProfile:()->Unit){
    val host=LocalActivity.current as? MainActivity ?: return
    DeckPresentation(host){
        val tiles=listOf(
            Triple(Ic.GridView,"Biblioteca",0),
            Triple(Ic.Star,"Favoritos",1),
            Triple(Ic.History,"Recientes",2),
            Triple(Ic.Settings,"Ajustes",3),
            Triple(Ic.CloudDownload,"Descargas",4),
            Triple(Ic.Face,"Perfil",-1)
        )
        Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(wallColors))
            .safeDrawingPadding().padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            for(row in tiles.chunked(3)){
                Row(Modifier.fillMaxWidth().weight(1f),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    for((icon,label,index) in row){
                        PanelTile(icon,label,Modifier.weight(1f).fillMaxHeight(),
                            active=if(index<0)profile else page==index && !profile,
                            progress={
                                if(index==4){
                                    val percentages=buildList{
                                        addAll(emulatorDownloadPercentages())
                                        model.downloading?.takeIf{model.fetchTotal>0}?.let{add(it*100/model.fetchTotal)}
                                        if(model.artStatus!=null && model.artTotal>0)add(model.artDone*100/model.artTotal)
                                        model.videoTransfer?.let{add(it.second)}
                                        if(updateState.busy && updateState.info!=null)add(updateState.pct)
                                    }
                                    if(percentages.isNotEmpty()){
                                        val known=percentages.filterNotNull()
                                        val percent=known.takeIf{it.size==percentages.size}?.average()?.toInt()
                                        Text(if(percent==null)"Descargando…" else "$percent%",color=Cyan,fontSize=12.sp)
                                        Box(Modifier.fillMaxWidth(.75f)){
                                            if(percent==null)androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth(),color=Cyan)
                                            else DownloadProgress(percent)
                                        }
                                    }
                                }
                            }){
                            if(index<0)openProfile() else goto(index)
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun SetupSecondary(host:MainActivity,screen:Int,completed:Set<Int> = emptySet()){
    DeckPresentation(host){SetupCompanionContent(screen,completed)}
}

internal fun DisplayManager.deckDisplay(host:ComponentActivity)=
    getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        .firstOrNull{it.isValid && it.displayId!=host.window.decorView.display?.displayId}

@Composable internal fun hasDeckDisplay(host:ComponentActivity):Boolean {
    val manager=remember(host){host.getSystemService(DisplayManager::class.java)}
    var available by remember(manager,host){mutableStateOf(manager.deckDisplay(host)!=null)}
    DisposableEffect(manager,host){
        val listener=object:DisplayManager.DisplayListener{
            override fun onDisplayAdded(id:Int){refresh()}
            override fun onDisplayRemoved(id:Int){refresh()}
            override fun onDisplayChanged(id:Int){refresh()}
            private fun refresh(){available=manager.deckDisplay(host)!=null}
        }
        manager.registerDisplayListener(listener,null)
        available=manager.deckDisplay(host)!=null
        onDispose{manager.unregisterDisplayListener(listener)}
    }
    return available
}

@Composable internal fun DeckPresentation(host:ComponentActivity,content:@Composable ()->Unit){
    val latestContent by rememberUpdatedState(content)
    val manager=remember(host){host.getSystemService(DisplayManager::class.java)}
    DisposableEffect(host,manager){
        var presentation:Presentation?=null
        fun close(){presentation?.dismiss();presentation=null}
        fun show(){
            if(presentation?.isShowing==true)return
            val display=manager.deckDisplay(host) ?: return
            val panel=Presentation(host,display)
            panel.window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            panel.window?.decorView?.let{
                it.setViewTreeLifecycleOwner(host)
                it.setViewTreeSavedStateRegistryOwner(host)
            }
            panel.setContentView(ComposeView(panel.context).apply{
                setContent{DeckTheme{latestContent()}}
            })
            try{panel.show();presentation=panel}catch(_:WindowManager.InvalidDisplayException){panel.dismiss()}
        }
        val listener=object:DisplayManager.DisplayListener{
            override fun onDisplayAdded(id:Int){
                if(host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))show()
            }
            override fun onDisplayRemoved(id:Int){
                if(presentation?.display?.displayId==id)close()
                if(host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))show()
            }
            override fun onDisplayChanged(id:Int){
                if(presentation?.display?.isValid==false)close()
                if(host.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))show()
            }
        }
        val observer=LifecycleEventObserver{_,event->
            when(event){
                Lifecycle.Event.ON_RESUME->show()
                Lifecycle.Event.ON_PAUSE->close()
                else->Unit
            }
        }
        manager.registerDisplayListener(listener,null)
        host.lifecycle.addObserver(observer)
        onDispose{
            host.lifecycle.removeObserver(observer)
            manager.unregisterDisplayListener(listener)
            close()
        }
    }
}

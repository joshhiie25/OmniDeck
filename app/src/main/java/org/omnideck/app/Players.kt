package org.omnideck.app

import android.hardware.input.InputManager
import android.content.SharedPreferences
import android.view.InputDevice
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.input.key.*
import androidx.compose.ui.focus.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.Icon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Botones de la consola (bit del núcleo) con el botón físico que los activa por omisión. */
internal val consoleButtons=listOf(Triple("A",256,KeyEvent.KEYCODE_BUTTON_A),Triple("B",1,KeyEvent.KEYCODE_BUTTON_B),
    Triple("X",512,KeyEvent.KEYCODE_BUTTON_X),Triple("Y",2,KeyEvent.KEYCODE_BUTTON_Y),Triple("L",1024,KeyEvent.KEYCODE_BUTTON_L1),
    Triple("R",2048,KeyEvent.KEYCODE_BUTTON_R1),Triple("Start",8,KeyEvent.KEYCODE_BUTTON_START),Triple("Select",4,KeyEvent.KEYCODE_BUTTON_SELECT))
/** «bit=tecla,bit=tecla» → bit a tecla; ignora lo mal formado. */
internal fun parseKeymap(s:String):Map<Int,Int> = s.split(',').mapNotNull{ p -> p.split('=').let{ it.getOrNull(0)?.toIntOrNull()?.let{b->it.getOrNull(1)?.toIntOrNull()?.let{k->b to k}} } }.toMap()
internal fun keymapString(m:Map<Int,Int>)=m.entries.joinToString(","){"${it.key}=${it.value}"}
internal fun keyName(code:Int)=KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_BUTTON_").removePrefix("KEYCODE_")

internal fun playerKeymap(prefs:SharedPreferences,player:Int)=
    parseKeymap((prefs.getString("keymap:$player",null) ?: prefs.getString("keymap","")).orEmpty())

@Composable private fun ButtonMap(player:Int){
    val ctx=LocalContext.current
    val prefs=remember{ctx.getSharedPreferences("deck",android.content.Context.MODE_PRIVATE)}
    var map by remember(player){mutableStateOf(playerKeymap(prefs,player))}
    var editing by remember(player){mutableStateOf<Pair<String,Int>?>(null)}
    fun save(m:Map<Int,Int>){map=m;prefs.edit().putString("keymap:$player",keymapString(m)).apply()}
    for((name,bit,def) in consoleButtons)
        Option(Ic.SportsEsports,"Botón $name",keyName(map[bit] ?: def)+if(bit in map) " · cambiado" else ""){editing=name to bit}
    if(map.isNotEmpty()) Option(Ic.Refresh,"Restablecer botones",""){save(emptyMap())}
    editing?.let{(name,bit)->
        val focus=remember{FocusRequester()}
        Dialog(onDismissRequest={editing=null}){
            Column(Modifier.background(Rail,androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).padding(28.dp)
                .focusRequester(focus).focusable().onPreviewKeyEvent{ev->
                    val k=ev.nativeKeyEvent.keyCode
                    if(ev.type==KeyEventType.KeyUp && k !in listOf(KeyEvent.KEYCODE_BUTTON_MODE,KeyEvent.KEYCODE_BACK,KeyEvent.KEYCODE_ESCAPE)){
                        // un botón físico solo sirve a una acción: la que lo tenía recibe el anterior de esta (intercambio)
                        val old=map[bit] ?: consoleButtons.first{it.second==bit}.third
                        val other=consoleButtons.firstOrNull{it.second!=bit && (map[it.second] ?: it.third)==k}
                        save(map+(bit to k)+listOfNotNull(other?.let{it.second to old}));editing=null
                    }
                    true
                }, verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("Botón $name",fontSize=20.sp,fontWeight=FontWeight.Bold,color=Ice)
                Text("Pulsa el botón del mando que quieres usar.",color=Muted,fontSize=14.sp)
            }
            LaunchedEffect(Unit){focus.requestFocus()}
        }
    }
}

private fun pads():List<String> = InputDevice.getDeviceIds().toList().mapNotNull{InputDevice.getDevice(it)}
    .filter{!it.isVirtual && it.supportsSource(InputDevice.SOURCE_GAMEPAD)}.sortedBy{it.id}.map{it.name}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Choice(options:List<String>,selected:Int,playerIcons:Boolean=false,pick:(Int)->Unit){
    FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        options.forEachIndexed{i,text->
            val on=i==selected
            Row(Modifier.background(if(on)Cyan.copy(.16f) else Glass,CircleShape).border(1.dp,if(on)Cyan else Stroke,CircleShape)
                .action(CircleShape){pick(i)}.padding(horizontal=16.dp,vertical=10.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                if(playerIcons)Icon(Ic.SportsEsports,null,Modifier.size(18.dp),tint=if(on)Cyan else Muted)
                Text(text,color=if(on)Cyan else Ice,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
            }
        }
    }
}

@Composable fun ProfilePage(model:LibraryModel){
    val ctx=LocalContext.current
    var tab by rememberSaveable{mutableIntStateOf(0)}
    var list by remember{mutableStateOf(pads())}
    DisposableEffect(ctx){
        val manager=ctx.getSystemService(InputManager::class.java)
        val listener=object:InputManager.InputDeviceListener{
            override fun onInputDeviceAdded(id:Int){list=pads()}
            override fun onInputDeviceRemoved(id:Int){list=pads()}
            override fun onInputDeviceChanged(id:Int){list=pads()}
        }
        manager.registerInputDeviceListener(listener,null)
        onDispose{manager.unregisterInputDeviceListener(listener)}
    }
    var player by rememberSaveable{mutableIntStateOf(0)}
    Choice(listOf("Perfil","Jugadores"),tab){tab=it}
    val entrance=screenEntrance(tab)
    Box(Modifier.fillMaxWidth().clipToBounds().then(entrance)){
        Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
            when(tab){
                0->{
                    ProfileCard{AvatarPicker(model)}
                    ProfileCard{
                        Label("LOGROS")
                        val who=Secrets.get(ctx,Secrets.RA_USER).takeIf{Secrets.has(ctx,Secrets.RA_TOKEN)}
                        Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
                            androidx.compose.material3.Icon(Ic.EmojiEvents,null,tint=Cyan)
                            Column(verticalArrangement=Arrangement.spacedBy(3.dp)){
                                Text("RetroAchievements",color=Ice,fontWeight=FontWeight.SemiBold)
                                Text(who?.let{"Conectado como $it"} ?: "Conecta tu cuenta en Ajustes → Portadas y medios.",
                                    color=Muted,fontSize=13.sp)
                            }
                        }
                    }
                }
                1->ProfileCard{
                    Label("JUGADORES")
                    Choice(listOf("1","2","3","4"),model.players-1,playerIcons=true){model.savePlayers(it+1)}
                    val activePlayer=player.coerceIn(0,model.players-1)
                    Label("CONFIGURAR JUGADOR")
                    Choice(List(model.players){"Jugador ${it+1}"},activePlayer,playerIcons=true){player=it}
                    val name=list.getOrNull(activePlayer)
                    Text(name ?: "Esperando mando",color=Muted,fontSize=14.sp)
                    if(activePlayer==0){
                        Label("CONTROLES EN PANTALLA")
                        Choice(listOf("Automático","Siempre","Nunca"),model.overlay){model.saveOverlay(it)}
                    }
                    Label("BOTONES DEL MANDO · NÚCLEOS INTEGRADOS")
                    ButtonMap(activePlayer)
                }
            }
        }
    }
}

@Composable private fun ProfileCard(content:@Composable ColumnScope.()->Unit){
    val shape=RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().background(Glass,shape).border(1.dp,Stroke,shape).padding(16.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
}

@Composable fun Avatar(value:String,size:Dp,modifier:Modifier=Modifier){
    val shape=CircleShape
    Box(modifier.size(size).clip(shape).background(Glass),contentAlignment=Alignment.Center){
        if(value.startsWith("f:"))AnimatedAvatarImage(java.io.File(value.removePrefix("f:")),Modifier.fillMaxSize())
        else androidx.compose.material3.Icon(Ic.Person,null,Modifier.size(size*.55f),tint=Muted)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun AvatarPicker(model:LibraryModel){
    var choosing by remember{mutableStateOf(false)}
    var preview by remember{mutableStateOf(false)}
    val gallery=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null)model.setAvatarFile(uri)
    }
    val file=model.avatar.takeIf{it.startsWith("f:")}?.let{java.io.File(it.removePrefix("f:"))}
    Label("IMAGEN DE PERFIL")
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){
        Avatar(model.avatar,112.dp,Modifier.clip(CircleShape).combinedClickable(
            onClickLabel="Cambiar imagen",onLongClickLabel="Ampliar imagen",
            onLongClick=if(file==null)null else {{preview=true}},onClick={choosing=true}))
        Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
            Command(Ic.Image,"Cambiar imagen",compact=true,primary=false){choosing=true}
            Tool(Ic.FolderOpen,"Abrir galería",size=36){gallery.launch("image/*")}
        }
    }
    if(choosing)AvatarCollections(model,close={choosing=false})
    if(preview && file!=null)Dialog(onDismissRequest={preview=false},
        properties=DialogProperties(usePlatformDefaultWidth=false)){
        Box(Modifier.fillMaxWidth(.88f).widthIn(max=420.dp).heightIn(max=420.dp).aspectRatio(1f)
            .clip(RoundedCornerShape(22.dp)).background(Panel)){
            AnimatedAvatarImage(file,Modifier.matchParentSize(),ContentScale.Fit)
            Tool(Ic.Close,"Cerrar imagen",Modifier.align(Alignment.TopEnd).padding(8.dp)){preview=false}
        }
    }
}

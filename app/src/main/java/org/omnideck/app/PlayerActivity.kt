package org.omnideck.app

import android.hardware.input.InputManager
import android.app.Presentation
import android.hardware.display.DisplayManager
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.Icons
import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import android.view.Window
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs

private fun axis(x:Float,y:Float):Int =
    (if(x<-.36f) 64 else if(x>.36f) 128 else 0) or (if(y<-.36f) 16 else if(y>.36f) 32 else 0)

class PlayerActivity:ComponentActivity(),InputManager.InputDeviceListener {
    private lateinit var pixels:Pixels
    private val ratio get()=displayRatio(pixels.frame)
    private val md get()=intent.getStringExtra("system")=="MD"
    private val ps1 get()=intent.getStringExtra("system")=="PS1"
    private val snes get()=intent.getStringExtra("system")=="SNES" || md || ps1
    /** GBA y SNES usan L y R, así que R1 ya no pausa. */
    private val shoulders get()=snes || intent.getStringExtra("system")=="GBA"
    private lateinit var session:Session
    private var paused by mutableStateOf(false)
    private var game by mutableStateOf<Game?>(null)
    private var failure by mutableStateOf<String?>(null)
    private var physical by mutableStateOf(false)
    private var showPad by mutableStateOf(true)
    private var resumed=false
    private var padInit=false
    private var mirror by mutableStateOf<Presentation?>(null)
    private val monitors get() = getSystemService(DisplayManager::class.java)
        .getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        .filter { it.displayId!=window.decorView.display?.displayId }

    private fun duplicate() {
        mirror?.let { it.dismiss(); return }
        val display=monitors.firstOrNull()
        if(display!=null) try {
            val p=Presentation(this,display)
            p.window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            val view=Pixels(p.context,pixels.frame).also{ it.scale=pixels.scale; it.smooth=pixels.smooth }
            view.setBackgroundColor(android.graphics.Color.BLACK)
            // A desktop taskbar can remain visible on a presentation display.
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
                val safe=insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                v.setPadding(safe.left,safe.top,safe.right,safe.bottom)
                insets
            }
            p.setContentView(view)
            p.setOnDismissListener {
                if(mirror===p) {
                    session.second=null
                    mirror=null
                }
            }
            p.show()
            p.window?.let { w ->
                WindowCompat.getInsetsController(w,w.decorView).apply {
                    systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.systemBars())
                }
            }
            mirror=p
            session.second=view
            return
        } catch(_:WindowManager.InvalidDisplayException) {
            // Display may be removed between enumeration and show().
        }
        deckNotice("Pantalla no disponible")
    }

    private fun pause() { paused=true;session.pause() }
    private fun play() { paused=false; if(resumed) session.play() }
    /** Mandos físicos por orden de conexión: el primero es el jugador 1, el segundo el 2, hasta los jugadores elegidos en Ajustes. */
    private var order=emptyList<Int>()
    private val players get()=getSharedPreferences("deck",MODE_PRIVATE).getInt("players",1).coerceIn(1,4)
    private fun playerOf(device:Int):Int=order.indexOf(device).let{if(it in 1 until players)it else 0}
    private fun devices() {
        order=InputDevice.getDeviceIds().filter{ id ->
            val d=InputDevice.getDevice(id)
            d!=null && !d.isVirtual && d.supportsSource(InputDevice.SOURCE_GAMEPAD)
        }.sorted()
        val found=order.isNotEmpty()
        if(found!=physical || !padInit) { padInit=true; physical=found; showPad=when(getSharedPreferences("deck",MODE_PRIVATE).getInt("overlay",0)){1->true;2->false;else->!found} }
    }
    override fun onInputDeviceAdded(deviceId:Int)=devices()
    override fun onInputDeviceRemoved(deviceId:Int) { devices(); if(game!=null) pause() }
    override fun onInputDeviceChanged(deviceId:Int)=devices()

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        immersive()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        pixels=Pixels(this,frameFor(intent.getStringExtra("system")))
        profile(intent.getStringExtra("id").orEmpty(),intent.getStringExtra("system").orEmpty()).let{ pixels.scale=it.scale; pixels.smooth=it.smooth }
        session=Session(pixels,intent.getStringExtra("id").orEmpty(),
            { game=it; if(resumed && !paused) session.play() },{ failure=it },
            ::deckNotice)
        getSystemService(InputManager::class.java).registerInputDeviceListener(this,null)
        devices()
        gameKeys(::handleController)
        setContent {
            DeckTheme { DeckNoticeLayer {
                BackHandler { if(failure!=null || game==null) finish() else if(paused) play() else pause() }
                BoxWithConstraints(Modifier.fillMaxSize().background(Ink).displayCutoutPadding(),contentAlignment=Alignment.Center) {
                    val g=game
                    val wide=maxWidth>maxHeight
                    val w=maxWidth
                    val h=maxHeight
                    if(failure!=null) {
                        Column(Modifier.padding(30.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){
                            Text(failure!!,color=Ice)
                            DeckBackButton{finish()}
                        }
                    } else if(g==null) CircularProgressIndicator()
                    else {
                        val size=if(wide) minOf(if(showPad) w*.52f else w,h*ratio)
                            else minOf(w-18.dp,(h-(if(showPad) minOf(255.dp,h*.43f) else 0.dp)-60.dp)*ratio)
                        val section=if(wide) w*.211f else minOf(w*.45f,h*.26f)
                        val distance=if(wide) 0.dp else if(showPad) maxOf(-(section*.62f),size*.45f+58.dp-h*.5f) else 8.dp
                        AndroidView(factory={pixels},modifier=Modifier.offset(y=distance).width(size.coerceAtLeast(40.dp)).aspectRatio(ratio))
                        if(!paused) Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal=12.dp,vertical=9.dp),
                            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            Tool(Ic.Pause,"Pausa",Modifier.background(Ink.copy(.84f),CircleShape),onClick=::pause)
                            if(!wide) Text(g.title,Modifier.weight(1f),color=Ice,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                            else Spacer(Modifier.weight(1f))
                            Tool(Ic.SportsEsports,"Controles táctiles",Modifier.background(Ink.copy(.84f),CircleShape),
                                active=showPad){showPad=!showPad}
                        }
                        if(showPad && !paused) {
                            val y=if(wide) 8.dp else -(section*.18f)
                            val s=minOf(section,186.dp,if(wide) h*.58f else section)
                            DirectionPad(session,Modifier.align(if(wide) Alignment.CenterStart else Alignment.BottomStart)
                                .offset(x=10.dp,y=y).size(s))
                            FaceButtons(session,snes,md,ps1,Modifier.align(if(wide) Alignment.CenterEnd else Alignment.BottomEnd)
                                .offset(x=(-10).dp,y=y).size(s))
                            val tweak=if(wide) 16.dp else (section+22.dp)
                            Hold("SELECT",4,session,Modifier.align(Alignment.BottomStart).offset(22.dp,-tweak).size(77.dp,36.dp))
                            Hold("START",8,session,Modifier.align(Alignment.BottomEnd).offset((-22).dp,-tweak).size(77.dp,36.dp))
                            if(shoulders){
                                Hold(if(md) "X" else if(ps1) "L1" else "L",1024,session,Modifier.align(Alignment.TopStart).offset(22.dp,70.dp).size(77.dp,36.dp))
                                Hold(if(md) "Z" else if(ps1) "R1" else "R",2048,session,Modifier.align(Alignment.TopEnd).offset((-22).dp,70.dp).size(77.dp,36.dp))
                                if(ps1){
                                    Hold("L2",4096,session,Modifier.align(Alignment.TopStart).offset(22.dp,112.dp).size(77.dp,36.dp))
                                    Hold("R2",8192,session,Modifier.align(Alignment.TopEnd).offset((-22).dp,112.dp).size(77.dp,36.dp))
                                }
                            }
                        }
                        if(paused) {
                            val focus=remember {FocusRequester()}
                            var restart by remember { mutableStateOf(false) }
                            Box(Modifier.fillMaxSize().background(Ink.copy(.89f)),contentAlignment=Alignment.Center) {
                                Column(Modifier.widthIn(max=420.dp).verticalScroll(rememberScrollState()).padding(18.dp),
                                    verticalArrangement=Arrangement.spacedBy(9.dp)){
                                    Label("EN PAUSA   /   "+g.system)
                                    Text(g.title,color=Ice,fontSize=23.sp,fontWeight=FontWeight.Bold)
                                    Command(Ic.PlayArrow,"Continuar",Modifier.fillMaxWidth().focusRequester(focus),onClick=::play)
                                    Command(Ic.Save,"Guardar partida",Modifier.fillMaxWidth(),false){ session.manual(true,::play) }
                                    if(session.saved()) Command(Ic.Restore,"Cargar partida",Modifier.fillMaxWidth(),false){session.manual(false,::play)}
                                    if((mirror!=null || monitors.isNotEmpty())) Command(Ic.Cast,
                                        if(mirror==null) "Duplicar en segunda pantalla" else "Dejar de duplicar",
                                        Modifier.fillMaxWidth(),false){ duplicate(); play() }
                                    Command(Ic.Replay,if(restart) "Confirmar reinicio" else "Reiniciar",Modifier.fillMaxWidth(),false){
                                        if(restart){ session.reset(); play() } else restart=true
                                    }
                                    Command(Icons.AutoMirrored.Rounded.ExitToApp,"Volver al juego seleccionado",Modifier.fillMaxWidth(),false){finish()}
                                }
                            }
                            LaunchedEffect(Unit){ focus.requestFocus() }
                        }
                    }
                }
            } }
        }
        session.start()
    }
    override fun onResume() { super.onResume();resumed=true; if(game!=null && !paused) session.play() }
    override fun onPause() { resumed=false; if(game!=null) pause();super.onPause() }
    override fun onStop(){mirror?.dismiss();super.onStop()}
    override fun onDestroy(){
        getSystemService(InputManager::class.java).unregisterInputDeviceListener(this)
        session.close()
        super.onDestroy()
    }
    override fun dispatchGenericMotionEvent(ev:MotionEvent):Boolean {
        if(!paused && ev.isFromSource(InputDevice.SOURCE_JOYSTICK)){
            fun value(a:Int,b:Int)=ev.getAxisValue(a).let{if(abs(it)>.36f) it else ev.getAxisValue(b)}
            session.stick(axis(value(MotionEvent.AXIS_HAT_X,MotionEvent.AXIS_X),value(MotionEvent.AXIS_HAT_Y,MotionEvent.AXIS_Y)),playerOf(ev.deviceId))
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }
    private fun handleController(ev:KeyEvent,previous:Window.Callback):Boolean {
        if(ev.keyCode in listOfNotNull(KeyEvent.KEYCODE_BUTTON_MODE,KeyEvent.KEYCODE_ESCAPE,if(shoulders) null else KeyEvent.KEYCODE_BUTTON_R1)){
            if(ev.action==KeyEvent.ACTION_UP) { if(paused) play() else pause() }
            return true
        }
        if(paused || failure!=null){
            if(ev.keyCode==KeyEvent.KEYCODE_BUTTON_B && ev.action==KeyEvent.ACTION_UP) { if(failure!=null) finish() else play(); return true }
            if(ev.keyCode==KeyEvent.KEYCODE_BUTTON_A) return previous.dispatchKeyEvent(
                KeyEvent(ev.downTime,ev.eventTime,ev.action,KeyEvent.KEYCODE_DPAD_CENTER,ev.repeatCount,ev.metaState,ev.deviceId,ev.scanCode,ev.flags,ev.source))
            return previous.dispatchKeyEvent(ev)
        }
        val player=playerOf(ev.deviceId)
        remaps[player][ev.keyCode]?.let{session.key(it,ev.action==KeyEvent.ACTION_DOWN,false,player);return true}
        val bit=when(ev.keyCode){
            KeyEvent.KEYCODE_DPAD_UP -> 16
            KeyEvent.KEYCODE_DPAD_DOWN -> 32
            KeyEvent.KEYCODE_DPAD_LEFT -> 64
            KeyEvent.KEYCODE_DPAD_RIGHT -> 128
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_Z, KeyEvent.KEYCODE_DPAD_CENTER -> 256
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_X -> 1
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_START -> 8
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_BUTTON_SELECT -> 4
            KeyEvent.KEYCODE_BUTTON_X -> if(snes) 512 else return previous.dispatchKeyEvent(ev)
            KeyEvent.KEYCODE_BUTTON_Y -> if(snes) 2 else return previous.dispatchKeyEvent(ev)
            KeyEvent.KEYCODE_BUTTON_L2 -> if(ps1) 4096 else if(shoulders) 1024 else return previous.dispatchKeyEvent(ev)
            KeyEvent.KEYCODE_BUTTON_R2 -> if(ps1) 8192 else if(shoulders) 2048 else return previous.dispatchKeyEvent(ev)
            KeyEvent.KEYCODE_BUTTON_L1 -> if(shoulders) 1024 else return previous.dispatchKeyEvent(ev)
            KeyEvent.KEYCODE_BUTTON_R1 -> if(shoulders) 2048 else return previous.dispatchKeyEvent(ev)
            else -> return previous.dispatchKeyEvent(ev)
        }
        // si esa acción se reasignó, el botón original deja de activarla
        if(bit in custom[player] && ev.keyCode in consoleButtons.map{it.third}+listOf(KeyEvent.KEYCODE_BUTTON_L2,KeyEvent.KEYCODE_BUTTON_R2)) return true
        session.key(bit,ev.action==KeyEvent.ACTION_DOWN,false,player)
        return true
    }
    private val custom by lazy{List(4){playerKeymap(getSharedPreferences("deck",MODE_PRIVATE),it)}}
    private val remaps by lazy{custom.map{map->map.entries.associate{it.value to it.key}}}
}

@Composable private fun DirectionPad(s:Session,modifier: Modifier){
    var pressed by remember { mutableIntStateOf(0) }
    Box(modifier.semantics { contentDescription="Cruceta" }.pointerInput(s) {
        awaitEachGesture {
            val first=awaitFirstDown(false)
            var next:PointerInputChange?=first
            try {
                while(next!=null && next.pressed){
                    val pos=next.position
                    pressed=axis(pos.x*2/size.width-1,pos.y*2/size.height-1)
                    s.direction(pressed)
                    next=awaitPointerEvent().changes.firstOrNull {it.id==first.id}
                }
            } finally { s.direction(0); pressed=0 }
        }
    }, contentAlignment=Alignment.Center) {
        val shape=RoundedCornerShape(12.dp)
        Box(Modifier.fillMaxWidth(.34f).fillMaxHeight().background(Surface,shape))
        Box(Modifier.fillMaxHeight(.34f).fillMaxWidth().background(Surface,shape))
        listOf(Triple(Alignment.TopCenter,Ic.KeyboardArrowUp,16),Triple(Alignment.BottomCenter,Ic.KeyboardArrowDown,32),
            Triple(Alignment.CenterStart,Icons.AutoMirrored.Rounded.KeyboardArrowLeft,64),Triple(Alignment.CenterEnd,Icons.AutoMirrored.Rounded.KeyboardArrowRight,128))
            .forEach { (where,icon,bit) ->
                Icon(icon,null,Modifier.align(where).fillMaxSize(.33f),tint=if(pressed and bit!=0) Cyan else Ice)
            }
    }
}

@Composable private fun FaceButtons(s:Session,four:Boolean,md:Boolean,ps1:Boolean,modifier:Modifier){
    Box(modifier) {
        if(four) {
            // Mega Drive: A (izquierda), B (abajo), C (derecha) y Y (arriba); X y Z van en los gatillos.
            Hold(if(ps1) "○" else if(md) "C" else "A",256,s,Modifier.align(Alignment.CenterEnd).fillMaxSize(.36f))
            Hold(if(ps1) "✕" else "B",1,s,Modifier.align(Alignment.BottomCenter).fillMaxSize(.36f))
            Hold(if(ps1) "△" else if(md) "Y" else "X",512,s,Modifier.align(Alignment.TopCenter).fillMaxSize(.36f))
            Hold(if(ps1) "□" else if(md) "A" else "Y",2,s,Modifier.align(Alignment.CenterStart).fillMaxSize(.36f))
            return@Box
        }
        Hold("A",256,s,Modifier.align(Alignment.TopEnd).fillMaxSize(.48f))
        Hold("B",1,s,Modifier.align(Alignment.BottomStart).fillMaxSize(.48f))
    }
}

@Composable private fun Hold(label:String,bit:Int,s:Session,modifier:Modifier) {
    var held by remember { mutableStateOf(false) }
    val tint=if(bit==256) Cyan else if(bit==1) Color(0xffb9a2ff) else Ice
    Box(modifier.clip(CircleShape).background(if(held) tint else tint.copy(.16f))
        .border(1.dp,tint.copy(.6f),CircleShape).pointerInput(s) {
            awaitEachGesture {
                awaitFirstDown(false)
                held=true
                s.key(bit,true,true)
                try { waitForUpOrCancellation() } finally { s.key(bit,false,true); held=false }
            }
        },contentAlignment=Alignment.Center) {
        Text(label,color=if(held) Ink else tint,fontWeight=FontWeight.Bold,fontSize=if(label.length==1) 23.sp else 12.sp)
    }
}


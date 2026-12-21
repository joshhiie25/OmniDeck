package org.omnideck.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage

val accents=listOf(Color(0xff56e5ff),Color(0xff66efb6),Color(0xffffae86),Color(0xffcfadff),
    Color(0xffff8fc7),Color(0xffffd166),Color(0xff7aa7ff),Color(0xffff7a85))
val accentNames=listOf("Cian","Menta","Melocotón","Lavanda","Rosa","Dorado","Azul","Coral")
var Cyan by mutableStateOf(accents.first())
// El orden de los cuatro primeros no cambia: es el índice que ya guardan las instalaciones anteriores.
val walls=listOf(
    listOf(Color(0xff0e1d22),Color(0xff0b1015),Color(0xff0a0c10),Color(0xff0c0b11)),
    listOf(Color(0xff073c35),Color(0xff0a2223),Color(0xff101c20),Color(0xff253421)),
    listOf(Color(0xff522136),Color(0xff2a1a2e),Color(0xff171324),Color(0xff432520)),
    listOf(Color.Black,Color.Black),
    listOf(Color(0xff0a2a52),Color(0xff0a1a33),Color(0xff0b1226),Color(0xff0a1f2e)),
    listOf(Color(0xff2b1b5a),Color(0xff1a1238),Color(0xff120e26),Color(0xff23123a)),
    listOf(Color(0xff3a3f4c),Color(0xff23262f),Color(0xff181a21),Color(0xff12141a)))
val wallNames=listOf("Aurora","Bosque","Atardecer","Negro OLED","Océano","Medianoche","Grafito")
/** Fondo actual y los colores que se derivan de él (barra lateral, paneles); todas las pantallas leen estos valores. */
var wallColors by mutableStateOf(walls.first())
var Rail by mutableStateOf(Color(0xFF0C121E))
var Panel by mutableStateOf(Color(0xFF111826))
fun applyTheme(accent:Int,wall:Int) {
    val a=accent.coerceIn(accents.indices); val w=wall.coerceIn(walls.indices)
    Cyan=accents[a]; wallColors=walls[w]
    val base=walls[w].first()
    Rail=androidx.compose.ui.graphics.lerp(base,Color.Black,.62f)
    Panel=androidx.compose.ui.graphics.lerp(base,Color.Black,.45f)
    Surface=androidx.compose.ui.graphics.lerp(Panel,Cyan,.10f)
}
val Ice = Color(0xFFEFF6FF)
val Ink = Color(0xFF0C1019)
val Muted = Color(0xFFA6B3C8)
var Surface by mutableStateOf(Color(0xFF1B2434))
val Gold = Color(0xFFFFD57A)
val Stroke = Color.White.copy(alpha=.105f)
val Glass = Color.White.copy(alpha=.063f)
val Ic = Icons.Rounded

@Composable internal fun screenEntrance(screen:Any?,forward:Boolean=true):Modifier {
    val progress=remember{Animatable(1f)}
    var previous by remember{mutableStateOf(screen)}
    LaunchedEffect(screen){
        if(previous!=screen){
            previous=screen
            progress.snapTo(0f)
            progress.animateTo(1f,tween(240))
        }
    }
    return Modifier.graphicsLayer{
        val remaining=1f-progress.value
        alpha=1f-.65f*remaining
        translationX=18.dp.toPx()*remaining*(if(forward)1 else -1)
    }
}

fun ComponentActivity.immersive() {
    enableEdgeToEdge()
    WindowCompat.getInsetsController(window,window.decorView).apply {
        systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable fun DeckTheme(content: @Composable ()->Unit) {
    MaterialTheme(colorScheme=darkColorScheme(primary=Cyan, onPrimary=Ink, surface=Surface,
        onSurface=Ice, background=Rail, onBackground=Ice, secondary=Cyan,
        secondaryContainer=Cyan.copy(.18f), onSecondaryContainer=Ice, outline=Stroke,
        surfaceContainer=Panel, surfaceContainerHigh=Panel, surfaceContainerHighest=Panel),content=content)
}

@Composable fun Modifier.action(shape:Shape, onClick:()->Unit): Modifier {
    var focused by remember { mutableStateOf(false) }
    return this.border(if(focused) 2.dp else 0.dp,if(focused) Cyan else Color.Transparent,shape)
        .clip(shape).onFocusChanged { focused=it.isFocused }.clickable(role=Role.Button,onClick=onClick)
}

@Composable fun Tool(icon:ImageVector, label:String, modifier:Modifier=Modifier, active:Boolean=false,
                     tint:Color=Ice, size:Int=42, onClick:()->Unit) {
    Box(modifier.size(size.dp).background(if(active) Cyan.copy(.16f) else Glass,CircleShape)
        .action(CircleShape,onClick),contentAlignment=Alignment.Center) {
        Icon(icon,label,Modifier.size(21.dp),tint=if(active) Cyan else tint)
    }
}

@Composable internal fun DeckBackButton(onClick:()->Unit){
    val shape=RoundedCornerShape(14.dp)
    Row(Modifier.height(44.dp).background(Rail,shape).border(1.dp,Stroke,shape)
        .action(shape,onClick).padding(horizontal=14.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Icon(Icons.AutoMirrored.Rounded.ArrowBack,null,Modifier.size(19.dp),tint=Cyan)
        Text("Atrás",color=Ice,fontWeight=FontWeight.SemiBold,fontSize=14.sp,maxLines=1)
    }
}

@Composable fun Command(icon:ImageVector,label:String,modifier:Modifier=Modifier,primary:Boolean=true,
                        compact:Boolean=false, glow:Color=Cyan, onClick:()->Unit) {
    val color=if(primary) Ink else Ice
    val shape=RoundedCornerShape(14.dp)
    Row((if(primary) modifier.shadow(14.dp,shape,ambientColor=glow,spotColor=glow) else modifier).height(if(compact) 42.dp else 49.dp).background(if(primary) Cyan else Glass,shape)
        .action(shape,onClick).padding(horizontal=if(compact) 14.dp else 20.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterHorizontally)) {
        Icon(icon,null,Modifier.size(21.dp),tint=color)
        Text(label,color=color,fontWeight=FontWeight.Bold,fontSize=if(compact) 14.sp else 16.sp,maxLines=1)
    }
}

@Composable fun Label(text:String,rule:Boolean=true) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Text(text, color=Muted,fontWeight=FontWeight.Bold,fontSize=11.sp,letterSpacing=1.4.sp)
        if(rule) Box(Modifier.weight(1f).height(1.dp).background(Stroke.copy(.45f)))
    }
}

/** Botón cuadrado de solo icono, para acciones secundarias junto al botón principal. */
@Composable fun SquareButton(icon:ImageVector,description:String,onClick:()->Unit) {
    val shape=RoundedCornerShape(14.dp)
    Box(Modifier.size(49.dp).background(Glass,shape).border(1.dp,Stroke,shape).action(shape,onClick),contentAlignment=Alignment.Center){
        Icon(icon,description,Modifier.size(22.dp),tint=Ice)
    }
}

@Composable fun Hint(key:String,label:String) {
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
        Box(Modifier.defaultMinSize(18.dp,18.dp).background(Surface,CircleShape)
            .padding(horizontal=4.dp),contentAlignment=Alignment.Center) {
            Text(key,fontSize=10.sp,lineHeight=12.sp,fontWeight=FontWeight.Bold,color=Ice)
        }
        Text(label,fontSize=11.sp,color=Muted)
    }
}

fun systemColor(id:String) = when(id) {
    "GBC" -> Cyan
    "GB" -> Color(0xffc1ef8a)
    "GBA","WSC" -> Color(0xffb69cff)
    "SNES","PCE" -> Color(0xffc3a3ff)
    "NES" -> Color(0xffff918c)
    "N64" -> Color(0xff7fd18b)
    "NDS","NSW","WIIU" -> Color(0xff6fb1ff)
    "MD" -> Color(0xff9aa7ff)
    "PS1" -> Color(0xff7aa8ff)
    "ARC" -> Color(0xffffb454)
    "LNX","NGP","NGC","WS" -> Color(0xfff29ad8)
    else -> Gold
}

/** Etiqueta con tinte del color del sistema y su nombre corto, como las de origen de DroidDeck. */
@Composable fun Badge(game:Game,name:Boolean=false) {
    val c=systemColor(game.system)
    Row(Modifier.background(Color(0xd209111e),RoundedCornerShape(9.dp)).background(c.copy(.16f),RoundedCornerShape(9.dp))
        .padding(horizontal=8.dp,vertical=4.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(6.dp).background(c,CircleShape))
        Text(if(name) systems.getValue(game.system).takeIf{it.length<=11} ?: game.system else game.system,fontSize=if(name) 11.sp else 10.sp,lineHeight=12.sp,
            fontWeight=FontWeight.Bold,color=if(name) c else Ice,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}

internal var coverLevel by mutableIntStateOf(1)
/** Verdadero mientras se descargan portadas: las tarjetas sin portada muestran un brillo animado. */
internal var coverLoading by mutableStateOf(false)
internal val LocalArt = compositionLocalOf<List<ImageBitmap>> { emptyList() }

@Composable fun Artwork(content: @Composable ()->Unit) {
    val resources = LocalResources.current
    val art = remember {
        val atlas = BitmapFactory.decodeResource(resources,R.drawable.atlas)
        val w=atlas.width/3
        val h=atlas.height/2
        List(6) { i -> Bitmap.createBitmap(atlas,i%3*w+2,i/3*h+2,w-4,h-4).asImageBitmap() }
    }
    CompositionLocalProvider(LocalArt provides art,content=content)
}

@Composable fun Cover(game: Game,modifier: Modifier=Modifier) {
    if(game.demo>=0) {
        Image(LocalArt.current[game.demo],null,modifier,contentScale=ContentScale.Crop)
    } else {
        val start=listOf(0xff295783,0xff44519e,0xff773f64,0xff18695d,0xff964942,0xff533c8e)
            .let{ Color(it[(game.id.hashCode() and Int.MAX_VALUE)%it.size]) }
        BoxWithConstraints(modifier.background(Brush.linearGradient(listOf(start,Ink))),contentAlignment=Alignment.Center) {
            // Brillo suave en lugar de líneas: sin bordes marcados ni patrones.
            Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(Color.White.copy(.10f),Color.Transparent),
                center=androidx.compose.ui.geometry.Offset(constraints.maxWidth*.7f,constraints.maxHeight*.3f),radius=constraints.maxWidth*.9f)))
            if(maxWidth<400.dp) Icon(Ic.VideogameAsset,null,Modifier.fillMaxWidth(.5f).aspectRatio(1f),tint=Ice.copy(.4f))
            if(game.cover==null && coverLoading){
                val t=androidx.compose.animation.core.rememberInfiniteTransition(label="carga")
                val x by t.animateFloat(-.6f,1.6f,androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1500,easing=androidx.compose.animation.core.LinearEasing)),label="brillo")
                Box(Modifier.matchParentSize().drawBehind{
                    drawRect(Brush.linearGradient(listOf(Color.Transparent,Color.White.copy(.12f),Color.Transparent),
                        start=androidx.compose.ui.geometry.Offset(x*size.width,0f),end=androidx.compose.ui.geometry.Offset(x*size.width+size.width*.5f,size.height*.5f)))
                })
            }
            if(game.cover!=null){
                val ctx=androidx.compose.ui.platform.LocalContext.current
                val request=remember(ctx,game.cover,coverLevel){
                    coil.request.ImageRequest.Builder(ctx).data(game.cover).apply{
                        if(coverLevel==0)size(320,480)
                        if(coverLevel>0)crossfade(260)
                    }.build()
                }
                AsyncImage(request,null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable fun GameTile(game: Game, list:Boolean,selected:Boolean,modifier:Modifier=Modifier, info:()->Unit={}, open:()->Unit) {
    val shape=RoundedCornerShape(15.dp)
    var focus by remember { mutableStateOf(false) }
    val base=modifier.onFocusChanged { focus=it.isFocused }
        .border(2.dp,if(focus || selected) Cyan else Color.Transparent,shape).padding(4.dp)
        .clip(RoundedCornerShape(12.dp)).background(Glass)
        .combinedClickable(role=Role.Button,onLongClick=info,onClick=open)
    if(list) {
        Row(base.fillMaxWidth().height(80.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            Cover(game,Modifier.width(62.dp).fillMaxHeight())
            Column(Modifier.weight(1f)) {
                Text(game.title,fontWeight=FontWeight.Bold,fontSize=16.sp,color=Ice,maxLines=1,overflow=TextOverflow.Ellipsis)
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                    Text(systems.getValue(game.system),fontSize=12.sp,color=Muted)
                    if(game.demo>=0) Text("·  Demo",fontSize=12.sp,color=Muted) else EngineMark(game,16.dp)
                }
            }
            if(game.favorite) Icon(Ic.Star,null,tint=Gold)
            Icon(Ic.ChevronRight,"Abrir detalles",Modifier.padding(end=12.dp),tint=Muted)
        }
    } else {
        // Formato de DroidDeck: solo la portada con la etiqueta del sistema; el título y el tamaño aparecen en la seleccionada.
        val shape16=RoundedCornerShape(16.dp)
        val on=focus || selected
        val ctx=LocalContext.current
        Box(modifier.onFocusChanged { focus=it.isFocused }.fillMaxWidth().aspectRatio(.678f).clip(shape16)
            .background(Glass).combinedClickable(role=Role.Button,onLongClick=info,onClick=open)
            .border(if(on) 3.dp else 1.dp,if(on) Cyan else Stroke,shape16)) {
            Cover(game,Modifier.matchParentSize())
            val named=on || game.cover==null
            if(named) Box(Modifier.matchParentSize().background(Brush.verticalGradient(.35f to Color.Transparent,1f to Color(0xf2030712))))
            Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically) {
                Badge(game,name=true)
                Spacer(Modifier.weight(1f))
                if(game.favorite) Icon(Ic.Star,"Favorito",Modifier.size(23.dp).background(Ink.copy(.8f),CircleShape).padding(3.dp),tint=Gold)
            }
            if(named) Column(Modifier.align(Alignment.BottomStart).padding(horizontal=12.dp,vertical=12.dp)){
                Text(game.title,fontSize=15.sp,lineHeight=18.sp,fontWeight=FontWeight.Bold,color=Color.White,maxLines=3,overflow=TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(if(game.demo>=0) game.kind else android.text.format.Formatter.formatShortFileSize(ctx,game.size),
                    maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=13.sp,lineHeight=15.sp,fontWeight=FontWeight.SemiBold,color=Color.White)
            }
        }
    }
}

/** Título de sección con línea fina, total y flecha para plegar, como "NOT INSTALLED · 857" de DroidDeck. */
@Composable fun SectionHeader(text:String,count:Int,open:Boolean,toggle:()->Unit) {
    Row(Modifier.fillMaxWidth().padding(top=10.dp,bottom=2.dp).action(RoundedCornerShape(10.dp),toggle).padding(vertical=6.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Text(text.uppercase()+"  ·  $count",color=Muted,fontWeight=FontWeight.Bold,fontSize=14.sp,letterSpacing=1.6.sp)
        Box(Modifier.weight(1f).height(1.dp).background(Stroke.copy(.5f)))
        Icon(if(open) Ic.KeyboardArrowUp else Ic.KeyboardArrowDown,if(open) "Plegar" else "Desplegar",tint=Muted)
    }
}

/** Tarjeta de ajuste: círculo con icono, título, descripción y botón con borde a la derecha. */
@Composable fun SettingCard(icon:ImageVector,title:String,hint:String,button:String="Administrar",onClick:()->Unit) {
    val shape=RoundedCornerShape(18.dp)
    Row(Modifier.fillMaxWidth().background(Glass,shape).border(1.dp,Stroke,shape).action(shape,onClick).padding(horizontal=16.dp,vertical=14.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(42.dp).background(Cyan.copy(.14f),CircleShape),contentAlignment=Alignment.Center){ Icon(icon,null,Modifier.size(22.dp),tint=Cyan) }
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
            Text(title,color=Ice,fontWeight=FontWeight.Bold,fontSize=17.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            if(hint.isNotBlank()) Text(hint,color=Muted,fontSize=14.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        Text(button,Modifier.height(44.dp).border(1.dp,Stroke,RoundedCornerShape(14.dp)).wrapContentHeight(Alignment.CenterVertically).padding(horizontal=18.dp),
            color=Ice,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
    }
}


private val engineIcons=HashMap<String,androidx.compose.ui.graphics.painter.Painter?>()
/** Logotipo del emulador que abrirá el juego (su icono instalado) o el de OmniDeck si es el motor integrado. */
@Composable fun EngineMark(game:Game,size:Dp=18.dp,modifier:Modifier=Modifier){
    val ctx=LocalContext.current
    val pkg=remember(game.id,game.system){ctx.engineApp(game)}
    val painter=pkg?.let{p->engineIcons.getOrPut(p){runCatching{
        androidx.compose.ui.graphics.painter.BitmapPainter(ctx.packageManager.getApplicationIcon(p).toBitmap(96,96).asImageBitmap())}.getOrNull()}}
    Image(painter ?: painterResource(R.drawable.brand),null,modifier.size(size).clip(RoundedCornerShape(size/4)))
}

/** Borde derecho difuminado: el panel se funde con el fondo en lugar de acabar en una línea marcada. */
fun Modifier.fadeEnd(fraction:Float=.2f):Modifier=this.graphicsLayer{compositingStrategy=androidx.compose.ui.graphics.CompositingStrategy.Offscreen}
    .drawWithContent{
        drawContent()
        drawRect(Brush.horizontalGradient(0f to Color.Black,(1f-fraction) to Color.Black,1f to Color.Transparent),blendMode=BlendMode.DstIn)
    }

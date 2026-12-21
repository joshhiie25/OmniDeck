package org.omnideck.app

import androidx.core.net.toUri
import android.provider.DocumentsContract
import android.text.format.Formatter
import android.view.InputDevice
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.blur
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.text.DateFormat
import java.util.Date

/** Pestaña activa del detalle; LB/RB la cambian desde MainActivity. */
internal var detailTab by mutableIntStateOf(0)
internal var detailTabs by mutableIntStateOf(2)

@Composable fun GamePage(model:LibraryModel,g:Game,details:String?,wide:Boolean,back:()->Unit,star:()->Unit,play:()->Unit,videoPlaying:(Boolean)->Unit){
    val playFocus=remember { FocusRequester() }
    val context=LocalContext.current
    var media by remember{mutableStateOf(false)}
    var saving by rememberSaveable { mutableStateOf(false) }
    var profiling by remember{mutableStateOf(false)}
    var mode by remember{mutableStateOf(context.engineLabel(g))}
    val names=listOf("Acerca de","Modo")+listOfNotNull(if(g.internal) "Partidas" else null)
    detailTabs=names.size
    LaunchedEffect(g.id){ detailTab=0 }
    val tab=detailTab.coerceIn(names.indices)
    if(media) ArtDialog(g,model){media=false}
    if(saving) SaveDialog(g){saving=false}
    if(profiling) ProfileDialog(context,g,onEngineChanged={mode=context.engineLabel(g)}){profiling=false}
    val circle=Modifier.background(Ink.copy(.65f),CircleShape)
    Box(Modifier.fillMaxSize()){
        val bg=model.backgrounds[g.id]
        if(bg!=null) AsyncImage(bg,null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop) else Cover(g,Modifier.fillMaxSize().blur(22.dp))
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Ink.copy(.35f),.3f to Ink.copy(.1f),.62f to Ink.copy(.86f),.8f to Ink)))
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Ink.copy(.7f),.55f to Color.Transparent)))
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val head=if(wide) maxHeight*.05f else maxHeight*.16f
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=26.dp,vertical=16.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    DeckBackButton(onClick=back)
                    Spacer(Modifier.weight(1f))
                    if(g.demo<0) Tool(Ic.Edit,"Arte del juego",circle){media=true}
                    Tool(if(g.favorite) Ic.Star else Ic.StarBorder,"Favorito",circle,tint=if(g.favorite) Gold else Ice,onClick=star)
                }
                Spacer(Modifier.height(head))
                val logo=model.extras[g.id]?.logo
                if(logo!=null) AsyncImage(logo,g.title,Modifier.heightIn(max=if(wide) 130.dp else 90.dp).widthIn(max=460.dp),contentScale=ContentScale.Fit,alignment=Alignment.CenterStart)
                else Text(g.title,fontSize=if(wide) 44.sp else 32.sp,lineHeight=if(wide) 48.sp else 36.sp,fontWeight=FontWeight.ExtraBold,color=Ice,letterSpacing=(-.8).sp)
                Spacer(Modifier.height(12.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp),itemVerticalAlignment=Alignment.CenterVertically){
                    if(logo!=null) Text(g.title,fontSize=15.sp,fontWeight=FontWeight.Bold,color=Ice)
                    if(g.demo>=0) Text("DEMO  ·  "+g.kind.uppercase(),Modifier.background(Ink.copy(.55f),CircleShape).border(1.dp,Stroke,CircleShape).padding(horizontal=12.dp,vertical=6.dp),color=Ice,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                    else Badge(g,name=true)
                    for(t in listOf(mode,Formatter.formatShortFileSize(context,g.size)))
                        Text(t,Modifier.background(Ink.copy(.55f),CircleShape).border(1.dp,Stroke,CircleShape).padding(horizontal=12.dp,vertical=6.dp),
                            color=Ice,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically){
                    Command(Ic.PlayArrow,"Jugar",Modifier.focusRequester(playFocus).widthIn(min=170.dp),glow=systemColor(g.system),onClick=play)
                    SquareButton(Ic.Settings,"Ajustes del juego"){profiling=true}
                }
                Spacer(Modifier.height(22.dp))
                val bar=RoundedCornerShape(26.dp)
                Row(Modifier.fillMaxWidth().background(Ink.copy(.6f),bar).border(1.dp,Stroke,bar).padding(6.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    @Composable fun Key(t:String){ Text(t,Modifier.width(46.dp).background(Glass,RoundedCornerShape(14.dp)).padding(vertical=14.dp),color=Muted,fontWeight=FontWeight.Bold,fontSize=13.sp,textAlign=androidx.compose.ui.text.style.TextAlign.Center) }
                    Key("LB")
                    for((i,n) in names.withIndex()){
                        val on=i==tab
                        Text(n,Modifier.weight(1f).background(if(on) Cyan.copy(.16f) else Color.Transparent,CircleShape)
                            .then(if(on) Modifier.border(2.dp,Cyan.copy(.7f),CircleShape) else Modifier).action(CircleShape){detailTab=i}.padding(vertical=14.dp),
                            color=if(on) Cyan else Muted,fontWeight=FontWeight.Bold,fontSize=16.sp,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                    }
                    Key("RB")
                }
                Spacer(Modifier.height(14.dp))
                val card=RoundedCornerShape(24.dp)
                @Composable fun Card(m:Modifier,content:@Composable ColumnScope.()->Unit){
                    Column(m.background(Ink.copy(.62f),card).border(1.dp,Stroke,card).padding(20.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
                }
                when(names[tab]){
                    "Acerca de" -> {
                        val facts=model.extras[g.id]?.details.orEmpty().split("  ·  ").map{it.trim()}.filter{it.isNotBlank() && !it.startsWith("Posible")}
                        val own=model.changes[g.id]?.details?.takeIf{it.isNotBlank()}
                        val wiki=if(own==null) model.extras[g.id]?.about else null
                        val about=own ?: wiki
                        @Composable fun Fact(k:String,v:String){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)){
                                Text(k,Modifier.weight(.8f),color=Muted,fontSize=15.sp)
                                Text(v,Modifier.weight(1.2f),color=Ice,fontSize=15.sp,fontWeight=FontWeight.SemiBold)
                            }
                        }
                        @Composable fun aboutCard(m:Modifier){ Card(m){
                            Text(about ?: if(g.demo>=0) guides[g.demo]+" Pulsa A para empezar." else "Sin descripción todavía. Descarga información en Ajustes › Portadas y medios.",
                                color=if(about!=null || g.demo>=0) Ice else Muted,fontSize=15.sp,lineHeight=23.sp)
                            if(wiki!=null) Text("Fuente: "+(model.extras[g.id]?.aboutSource ?: "Wikipedia (CC BY-SA 4.0)"),color=Muted,fontSize=12.sp)
                            model.extras[g.id]?.aboutLink?.takeIf{own==null}?.let{link->
                                TextButton(onClick={
                                    runCatching{context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,link.toUri()))}
                                }){Text("Abrir artículo de Wikipedia")}
                            }
                        } }
                        @Composable fun moreCard(m:Modifier){ Card(m){
                            Label("DETALLES")
                            Fact("Sistema",systems.getValue(g.system))
                            Fact("Motor",mode)
                            Fact("Idioma",gameLanguages(model.originalTitle(g),model.catalogName(g)))
                            Fact("Tamaño",Formatter.formatShortFileSize(context,g.size))
                            if(g.played!=0L) Fact("Última apertura",DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(Date(g.played)))
                            context.playtime(g.id).takeIf{it>0}?.let{ Fact("Jugado",playtimeText(it)) }
                            if(g.internal && g.system in setOf("GB","GBC")) Fact("SHA-256",g.id.removePrefix("demo-").take(16)+"…")
                            if(facts.isNotEmpty()){
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                    for(f in facts) Text(f,Modifier.background(Glass,CircleShape).border(1.dp,Stroke,CircleShape).padding(horizontal=13.dp,vertical=7.dp),
                                        color=Ice,fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                                }
                            }
                        } }
                        if(wide) Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(16.dp)){ aboutCard(Modifier.weight(1.3f).fillMaxHeight()); moreCard(Modifier.weight(1f).fillMaxHeight()) }
                        else Column(verticalArrangement=Arrangement.spacedBy(14.dp)){ aboutCard(Modifier.fillMaxWidth()); moreCard(Modifier.fillMaxWidth()) }
                        Spacer(Modifier.height(14.dp))
                        GameVideo(model,g.id,videoPlaying)
                    }
                    "Modo" -> Card(Modifier.fillMaxWidth()){
                        setupNotes[g.system]?.let{Text(it,color=Muted,fontSize=13.sp)}
                        val list=context.engines(g)
                        if(list.isEmpty()) Text("No hay motores para este sistema. Instala un emulador desde Ajustes → Emulación.",color=Muted)
                        else{
                            val now=context.engineFor(g)
                            for((id,name) in list) Option(if(id==now) Ic.Check else Ic.PlayArrow,name,if(id==now) "En uso" else "Usar para este juego"){
                                context.setEngine(g,id);mode=context.engineLabel(g)
                            }
                        }
                    }
                    else -> Card(Modifier.fillMaxWidth()){
                        Text("Copias de partida: guarda, exporta o restaura el progreso de este juego.",color=Muted,fontSize=14.sp)
                        Option(Ic.Save,"Copias de partida","Abrir"){saving=true}
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
        }
    }
    LaunchedEffect(Unit){ playFocus.requestFocus() }
}

@Composable fun Option(icon:ImageVector,title:String,hint:String,active:Boolean?=null,action:()->Unit){
    val shape=RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth().background(Glass,shape).action(shape,action).padding(horizontal=15.dp,vertical=12.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Icon(icon,null,Modifier.size(22.dp),tint=Cyan)
        Column(Modifier.weight(1f)){
            Text(title,fontWeight=FontWeight.SemiBold,color=Ice,fontSize=15.sp)
            if(hint.isNotBlank())Text(hint,color=Muted,fontSize=13.sp,lineHeight=18.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
        }
        if(active==null) Icon(Ic.ChevronRight,null,tint=Muted)
        else Switch(checked=active,onCheckedChange=null)
    }
}

private class MenuItem(val icon:ImageVector,val title:String,val hint:String,val page:String?=null,val run:(()->Unit)?=null)

@Composable fun Settings(m:LibraryModel,wide:Boolean,hasSecondDisplay:Boolean,pick:()->Unit,wizard:()->Unit) {
    var confirm by remember { mutableStateOf(false) }
    var licenses by remember { mutableStateOf(false) }
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    var category by rememberSaveable { mutableIntStateOf(0) }
    fun back(){page=if(page?.startsWith("core:")==true) "emulacion" else null}
    androidx.activity.compose.BackHandler(page!=null){back()}
    val ctx=LocalContext.current
    val path=m.root?.let { DocumentsContract.getTreeDocumentId(it.toUri()) }
    val titles=mapOf("biblioteca" to "Carpeta de juegos","tema" to "Apariencia y pantallas","musica" to "Música de fondo","medios" to "Portadas y medios",
        "emulacion" to "Emuladores","avanzado" to "Modo avanzado","actualizaciones" to "Actualizaciones","acerca" to "Ayuda y licencias")
    val services=ArtSource.entries.count{it !in setOf(ArtSource.Libretro,ArtSource.Nintendo) && connected(ctx,it)}
    val groups=listOf(
        "BIBLIOTECA" to listOf(
            MenuItem(Ic.FolderOpen,titles.getValue("biblioteca"),path?.substringAfterLast('/') ?: "Sin elegir","biblioteca"),
            MenuItem(Ic.Image,titles.getValue("medios"),if(services>0) "Libretro + $services" else "Libretro","medios")),
        "INTERFAZ" to listOf(
            MenuItem(Ic.Palette,titles.getValue("tema"),wallNames[m.wall]+" · "+accentNames[m.accent],"tema"),
            MenuItem(Ic.MusicNote,titles.getValue("musica"),"Pistas y volumen","musica")),
        "EMULACIÓN" to listOf(
            MenuItem(Ic.SportsEsports,titles.getValue("emulacion"),"Motores, configuración y BIOS","emulacion")),
        "APLICACIÓN" to listOf(
            MenuItem(Ic.AutoAwesome,"Asistente de configuración","",run=wizard),
            MenuItem(Ic.SystemUpdate,titles.getValue("actualizaciones"),"","actualizaciones"),
            MenuItem(Ic.Info,titles.getValue("acerca"),"v"+appVersion(ctx),"acerca"))+
            listOfNotNull(MenuItem(Ic.Settings,"Modo avanzado","Vinculación del dispositivo","avanzado").takeIf{AdbAccess.supported}))
    val settingsScroll=rememberScrollState()
    LaunchedEffect(page,category){settingsScroll.scrollTo(0)}
    Column(Modifier.fillMaxSize().verticalScroll(settingsScroll).padding(if(wide) 24.dp else 16.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
            if(page!=null)DeckBackButton(onClick=::back)
            val title=page?.takeIf{it.startsWith("core:")}?.substringAfter(':')?.let{systems[it]}
                ?: titles[page] ?: "Ajustes"
            Text(title,fontSize=if(wide) 27.sp else 22.sp,fontWeight=FontWeight.Bold,color=Ice)
        }
        if(page==null){
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                groups.forEachIndexed{index,group->
                    val active=category==index
                    val shape=RoundedCornerShape(16.dp)
                    Text(group.first,Modifier
                        .background(if(active) Cyan.copy(.15f) else Glass,shape)
                        .border(1.dp,if(active) Cyan else Stroke,shape)
                        .action(shape){category=index}.padding(horizontal=16.dp,vertical=12.dp),
                        color=if(active) Cyan else Ice,fontWeight=FontWeight.SemiBold,fontSize=13.sp)
                }
            }
            val ready=listOf(path!=null,profiles.keys.any{ctx.detect(it).isNotEmpty()},
                InputDevice.getDeviceIds().any{InputDevice.getDevice(it)?.let{d->!d.isVirtual && d.supportsSource(InputDevice.SOURCE_GAMEPAD)}==true})
            val done=ready.count{it}
            Row(Modifier.fillMaxWidth().background(Glass,RoundedCornerShape(18.dp)).border(1.dp,Stroke,RoundedCornerShape(18.dp)).padding(16.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)){
                Box(Modifier.size(64.dp),contentAlignment=Alignment.Center){
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()){
                        val w=6.dp.toPx()
                        drawArc(Stroke,0f,360f,false,style=androidx.compose.ui.graphics.drawscope.Stroke(w))
                        drawArc(Cyan,-90f,360f*done/ready.size,false,style=androidx.compose.ui.graphics.drawscope.Stroke(w,cap=androidx.compose.ui.graphics.StrokeCap.Round))
                    }
                    Text("$done/${ready.size}",color=Ice,fontWeight=FontWeight.Bold,fontSize=16.sp)
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                    Text(if(done==ready.size) "Listo para jugar" else "Falta configurar",color=Ice,fontWeight=FontWeight.Bold,fontSize=20.sp)
                    Text(listOf("carpeta de juegos","emulador externo","mando").filterIndexed{i,_->!ready[i]}.let{
                        if(it.isEmpty()) "Carpeta, emuladores y mando detectados." else "Pendiente: "+it.joinToString(", ")},color=Muted,fontSize=14.sp)
                }
                Text("Asistente",Modifier.height(44.dp).border(1.dp,Stroke,RoundedCornerShape(14.dp)).action(RoundedCornerShape(14.dp)){wizard()}
                    .wrapContentHeight(Alignment.CenterVertically).padding(horizontal=18.dp),color=Ice,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
            }
            @Composable fun Group(g:Pair<String,List<MenuItem>>){
                for(e in g.second) SettingCard(e.icon,e.title,e.hint,if(e.run!=null) "Abrir" else "Administrar"){ e.run?.invoke() ?: run{page=e.page} }
            }
            Group(groups[category])
        } else {
            when(page){
                "biblioteca"->{
                    Option(Ic.FolderOpen,if(path==null) "Elegir carpeta" else "Cambiar carpeta",path ?: "",action=pick)
                    if(path!=null) {
                        Option(Ic.Sync,"Volver a escanear",""){ m.root?.let{m.scan(it.toUri())} }
                        Option(Ic.FolderOff,"Desvincular carpeta",""){confirm=true}
                    }
                }
                "tema"->{
                    ThemePicker(m)
                    if(hasSecondDisplay){
                        Label("PANTALLAS")
                        Option(Ic.Cast,"Usar segunda pantalla","",m.panel,m::togglePanel)
                    }
                }
                "musica"->MusicSettings(m)
                "medios"->{
                    var batch by remember { mutableStateOf(false) }
                    if(batch) BatchDialog(m){batch=false}
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        Icon(Ic.CheckCircle,null,Modifier.size(20.dp),tint=Cyan)
                        Text("Libretro · siempre activo",color=Ice,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
                    }
                    var hash by remember { mutableStateOf(Hasheous.enabled(ctx)) }
                    Option(Ic.Search,"Hasheous · descripciones","Identifica el juego por el hash de su archivo (sin cuenta) y trae su resumen de Wikipedia. Solo se envía el hash.",hash){
                        hash=!hash;Hasheous.enable(ctx,hash)
                    }
                    Option(Ic.Sync,if(m.downloading==null) "Actualizar portadas" else "Procesando · ${m.downloading}",""){ if(m.downloading==null)m.fetch() }
                    if(m.artStatus!=null) Option(Ic.Close,m.artStatus!!,"Pulsa para cancelar"){m.cancelArt()}
                    else Option(Ic.Download,"Descarga masiva","Portadas, fondos e información"){batch=true}
                    Option(Ic.VideoLibrary,"Descargar videos","Permite buscar clips en Arte del juego.",m.videoDownloads,m::toggleVideoDownloads)
                    if(m.videoDownloads)VideoProviderSettings()
                    Label("SERVICIOS · OPCIONALES")
                    ServiceTiles()
                }
                "emulacion"->{
                    var manager by remember{mutableStateOf(false)}
                    if(manager)EmulatorDialog(null){manager=false}
                    Option(Ic.Download,"Gestionar emuladores","Instalación y motor predeterminado por consola"){manager=true}
                    Label("NÚCLEOS INTEGRADOS")
                    for(system in internalSystems){
                        Option(Ic.Memory,systems.getValue(system),coreName(system)){page="core:$system"}
                    }
                    Label("APLICACIONES EXTERNAS")
                    val installed=profiles.values.flatten().distinctBy{it.id}.mapNotNull{emulator->
                        ctx.packageManager.getLaunchIntentForPackage(emulator.id)?.let{emulator to it}
                    }
                    for((emulator,intent) in installed)Option(Ic.Settings,emulator.name,"Abrir configuración y BIOS en el emulador"){
                        runCatching{ctx.startActivity(intent)}.onFailure{deckNotice("No se pudo abrir "+emulator.name)}
                    }
                    if(installed.isEmpty())Text("No hay emuladores externos instalados.",color=Muted)
                }
                "avanzado"->{
                    var open by remember{mutableStateOf(false)}
                    if(open)AdvancedDialog{open=false}
                    Option(Ic.Link,"Vinculación del dispositivo","Estado y permisos"){open=true}
                }
                "actualizaciones"->UpdateSection()
                "acerca"->{
                    Label("CONTROLES")
                    Column(Modifier.fillMaxWidth().background(Glass,RoundedCornerShape(14.dp)).padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                        Hint("A","Abrir"); Hint("B","Volver"); Hint("X","Favorito"); Hint("Y","Buscar"); Hint("LB RB","Cambiar de sección")
                    }
                    Label("OMNIDECK")
                    Option(Ic.Info,"Licencias","Software libre · GPLv3 o posterior"){licenses=true}
                    Text("v"+appVersion(ctx)+" · Alfa",color=Muted,fontSize=13.sp)
                }
                else->page?.takeIf{it.startsWith("core:")}?.substringAfter(':')?.let{system->
                    CoreSettings(ctx,system)
                    if(biosCatalog.any{it.system==system && it.internal}){
                        Label("BIOS")
                        BiosSection(system)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
    if(licenses) AlertDialog(onDismissRequest={licenses=false},title={Text("Licencias")},
        text={ Text("OmniDeck es software libre bajo GPLv3 o posterior, sin anuncios, cuentas ni telemetría. Núcleos integrados (código fuente incluido): Gearboy © Ignacio Sánchez, mGBA © Jeffrey Pfau (MPL 2.0), FCEUmm (GPLv2+), bsnes © byuu (GPLv3+), ClownMDEmu © Clownacy (AGPLv3+) y PCSX ReARMed © notaz y colaboradores (GPLv2+), con la interfaz Libretro.",
            fontSize=14.sp,lineHeight=20.sp,modifier=Modifier.verticalScroll(rememberScrollState())) },
        confirmButton={ TextButton(onClick={licenses=false}){Text("Cerrar")} })
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Desvincular carpeta")},
        text={Text("Los juegos de esta carpeta se ocultarán y OmniDeck dejará de leerla. Tus archivos se conservarán.")},
        confirmButton={ TextButton(onClick={ confirm=false; m.forget() }){Text("Desvincular")} },
        dismissButton={ TextButton(onClick={confirm=false}){Text("Cancelar")} })
}

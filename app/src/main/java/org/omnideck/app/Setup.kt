package org.omnideck.app

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.net.toUri
import androidx.lifecycle.*
import kotlinx.coroutines.flow.collectLatest
import org.json.JSONObject
import java.io.ByteArrayOutputStream

internal fun grade(ramMiB:Long,cores:Int,low:Boolean,bits64:Boolean):Int=when{
    low || ramMiB<3584 || cores<4 -> 0
    bits64 && ramMiB>=7000 && cores>=8 -> 2
    else -> 1
}
internal data class Hardware(val ram:Long,val cores:Int,val chip:String,val level:Int)
internal fun inspectHardware(ctx:Context):Hardware{
    val am=ctx.getSystemService(ActivityManager::class.java)
    val ram=ActivityManager.MemoryInfo().apply{am.getMemoryInfo(this)}.totalMem/1048576
    val cores=Runtime.getRuntime().availableProcessors()
    val chip=if(Build.VERSION.SDK_INT>=31) Build.SOC_MODEL else Build.HARDWARE
    return Hardware(ram,cores,chip,grade(ram,cores,am.isLowRamDevice,Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()))
}
private val levels=listOf("Ligero","Equilibrado","Visual")
private val setupSteps=listOf("Bienvenida","Dispositivo","Biblioteca","Emuladores","Servicios","Resumen")
private val glyphs=listOf(Ic.AutoAwesome,Ic.Memory,Ic.FolderOpen,Ic.SportsEsports,Ic.CloudDownload,Ic.Done)

@Composable private fun Scene(id:Int,modifier:Modifier){
    androidx.compose.animation.Crossfade(targetState=id,modifier=modifier,label="Escena"){ art->
        Image(LocalArt.current[art],null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
    }
}

@Composable private fun Logo(){
    Row(verticalAlignment=Alignment.CenterVertically){
        Image(painterResource(R.drawable.brand),null,Modifier.size(36.dp).clip(CircleShape))
        Text(" OMNIDECK",fontWeight=FontWeight.Bold,fontSize=14.sp,color=Cyan,letterSpacing=1.6.sp)
    }
}
@Composable private fun BoxScope.GreetingBackdrop(art:Int,wide:Boolean){
    Scene(art,if(wide)Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(.66f)
        else Modifier.align(Alignment.TopCenter).fillMaxWidth().fillMaxHeight(.59f))
    Box(Modifier.matchParentSize().background(if(wide)Brush.horizontalGradient(
        0f to Rail,.34f to Rail,.48f to Rail.copy(.93f),.64f to Rail.copy(.38f),.85f to Color.Transparent)
        else Brush.verticalGradient(0f to Color.Transparent,.26f to Rail.copy(.18f),.55f to Rail,.99f to Rail)))
    Box(Modifier.matchParentSize().background(Brush.verticalGradient(
        0f to Rail.copy(.18f),.62f to Color.Transparent,1f to Rail.copy(.92f))))
}

@Composable private fun Greeting(wide:Boolean,art:Int,changeArt:(Int)->Unit,requestOverlay:(()->Unit)?,auto:()->Unit,custom:()->Unit){
    val first=remember{FocusRequester()}
    BoxWithConstraints(Modifier.fillMaxSize().background(Rail)){
        val inset=if(wide)maxWidth*.06f else 24.dp
        val title=if(wide)(maxWidth.value*.079f).coerceIn(46f,78f) else (maxWidth.value*.14f).coerceIn(36f,56f)
        GreetingBackdrop(art,wide)
        Column(Modifier.align(if(wide)Alignment.CenterStart else Alignment.BottomStart).safeDrawingPadding()
            .fillMaxWidth(if(wide).56f else 1f).verticalScroll(rememberScrollState())
            .padding(start=inset,end=if(wide)10.dp else inset,top=20.dp,bottom=if(wide)20.dp else 32.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Image(painterResource(R.drawable.brand),null,Modifier.size(40.dp).clip(CircleShape))
                Text("BIENVENIDO A",fontSize=12.sp,letterSpacing=3.sp,fontWeight=FontWeight.Bold,color=Cyan)
            }
            Spacer(Modifier.height(8.dp))
            Row{
                for(part in listOf("Omni","Deck"))Text(part,color=if(part=="Omni")Ice else Cyan,
                    fontSize=title.sp,lineHeight=(title*1.05f).sp,fontWeight=FontWeight.Black,letterSpacing=(-2.5).sp,maxLines=1)
            }
            Spacer(Modifier.height(12.dp))
            Text("Todos tus juegos, en un solo lugar.",Modifier.widthIn(max=320.dp),
                color=Color(0xffc4cde1),fontSize=17.sp,lineHeight=24.sp)
            Spacer(Modifier.height(28.dp))
            if(requestOverlay!=null){
                Command(Ic.Cast,"Permitir botón flotante",Modifier.focusRequester(first),compact=true,onClick=requestOverlay)
                Spacer(Modifier.height(10.dp))
                Text("Activa Mostrar sobre otras apps para OmniDeck en Android y regresa aquí. Solo debes autorizarlo una vez para volver a OmniDeck desde juegos que ocupan ambas pantallas.",
                    Modifier.widthIn(max=340.dp),color=Muted,fontSize=12.sp,lineHeight=17.sp)
            }else{
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    Command(Ic.Bolt,"Modo inteligente",Modifier.focusRequester(first),compact=!wide,onClick=auto)
                    Command(Ic.Tune,"Personalizado",primary=false,compact=!wide,onClick=custom)
                }
                Spacer(Modifier.height(10.dp))
                Text("El modo inteligente descarga lo que tus juegos necesiten"+if(AdbAccess.linked(androidx.compose.ui.platform.LocalContext.current))" y lo instala solo." else "; Android te pide confirmar cada instalación.",
                    Modifier.widthIn(max=340.dp),color=Muted,fontSize=12.sp,lineHeight=17.sp)
            }
        }
        Row(Modifier.align(if(wide)Alignment.BottomEnd else Alignment.TopEnd).safeDrawingPadding()
            .padding(end=22.dp,top=20.dp,bottom=20.dp).background(Rail.copy(.8f),CircleShape).padding(4.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Tool(Ic.ChevronLeft,"Escena anterior",size=36){changeArt((art+5)%6)}
            Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.width(100.dp)){
                Text(demoTitles[art],color=Ice,fontWeight=FontWeight.SemiBold,fontSize=13.sp,maxLines=1)
                Row(Modifier.padding(top=5.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    repeat(6){i->Box(Modifier.size(if(i==art)17.dp else 5.dp,4.dp).background(if(i==art)Cyan else Muted.copy(.5f),CircleShape))}
                }
            }
            Tool(Ic.ChevronRight,"Escena siguiente",size=36){changeArt((art+1)%6)}
        }
    }
    LaunchedEffect(requestOverlay!=null){runCatching{first.requestFocus()}}
}

private val setupArt=listOf(0,0,2,3,3,1)

private fun AnimatedContentTransitionScope<Int>.setupTransition():ContentTransform {
    val direction=if(targetState>initialState) 1 else -1
    val motion=tween<IntOffset>(300,easing=FastOutSlowInEasing)
    return (fadeIn(tween(255,delayMillis=35))+slideInHorizontally(motion){direction*it/9}) togetherWith
        (fadeOut(tween(175))+slideOutHorizontally(motion){-direction*it/12})
}

@Composable internal fun SetupCompanionContent(screen:Int,completed:Set<Int>){
    val guide=listOf("Vincular dispositivo")+setupSteps+"Preparar biblioteca"
    val current=(screen+1).coerceIn(guide.indices)
    val scroll=rememberScrollState()
    val progress by animateFloatAsState(completed.size.toFloat()/guide.size,tween(430),label="Progreso del asistente")
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.linearGradient(wallColors)).safeDrawingPadding()
        .padding(horizontal=18.dp,vertical=14.dp)){
        val tileWidth=(maxWidth/3.35f).coerceIn(105.dp,180.dp)
        val density=androidx.compose.ui.platform.LocalDensity.current
        LaunchedEffect(current,tileWidth){
            scroll.animateScrollTo(with(density){((tileWidth+10.dp)*(current-1).coerceAtLeast(0)).roundToPx()},tween(450))
        }
        Column(Modifier.align(Alignment.Center).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(16.dp)){
            Logo()
            Text(guide[current],color=Ice,fontWeight=FontWeight.Black,fontSize=29.sp)
            LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth(),color=Cyan,trackColor=Glass)
            Row(Modifier.fillMaxWidth().horizontalScroll(scroll),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                val icons=listOf(Ic.Link)+glyphs+Ic.RocketLaunch
                for((i,label) in guide.withIndex()){
                    val active=i==current
                    val complete=(i-1) in completed
                    val shape=RoundedCornerShape(18.dp)
                    val green=Color(0xff72e7a9)
                    val tint by animateColorAsState(if(complete) green else if(active) Cyan else Muted,
                        tween(250),label="Estado")
                    val tileColor by animateColorAsState(when{
                        complete -> Color(0xff174735)
                        active -> Cyan.copy(.16f)
                        else -> Panel
                    },tween(300),label="Fondo del paso")
                    val lift by animateFloatAsState(if(active) 1f else 0f,spring(dampingRatio=.55f),label="Paso activo")
                    Column(Modifier.width(tileWidth).height(116.dp).graphicsLayer{
                        scaleX=.94f+.06f*lift
                        scaleY=scaleX
                    }.background(tileColor,shape)
                        .border(if(active || complete) 2.dp else 1.dp,if(active || complete) tint else Stroke,shape)
                        .semantics{stateDescription=if(complete) "Completado" else if(active) "Paso actual" else "Pendiente"}
                        .padding(10.dp),
                        verticalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterVertically),
                        horizontalAlignment=Alignment.CenterHorizontally){
                        Icon(if(complete) Ic.CheckCircle else icons[i],null,Modifier.size(32.dp),tint=tint)
                        Text(label,color=tint,fontSize=12.sp,fontWeight=FontWeight.Bold,
                            textAlign=androidx.compose.ui.text.style.TextAlign.Center,maxLines=2)
                    }
                }
            }
        }
    }
}

@Composable fun Setup(model:LibraryModel,hasSecondDisplay:Boolean,modifier:Modifier=Modifier,finish:()->Unit){
    val host=LocalActivity.current as MainActivity
    val resume=remember{savedSetupResume(host)}
    var page by rememberSaveable{mutableIntStateOf(if(resume.isNotEmpty())5 else 0)}
    var rev by remember{mutableIntStateOf(0)}
    var dialog by rememberSaveable{mutableStateOf<String?>(null)}
    var status by rememberSaveable{mutableStateOf("")}
    DisposableEffect(host){
        val listener=LifecycleEventObserver{_,e->if(e==Lifecycle.Event.ON_RESUME)rev++}
        host.lifecycle.addObserver(listener)
        onDispose{host.lifecycle.removeObserver(listener)}
    }
    val hw=remember(rev){inspectHardware(host)}
    val needsOverlay=hasSecondDisplay && !remember(rev){android.provider.Settings.canDrawOverlays(host)}
    val found=remember(rev,linkInstalls){profiles.keys.associateWith{host.detect(it)}}
    
    val games by model.games.collectAsState()
    val counts=remember(games){games.filter{it.demo<0}.groupingBy{it.system}.eachCount()}
    val external=counts.keys.filter{it in profiles}
    val existing=rememberSaveable{model.hasPriorSettings()}
    var profile by rememberSaveable{mutableIntStateOf(if(existing)-1 else hw.level)}
    var dual by rememberSaveable{mutableStateOf(if(existing)model.panel else true)}
    val showGuide=hasSecondDisplay && dual
    var smart by rememberSaveable{mutableStateOf(false)}
    var welcomeDone by rememberSaveable{mutableStateOf(resume.isNotEmpty())}
    var deviceDone by rememberSaveable{mutableStateOf(resume.isNotEmpty())}
    var servicesReviewed by rememberSaveable{mutableStateOf(false)}
    var summaryDone by rememberSaveable{mutableStateOf(resume.isNotEmpty())}
    val scanner=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
        if(uri!=null){status="";summaryDone=false;model.scan(uri,prepareEmulators=false);if(smart){welcomeDone=true;page=2}}
        else if(page==0)smart=false
    }
    LaunchedEffect(model){model.messages.collectLatest{status=it}}
    var preparing by rememberSaveable{mutableStateOf(resume.isNotEmpty())}
    var requested by rememberSaveable{mutableStateOf(ArrayList(resume))}
    val notifications=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){}
    fun back(){smart=false;if(preparing){preparing=false;summaryDone=false;saveSetupResume(host,emptyList())} else if(page>0)page--}
    BackHandler(enabled=dialog==null){back()}
    val plan=emulatorPlan(external.toSet(),host::choice,found::getValue,Build.SUPPORTED_ABIS.toList(),Build.VERSION.SDK_INT,hasSecondDisplay)
    val requestedApps=requested.mapNotNull{entry->
        val system=entry.substringBefore(':')
        profiles[system]?.firstOrNull{it.id==entry.substringAfter(':')}?.let{system to it}
    }
    val plannedFiles=requestedApps.map{it.second.id}.distinct()
    val verified=plannedFiles.count{verifiedEmulator(it)!=null}
    val installedApps=requestedApps.count{(system,app)->app.id in found.getValue(system)}
    val configured=external.count{system->
        host.choice(system)=="ask" || resolveProfile(system,host.choice(system),found.getValue(system))!=null
    }
    val libraryGames=games.filter{it.demo<0}
    val identified=libraryGames.count{model.extras.containsKey(it.id)}
    val onlineArt=libraryGames.count{model.extras[it.id]?.image!=null}
    val artwork=libraryGames.count{it.cover!=null || model.extras[it.id]?.image!=null}
    val preparedBackgrounds=if(model.carousel)artwork else 0
    val total=libraryGames.size
    val next=if(AdbAccess.linked(host))null else plannedFiles.firstNotNullOfOrNull{verifiedEmulator(it)}
    fun prepare(){
        deviceDone=true
        summaryDone=true
        if(model.online && model.downloading==null && counts.isNotEmpty())model.fetch()
        requested=ArrayList(plan.map{(system,emulator)->"$system:${emulator.id}"})
        saveSetupResume(host,requested)
        if(plan.isNotEmpty() && Build.VERSION.SDK_INT>=33 &&
            host.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        for((system,emulator) in plan)startEmulatorDownload(host,system,emulator.id,automatic=true)
        preparing=true
    }
    // Modo inteligente: con la carpeta escaneada aplica el perfil sugerido, importa tus BIOS y descarga lo que falte.
    LaunchedEffect(smart,page,model.scanning==null,model.ready,counts){
        if(!smart || page!=2 || model.scanning!=null || !model.ready || counts.isEmpty())return@LaunchedEffect
        delay(1500) // deja ver lo detectado y que llegue la biblioteca recién guardada
        val folder=model.root
        if(folder!=null)host.lifecycleScope.launch{runCatching{importBios(host,folder.toUri())}}
        page=5
        prepare()
        smart=false
    }
    DisposableEffect(host){ // al volver de Ajustes se reintenta el instalador
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)rev++}
        host.lifecycle.addObserver(observer)
        onDispose{host.lifecycle.removeObserver(observer)}
    }
    val busy=model.scanning!=null
    val loading=!model.ready || busy || model.downloading!=null || plannedFiles.any{emulatorTransfer(it)!=null}
    var greetingArt by rememberSaveable{mutableIntStateOf(0)}
    fun startSmart(){
        if(page!=0 || smart)return
        smart=true
        val folder=model.root
        if(folder==null)scanner.launch(null) else {welcomeDone=true;model.scan(folder.toUri(),prepareEmulators=false);page=2}
    }
    fun startCustom(){if(page==0){welcomeDone=true;smart=false;page=1}}
    val screen=if(preparing && page==setupSteps.lastIndex)setupSteps.size else page
    val failed=plannedFiles.count{emulatorFailed(it)}
    val libraryReady=model.root!=null && model.ready && !busy && counts.isNotEmpty()
    val emulatorsReady=libraryReady && configured==external.size
    val completed=buildSet{
        if(AdbAccess.linked(host))add(-1)
        if(welcomeDone)add(0)
        if(deviceDone)add(1)
        if(libraryReady)add(2)
        if(emulatorsReady)add(3)
        if(servicesReviewed)add(4)
        if(summaryDone)add(5)
        if(preparing && emulatorsReady && !loading && failed==0)add(6)
    }
    if(showGuide)SetupSecondary(host,screen,completed)
    // Con mando, "Preparando todo" empieza en lo que toca pulsar y no en la barra lateral.
    val main=remember{FocusRequester()}
    val authorize=next!=null && !host.packageManager.canRequestPackageInstalls()
    // Se vuelve a pedir al cerrar un diálogo de Android y al pasar de tocar al mando: antes no se puede poner.
    val windowFocused=LocalWindowInfo.current.isWindowFocused
    val inputMode=LocalInputModeManager.current.inputMode
    LaunchedEffect(preparing && page==5,authorize,windowFocused,inputMode){if(preparing && page==5 && windowFocused)runCatching{main.requestFocus()}}
    val background=Brush.linearGradient(wallColors)
    // La bienvenida pinta su arte hasta el borde; solo su texto y botones respetan el recorte de pantalla.
    val entrance=screenEntrance(page==0,page!=0)
    BoxWithConstraints(modifier.fillMaxSize().background(background).clipToBounds().then(entrance)
        .then(if(page==0)Modifier else Modifier.safeDrawingPadding())){
        val wide=maxWidth>=620.dp && maxWidth>maxHeight
        if(page==0)Greeting(wide,greetingArt,{greetingArt=it},if(needsOverlay)host::openReturnPermission else null,::startSmart,::startCustom)
        else Row(Modifier.fillMaxSize()){
            if(wide && !showGuide)Box(Modifier.width(184.dp).fillMaxHeight().fadeEnd(.18f).background(Rail)){
                Scene(setupArt[page],Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.54f))
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Rail,.46f to Rail,.7f to Rail.copy(.8f),1f to Rail.copy(.08f))))
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=13.dp,vertical=18.dp),
                    verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Logo()
                    Spacer(Modifier.height(11.dp))
                    for(i in 1..4){
                        val on=page==i
                        val shape=RoundedCornerShape(12.dp)
                        Row(Modifier.fillMaxWidth().background(if(on)Cyan.copy(.14f) else Color.Transparent,shape)
                            .then(if(i<page && !busy)Modifier.action(shape){page=i} else Modifier).padding(11.dp),
                            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                            Icon(if(i<page)Ic.CheckCircle else glyphs[i],null,Modifier.size(18.dp),tint=if(i<=page)Cyan else Muted)
                            Text(setupSteps[i],color=if(on)Cyan else Ice,fontSize=14.sp,fontWeight=if(on)FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight().padding(horizontal=if(wide)24.dp else 16.dp,vertical=12.dp),
                verticalArrangement=Arrangement.spacedBy(9.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(setupSteps[page],color=Ice,fontWeight=FontWeight.ExtraBold,fontSize=25.sp,modifier=Modifier.weight(1f))
                    if(!showGuide)Text("$page / 5",color=Cyan,fontWeight=FontWeight.Bold,fontSize=14.sp,letterSpacing=1.sp)
                }
                if(!showGuide)LinearProgressIndicator(progress={page/5f},modifier=Modifier.fillMaxWidth().height(3.dp),color=Cyan,trackColor=Glass)
                DownloadBanner()
                if(preparing && page==5){
                    Text("Preparando todo…",color=Ice,fontSize=21.sp,fontWeight=FontWeight.Bold)
                    Text(if(external.isEmpty())"No hace falta descargar emuladores" else if(plannedFiles.isEmpty())"$configured de ${external.size} sistemas listos" else "$verified de ${plannedFiles.size} descargas verificadas · $configured de ${external.size} sistemas listos",
                        color=Cyan,fontSize=13.sp,maxLines=2)
                    if(failed>0)Text(if(failed==1)"1 descarga no se completó. Baja hasta su fila para reintentar."
                        else "$failed descargas no se completaron. Baja hasta sus filas para reintentar.",color=Gold,fontSize=13.sp)
                    if(authorize)Box(Modifier.focusRequester(main).focusGroup()){
                        Option(Ic.Settings,"Autorizar instalación","Android pedirá permiso para instalar los APK verificados."){
                            runCatching{host.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,("package:"+host.packageName).toUri()))}
                        }
                    }
                }
                AnimatedContent(screen,Modifier.weight(1f).clipToBounds(),
                    transitionSpec={setupTransition()},label="Paso del asistente"){ screen->
                    val step=screen.coerceAtMost(setupSteps.lastIndex)
                    key(step){
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        if(screen==setupSteps.size){
                            val scanningText=model.scanning?.let{"Escaneando · $it juegos detectados"}
                            val mediaText=model.downloading?.let{"Revisando $it de $total juegos"}
                            PreparationRow("Biblioteca",scanningText ?: (if(total==1)"1 juego listo" else "$total juegos listos")+" en "+(if(counts.size==1)"1 sistema" else "${counts.size} sistemas"),busy,!busy && model.ready)
                            val offline=!model.online && mediaText==null
                            PreparationRow("Información",if(offline && identified<total)"Omitido" else "$identified de $total identificados"+(mediaText?.let{" · $it"} ?: ""),
                                mediaText!=null,mediaText==null && identified==total,offline && identified<total)
                            PreparationRow("Portadas","$artwork de $total",
                                mediaText!=null,mediaText==null && artwork==total,offline && artwork<total)
                            val backgroundsDone=model.ready && (!model.carousel || preparedBackgrounds==total)
                            PreparationRow("Fondos",if(model.carousel)"$preparedBackgrounds de $total" else "Tema local",
                                false,backgroundsDone,model.ready && !backgroundsDone)
                            for(system in external){
                                val planned=requestedApps.firstOrNull{it.first==system}?.second
                                val available=found.getValue(system)
                                val selected=host.choice(system)
                                val active=resolveProfile(system,selected,available,hasSecondDisplay)
                                val done=active!=null || selected=="ask"
                                val downloading=planned?.let{emulatorTransfer(it.id)}
                                val apk=planned?.let{verifiedEmulator(it.id)}
                                val name=planned?.name ?: active?.name
                                val detail=when{
                                    done && active!=null -> if(planned!=null && active.id==planned.id)
                                        "Instalado" else "Instalado"
                                    selected=="ask" -> "Se elegirá al abrir un juego"
                                    downloading!=null -> "Descargando · $downloading%"
                                    planned!=null && emulatorInstalling(planned.id) -> "Instalando…"
                                    apk!=null -> "Listo para instalar"
                                    planned!=null -> "Descarga pendiente"
                                    else -> "Pendiente"
                                }
                                PreparationRow(systems.getValue(system)+(name?.let{" · $it"} ?: ""),detail,downloading!=null,done)
                                if(!done && planned!=null)key(system,planned.id){DownloadOption(system,planned.name,planned.id)}
                                if(!done && planned==null)Option(Ic.Settings,"Revisar configuración",systems.getValue(system)){dialog=system}
                                if(done && system=="NDS" && active!=null){
                                    Text("Elige la carpeta de ROMs dentro de "+active.name+".",color=Muted,fontSize=12.sp)
                                }
                            }
                        } else when(step){
                            1->{
                                Row(Modifier.fillMaxWidth().background(Glass,RoundedCornerShape(16.dp)).padding(10.dp),
                                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                                DevicePortrait(Build.MODEL,hasSecondDisplay)
                                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                Text(Build.MODEL,fontSize=20.sp,color=Ice,fontWeight=FontWeight.Bold)
                                Text("%.0f GB · %d núcleos".format(hw.ram/1024.0,hw.cores)+if(hasSecondDisplay)" · 2 pantallas" else "",color=Muted,fontSize=14.sp)
                                }}
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                    for(i in 0..2){
                                        val on=profile==i
                                        val tile=RoundedCornerShape(16.dp)
                                        Column(Modifier.weight(1f).background(if(on)Cyan.copy(.14f) else Glass,tile)
                                            .border(1.dp,if(on)Cyan else Stroke,tile).action(tile){profile=i;deviceDone=false;summaryDone=false}
                                            .padding(if(wide)13.dp else 7.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                                                Icon(listOf(Ic.Bolt,Ic.GridView,Ic.ViewCarousel)[i],null,tint=if(on)Cyan else Ice)
                                                if(on)Icon(Ic.CheckCircle,null,Modifier.size(20.dp),tint=Cyan)
                                            }
                                            Text(levels[i],color=Ice,fontWeight=FontWeight.Bold,fontSize=if(wide)16.sp else 12.sp)
                                            Text(listOf("Lista","Cuadrícula","Carrusel")[i],fontSize=13.sp,color=Muted)
                                            Text(if(i==hw.level)"Sugerido" else " ",color=Cyan,fontSize=12.sp,fontWeight=FontWeight.Bold)
                                        }
                                    }
                                }
                                if(existing)Option(Ic.Tune,"Conservar mis ajustes","",profile<0){profile=-1;deviceDone=false;summaryDone=false}
                                if(hasSecondDisplay)Option(Ic.Cast,"Usar segunda pantalla","",dual){dual=!dual;deviceDone=false;summaryDone=false}
                            }
                            2->{
                                val root=model.root
                                val location=root?.let{runCatching{DocumentsContract.getTreeDocumentId(it.toUri())}.getOrNull()}
                                Option(Ic.FolderOpen,if(root==null)"Elegir carpeta de ROMs" else "Cambiar carpeta",location ?: "Incluye subcarpetas"){
                                    if(!busy)scanner.launch(root?.toUri())
                                }
                                if(busy){
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                    Text("Escaneando… "+model.scanning+" juegos",color=Cyan)
                                }else{
                                    if(status.isNotBlank())Text(status,color=Cyan)
                                    for(row in counts.entries.chunked(if(wide)3 else 2)){
                                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                            for((system,total) in row) Row(Modifier.weight(1f).background(Glass,RoundedCornerShape(13.dp)).padding(8.dp),
                                                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                                ConsoleArt(system,36)
                                                Column {
                                                    Text(systems.getValue(system),color=Ice,fontWeight=FontWeight.Bold,fontSize=13.sp)
                                                    Text(if(total==1)"1 juego" else "$total juegos",color=Cyan,fontSize=12.sp)
                                                }
                                            }
                                            repeat((if(wide)3 else 2)-row.size){Spacer(Modifier.weight(1f))}
                                        }
                                    }
                                }
                            }
                            3->SystemBrowser(counts,found,rev){dialog=it}
                            4->{
                                val tile=RoundedCornerShape(16.dp)
                                Row(Modifier.fillMaxWidth().background(Cyan.copy(.14f),tile).border(1.dp,Cyan,tile).padding(14.dp),
                                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                                    Icon(Ic.CheckCircle,null,tint=Cyan)
                                    Column(Modifier.weight(1f)){
                                        Text("Libretro",color=Ice,fontWeight=FontWeight.Bold,fontSize=15.sp)
                                        Text("Siempre activo · sin cuenta",color=Cyan,fontSize=12.sp)
                                    }
                                }
                                Text("Hasheous · activo por defecto: identifica el juego por el hash de su archivo y trae su descripción de Wikipedia. Solo se envía el hash. Se apaga en Ajustes › Portadas y medios.",color=Muted,fontSize=12.sp)
                                Label("OPCIONALES")
                                ServiceTiles()
                            }
                            5->{
                                val missing=external.filter{host.choice(it)!="ask" && resolveProfile(it,host.choice(it),found.getValue(it))==null}
                                val builtIn=listOf("GB" to "Game Boy","GBA" to "GBA","NES" to "NES","SNES" to "SNES","MD" to "Mega Drive")
                                    .filter{(k,_)->k in counts || (k=="GB" && "GBC" in counts)}.joinToString(" · "){it.second}
                                val rows=buildList{
                                    add(Triple(Ic.Memory,if(profile<0)"Perfil actual" else levels[profile],if(showGuide)"2 pantallas" else "1 pantalla"))
                                    add(Triple(Ic.FolderOpen,"Carpeta",model.root?.let{
                                        runCatching{DocumentsContract.getTreeDocumentId(it.toUri()).substringAfterLast('/')}.getOrNull()
                                    } ?: "Sin vincular"))
                                    if(builtIn.isNotEmpty())add(Triple(Ic.CheckCircle,"Integrados",builtIn))
                                    for(system in external){
                                        val selected=host.choice(system)
                                        add(Triple(Ic.SportsEsports,systems.getValue(system),when{
                                            selected=="ask"->"Preguntar al abrir"
                                            system in missing->"Pendiente"
                                            else->resolveProfile(system,selected,found.getValue(system),hasSecondDisplay)?.name.orEmpty()
                                        }))
                                    }
                                }
                                for(pair in rows.chunked(if(wide)2 else 1))Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                    for((icon,title,detail) in pair)Box(Modifier.weight(1f)){SummaryLine(icon,title,detail)}
                                    if(pair.size<(if(wide)2 else 1))Spacer(Modifier.weight(1f))
                                }
                                if("NDS" in counts)Text("Escanea la carpeta también desde el emulador de Nintendo DS.",color=Gold,fontSize=13.sp)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                    DeckBackButton(onClick=::back)
                    if(preparing){
                        Command(if(loading)Ic.PlayArrow else Ic.Check,if(loading)"En segundo plano" else "Terminar",if(authorize)Modifier else Modifier.focusRequester(main).focusGroup(),compact=true,onClick={
                            if(profile>=0)model.applyProfile(profile,if(hasSecondDisplay)dual else model.panel)
                            else if(hasSecondDisplay)model.saveSecondScreen(dual)
                            saveSetupResume(host,emptyList())
                            finish()
                        })
                    } else if(busy && page<5)Text("Escaneando…",color=Muted) else Command(if(page==5)Ic.Check else Ic.ChevronRight,
                        if(page==5)"Entrar" else "Continuar",compact=true){
                        smart=false // seguir a mano cancela el modo inteligente
                        if(page==1)deviceDone=true
                        if(page==4)servicesReviewed=true
                        if(page<5)page++ else prepare()
                    }
                }
            }
        }
        dialog?.let{s->EmulatorDialog(s){dialog=null;rev++}}
    }
}




@Composable private fun SummaryLine(icon:androidx.compose.ui.graphics.vector.ImageVector,title:String,detail:String){
    Row(Modifier.fillMaxWidth().background(Glass,RoundedCornerShape(14.dp)).padding(12.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Icon(icon,null,tint=Cyan)
        Column(Modifier.weight(1f)){
            Text(title,color=Ice,fontWeight=FontWeight.Bold)
            Text(detail,color=Muted,fontSize=13.sp)
        }
    }
}

/** Normaliza el modelo de Android para buscarlo en el indice de fotos. */
internal fun photoName(model:String)=model.lowercase(java.util.Locale.ROOT).replace("+"," plus ").replace(Regex("[^a-z0-9]+"),"-").trim('-')
// Repositorio aparte para que las fotos no pesen en la app; solo se baja la del equipo y queda en caché.
private const val PHOTOS="https://raw.githubusercontent.com/joshhiie25/omnideck-fotos/main/"
private val photoPath=Regex("[a-z0-9-]+/[a-z0-9-]+[.]jpg")

private fun devicePhotoUrl(context:Context,model:String,manufacturer:String):String?{
    val prefs=context.getSharedPreferences("device_photos",Context.MODE_PRIVATE)
    val cached=prefs.getString("index",null)
    val now=System.currentTimeMillis()
    val index=if(cached!=null && now-prefs.getLong("updated",0) in 0 until 86_400_000L){
        cached
    }else{
        runCatching{
            fetchHttps(PHOTOS+"index.json"){input->
                val output=ByteArrayOutputStream()
                transfer(input,output,64*1024L)
                output.toString("UTF-8")
            }.also{json->
                JSONObject(json)
                prefs.edit().putString("index",json).putLong("updated",now).apply()
            }
        }.getOrNull() ?: cached
    } ?: return null
    return runCatching{
        val photos=JSONObject(index)
        val key=photoName(model)
        val path=photos.optString(key).ifEmpty{photos.optString(photoName("$manufacturer $model"))}
        path.takeIf(photoPath::matches)?.let{PHOTOS+it}
    }.getOrNull()
}

/** Foto del equipo; mientras no llega (o si no hay de ese modelo), un dibujo. */
@Composable private fun DevicePortrait(model:String,dual:Boolean){
    val context=LocalContext.current.applicationContext
    val url by produceState<String?>(null,context,model){
        value=withContext(Dispatchers.IO){devicePhotoUrl(context,model,Build.MANUFACTURER)}
    }
    var loaded by remember(url){mutableStateOf(false)}
    Box(Modifier.size(150.dp,94.dp).clip(RoundedCornerShape(12.dp)),contentAlignment=Alignment.Center){
        if(!loaded)DeviceDrawing(dual)
        if(url!=null)coil.compose.AsyncImage(url,model,Modifier.matchParentSize(),
            contentScale=ContentScale.Crop,onSuccess={loaded=true})
        if(loaded)Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color.Transparent,Color.Transparent,Rail.copy(.84f)))))
    }
}

@Composable private fun DeviceDrawing(dual:Boolean){
    val accent=Cyan
    Canvas(Modifier.size(116.dp,90.dp)){
        val unit=size.width/116f
        fun shell(x:Float,y:Float,w:Float,h:Float,r:Float,color:Color){
            drawRoundRect(color,androidx.compose.ui.geometry.Offset(x*unit,y*unit),
                androidx.compose.ui.geometry.Size(w*unit,h*unit),androidx.compose.ui.geometry.CornerRadius(r*unit))
        }
        fun display(x:Float,y:Float,w:Float,h:Float){
            shell(x,y,w,h,5f,Color(0xff070c18))
            shell(x+3,y+3,w-6,h-6,3f,accent.copy(.43f))
        }
        val top=if(dual)38f else 23f
        if(dual){
            shell(10f,2f,96f,35f,8f,Color(0xff657797))
            display(15f,5f,86f,29f)
        }
        shell(4f,top,108f,43f,15f,Color(0xff657797))
        display(31f,top+4,54f,35f)
        for(x in listOf(18f,98f)){
            drawCircle(Color(0xff161e31),6*unit,androidx.compose.ui.geometry.Offset(x*unit,(top+14)*unit))
            drawCircle(accent.copy(.6f),3*unit,androidx.compose.ui.geometry.Offset(x*unit,(top+30)*unit))
        }
    }
}




@Composable private fun PreparationRow(title:String,detail:String,running:Boolean,complete:Boolean,skipped:Boolean=false){
    Row(Modifier.fillMaxWidth().background(Glass,RoundedCornerShape(13.dp)).padding(10.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        if(running)CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp)
        else Icon(if(complete)Ic.CheckCircle else Ic.Pending,null,Modifier.size(20.dp),
            tint=if(complete)Color(0xff72ebba) else if(skipped)Muted else Gold)
        Column(Modifier.weight(1f)){
            Text(title,color=Ice,fontWeight=FontWeight.Bold,fontSize=14.sp)
            Text(detail,color=Muted,fontSize=13.sp,lineHeight=17.sp)
        }
    }
}

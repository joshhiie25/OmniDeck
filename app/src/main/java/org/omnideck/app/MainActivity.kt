@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package org.omnideck.app

import android.content.Intent
import androidx.core.net.toUri
import android.view.Window
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.*
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.Icons
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest

// Intercept controller events before the focused Compose element consumes them.
// Leave all remaining keys and other window events to the original callback.
fun ComponentActivity.gameKeys(block: (KeyEvent, Window.Callback) -> Boolean) {
    val original=window.callback
    window.callback=object: Window.Callback by original {
        override fun dispatchKeyEvent(event:KeyEvent) = block(event,original)
    }
}

class MainActivity: ComponentActivity() {
    private var returnCleanup:Job?=null
    override fun onResume(){
        super.onResume()
        if(AdbAccess.supported && !AdbAccess.needsPairing(this))lifecycleScope.launch{AdbAccess.connect(this@MainActivity)}
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){
        super.onWindowFocusChanged(hasFocus)
        returnCleanup?.cancel()
        if(hasFocus) returnCleanup=lifecycleScope.launch {
            // Some external emulators briefly return focus during their display handoff.
            delay(700)
            if(window.decorView.hasWindowFocus())ExternalReturn.close()
        }
    }
    override fun onDestroy(){
        ExternalReturn.close()
        super.onDestroy()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        immersive()
        gameKeys(::handleController)
        setContent { DeckTheme { DeckNoticeLayer { Artwork { Library() } } } }
    }
    private var shortcut:((Int)->Unit)?=null
    fun setController(action:((Int)->Unit)?) { shortcut=action }
    private fun handleController(event: KeyEvent, previous:Window.Callback):Boolean {
        if(event.keyCode in listOf(KeyEvent.KEYCODE_BUTTON_L1,KeyEvent.KEYCODE_BUTTON_R1,
                KeyEvent.KEYCODE_BUTTON_X,KeyEvent.KEYCODE_BUTTON_Y)) {
            if(event.action==KeyEvent.ACTION_DOWN && event.repeatCount==0) shortcut?.invoke(event.keyCode)
            return true
        }
        when(event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> return previous.dispatchKeyEvent(KeyEvent(event.downTime,event.eventTime,event.action,KeyEvent.KEYCODE_DPAD_CENTER,event.repeatCount,event.metaState,event.deviceId,event.scanCode,event.flags,event.source))
            KeyEvent.KEYCODE_BUTTON_B -> {
                if (event.action==KeyEvent.ACTION_UP) onBackPressedDispatcher.onBackPressed()
                return true
            }
        }
        return previous.dispatchKeyEvent(event)
    }
}

private val sections=listOf("Biblioteca","Favoritos","Recientes","Ajustes","Descargas")
private val icons=listOf(Ic.GridView,Ic.Star,Ic.History,Ic.Settings,Ic.CloudDownload)
private val sortNames=listOf("Predeterminado","Título A–Z","Título Z–A","Última partida")

@Composable private fun Tabs(index:Int,wide:Boolean,change:(Int)->Unit) {
    @Composable fun Item(i:Int){
        val current=index==i
        val shape=RoundedCornerShape(15.dp)
        Column(Modifier.size(if(wide) 48.dp else 76.dp,if(wide) 47.dp else 55.dp)
            .background(if(current) Cyan.copy(.14f) else Color.Transparent,shape)
            .action(shape){ change(i) },horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(3.dp,Alignment.CenterVertically)) {
            Icon(icons[i],if(wide) sections[i] else null,Modifier.size(23.dp),tint=if(current) Cyan else Muted)
            if(!wide) Text(sections[i],fontSize=10.sp,color=if(current) Cyan else Muted,fontWeight=FontWeight.Medium)
        }
    }
    if(wide) {
        Column(Modifier.fillMaxHeight().width(70.dp).background(Brush.horizontalGradient(listOf(Rail,Rail.copy(.8f),Color.Transparent))).padding(vertical=12.dp)
            .verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Image(painterResource(R.drawable.brand),"OmniDeck",Modifier.size(53.dp).clip(CircleShape))
            Spacer(Modifier.height(4.dp))
            repeat(5){ Item(it) }
        }
    } else Row(Modifier.fillMaxWidth().background(Rail).padding(vertical=6.dp),
        horizontalArrangement=Arrangement.SpaceEvenly){ repeat(5){ Item(it) } }
}

@Composable fun Library(model: LibraryModel=viewModel()) {
    val ctx=LocalContext.current
    val hostActivity=LocalActivity.current as MainActivity
    LaunchedEffect(hostActivity){refreshEmulatorProfiles(hostActivity.applicationContext)}
    LaunchedEffect(model){model.messages.collectLatest{deckNotice(it)}}
    val hasSecondDisplay=hasDeckDisplay(hostActivity)
    val useSecondDisplay=hasSecondDisplay && model.panel
    ConfigureInstalledDownloads(hostActivity){message->
        deckNotice(message)
    }
    // Se decide antes de emparejar: si el proceso se reinicia por el camino, ya no parecería la primera apertura.
    var wizard by rememberSaveable { mutableStateOf(model.showWelcome()) }
    AdbAccess.changes // vuelve a mirar al emparejar
    if(AdbAccess.needsPairing(ctx)){
        if(hasSecondDisplay && (model.panel || wizard && !model.hasPriorSettings()))SetupSecondary(hostActivity,-1)
        ConnectGate()
        return
    }
    var videoPlaying by remember{mutableStateOf(false)}
    MenuMusic(model.musicTrack,model.customMusic,model.musicVolume,videoPlaying)
    val wizardEntrance=screenEntrance(wizard,wizard)
    if(wizard){
        Setup(model,hasSecondDisplay,wizardEntrance){model.markWelcomeSeen();wizard=false}
        return
    }
    val mode=LocalInputModeManager.current
    coverLoading=model.downloading!=null
    val raw by model.games.collectAsState()
    val games=remember(raw,model.extras,model.changes){ raw.map{g->
        val custom=model.changes[g.id]
        val auto=model.extras[g.id]
        if(g.demo>=0)g else g.copy(title=prettyTitle(custom?.title ?: auto?.title ?: g.title),cover=custom?.image ?: g.cover ?: auto?.image)
    } }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var sortOpen by remember { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var profile by rememberSaveable { mutableStateOf(false) }
    var detailId by rememberSaveable { mutableStateOf<String?>(null) }
    var last by rememberSaveable { mutableStateOf<String?>(null) }
    val detail=remember(games,detailId){detailId?.let{key->games.firstOrNull { it.id==key }}}
    val grid=rememberLazyGridState()
    val scope=rememberCoroutineScope()

    fun closeSearch() { searching=false; query="" }
    fun change(i:Int){
        page=i
        profile=false
        last=null
        detailId=null
        filter=""
        closeSearch()
        scope.launch { grid.scrollToItem(0) }
    }
    val folder=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if(uri!=null){ change(0); model.scan(uri) }
    }
    val pick:()->Unit={ if(model.scanning==null) folder.launch(model.root?.let { it.toUri() }) }
    var routeRevision by remember { mutableIntStateOf(0) }
    var emulatorSystem by remember { mutableStateOf<String?>(null) }
    val launch:(Game)->Unit={ g ->
        if(g.system=="PSP" && g.location.toUri().lastPathSegment?.endsWith(".zip",true)==true){
            deckNotice("Extrae el juego ZIP a ISO o CSO para abrirlo en PPSSPP.")
        }else if(ctx.runsInternally(g)) {
            ctx.startActivity(Intent(ctx,PlayerActivity::class.java)
                .putExtra("id",g.id).putExtra("system",g.system)
                .putExtra("secondScreenEnabled",model.panel))
        } else if(hostActivity.openExternal(g){ emulator->
            if(useSecondDisplay)ExternalReturn.show(hostActivity,g,model.details(g.id),emulator)
        }) {
            model.launched(g)
        } else {
            ExternalReturn.close()
            emulatorSystem=g.system
        }
    }
    emulatorSystem?.let { EmulatorDialog(it){emulatorSystem=null; routeRevision++} }
    BackHandler(profile || detailId!=null || searching || page!=0 || filter.isNotEmpty()) {
        when {
            profile -> profile=false
            detailId!=null -> detailId=null
            searching -> closeSearch()
            filter.isNotEmpty() -> filter=""
            else -> change(0)
        }
    }
    val source = remember(games,page) {
        games.filter { it.demo<0 && when(page){ 1->it.favorite; 2->it.played>0; else->true } }
    }
    val lookup by produceState<SearchIndex?>(null,games){
        value=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){SearchIndex(games)}
    }
    val counts=remember(source){source.groupingBy{it.system}.eachCount()}
    val shown=remember(source,filter,sort,query,page,lookup) {
        val index=lookup
        val key=query.normalized().trim()
        val filtered=source.filter {
            (filter.isEmpty() || it.system==filter || (filter=="demo"&&it.demo>=0)) &&
                (key.isEmpty() || index?.matches(it,key) ?: (key in it.title.normalized() || key in systems.getValue(it.system).normalized() || key in it.system.lowercase()))
        }
        when(if(page==2 && sort==0) 3 else sort) {
            1 -> filtered.sortedBy { index?.title(it) ?: it.title.normalized() }
            2 -> filtered.sortedByDescending { index?.title(it) ?: it.title.normalized() }
            3 -> filtered.sortedByDescending { it.played }
            else -> filtered
        }
    }
    val indices=remember(shown){shown.withIndex().associate{it.value.id to it.index}}
    val activeGame=detail ?: indices[last]?.let{shown[it]} ?: shown.firstOrNull()
    if(useSecondDisplay){
        CompanionPanel(model,page,profile,
            goto={emulatorSystem=null;sortOpen=false;change(it)},
            openProfile={emulatorSystem=null;sortOpen=false;change(page);profile=true})
    }
    val activity=LocalActivity.current as MainActivity
    val shortcuts by rememberUpdatedState<(Int)->Unit> { code ->
        if(!sortOpen) when(code) {
            KeyEvent.KEYCODE_BUTTON_L1 -> if(detail!=null) detailTab=(detailTab+detailTabs-1)%detailTabs else change((page+4)%5)
            KeyEvent.KEYCODE_BUTTON_R1 -> if(detail!=null) detailTab=(detailTab+1)%detailTabs else change((page+1)%5)
            KeyEvent.KEYCODE_BUTTON_X -> if(page<3) activeGame?.let { g-> model.star(g) }
            KeyEvent.KEYCODE_BUTTON_START -> if(detail==null && page<3 && !searching) activeGame?.let{detailId=it.id}
            KeyEvent.KEYCODE_BUTTON_Y -> if(detail==null && page<3) { if(searching) closeSearch() else searching=true }
        }
    }
    DisposableEffect(activity) {
        activity.setController { shortcuts(it) }
        onDispose { activity.setController(null) }
    }
    LaunchedEffect(model.scanning,remember(games){games.count { it.demo<0 }},query) {
        if(model.scanning==null && page==0 && last==null && filter.isBlank()) grid.scrollToItem(0)
    }
    val pageEntrance=screenEntrance(Triple(page,profile,detail?.id),profile || detail!=null || page!=0)
    BoxWithConstraints(Modifier.fillMaxSize().then(wizardEntrance).background(Brush.linearGradient(
        wallColors))
        .displayCutoutPadding().imePadding()) {
        val wide=maxWidth>maxHeight && maxWidth>=550.dp
        val deckWidth=maxWidth
        val compact=maxHeight<400.dp
        Column(Modifier.fillMaxSize()){
            Row(Modifier.weight(1f)){
                // Con segunda pantalla la navegación va en sus mosaicos (como DroidDeck); sin ella se mantiene el riel.
                if(wide && !useSecondDisplay) Tabs(page,true,::change)
                Box(Modifier.weight(1f).clipToBounds().then(pageEntrance)) {
                    when {
                        profile -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=if(wide) 20.dp else 12.dp,vertical=14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                DeckBackButton{profile=false}
                                Text("Perfil y mandos",fontSize=24.sp,fontWeight=FontWeight.Bold,color=Ice)
                            }
                            ProfilePage(model)
                        }
                        detail!=null -> key(routeRevision) { GamePage(model,detail,model.details(detail.id),wide,{ detailId=null },{ model.star(detail) },{ launch(detail) },{videoPlaying=it}) }
                        page==3 -> Settings(model,wide,hasSecondDisplay,pick){wizard=true}
                        page==4 -> DownloadsPage(model,wide)
                        else -> Column(Modifier.fillMaxSize().padding(horizontal=if(wide) 20.dp else 12.dp)) {
                            val gap=if(compact) 5.dp else 12.dp
                            Spacer(Modifier.height(gap))
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Row(Modifier.weight(1f).clipToBounds().horizontalScroll(rememberScrollState()).padding(horizontal=4.dp,vertical=3.dp),
                                horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                                @Composable fun Filter(id:String,title:String,icon:Boolean=false) {
                                    val on=filter==id
                                    Row(Modifier.height(36.dp).background(if(on) Cyan.copy(.135f) else Ink.copy(.58f),CircleShape)
                                        .drawBehind{ if(on) drawRoundRect(Cyan,androidx.compose.ui.geometry.Offset(size.width/2-12.dp.toPx(),size.height-3.dp.toPx()),
                                            androidx.compose.ui.geometry.Size(24.dp.toPx(),3.dp.toPx()),androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())) }
                                        .border(1.dp,if(on) Cyan.copy(.66f) else Stroke,CircleShape)
                                        .action(CircleShape){filter=id;scope.launch{grid.scrollToItem(0)}}
                                        .padding(horizontal=13.dp),verticalAlignment=Alignment.CenterVertically,
                                        horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                                        if(icon) Icon(if(id=="") Ic.Apps else if(id=="demo") Ic.SportsEsports else Ic.Folder,
                                            null,Modifier.size(16.dp),tint=if(on) Cyan else Muted)
                                        else Box(Modifier.size(7.dp).background(systemColor(id),CircleShape))
                                        Text(title,fontSize=13.sp,fontWeight=FontWeight.SemiBold,color=if(on) Cyan else Ice)
                                    }
                                }
                                Filter("","Todos",true)
                                systems.forEach { (id,title) ->
                                    val count=counts[id] ?: 0
                                    if(count>0) Filter(id,if(wide) title else id)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Avatar(model.avatar,(if(wide) 42 else if(deckWidth<360.dp) 32 else 38).dp,
                                Modifier.zIndex(1f).background(Rail,CircleShape).action(CircleShape){profile=true})
                            }
                            Spacer(Modifier.height(gap))
                            Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal=4.dp),
                                horizontalArrangement=Arrangement.spacedBy(7.dp),verticalAlignment=Alignment.CenterVertically) {
                                if(searching) {
                                    val focus=remember { FocusRequester() }
                                    val keyboard=LocalSoftwareKeyboardController.current
                                    Row(Modifier.weight(1f).height(44.dp).background(Glass,CircleShape)
                                        .padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically) {
                                        Icon(Ic.Search,null,tint=Muted)
                                        Spacer(Modifier.width(8.dp))
                                        BasicTextField(query,{query=it}, Modifier.weight(1f).focusRequester(focus),
                                            textStyle=TextStyle(color=Ice,fontSize=16.sp),singleLine=true,cursorBrush=SolidColor(Cyan),
                                            keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
                                            keyboardActions=KeyboardActions(onSearch={keyboard?.hide()}),
                                            decorationBox={ inner -> if(query.isEmpty()) Text("Título o sistema",color=Muted);inner() })
                                    }
                                    Tool(Ic.Close,"Cerrar búsqueda"){ closeSearch() }
                                    LaunchedEffect(Unit){ focus.requestFocus() }
                                } else {
                                    val toolSize=if(wide) 42 else if(deckWidth<360.dp) 32 else 38
                                    Tool(Ic.Search,"Buscar",size=toolSize){ searching=true }
                                    Text(sections[page]+"  ·  ${shown.size}",Modifier.weight(1f).padding(start=6.dp),fontWeight=FontWeight.SemiBold,
                                        fontSize=if(wide) 16.sp else 14.sp,color=Muted,maxLines=1)
                                    Box {
                                        Tool(Icons.AutoMirrored.Rounded.Sort,"Ordenar",active=sort!=0,size=toolSize){ sortOpen=true }
                                        DropdownMenu(sortOpen,{sortOpen=false}) {
                                            sortNames.forEachIndexed { i,name ->
                                                DropdownMenuItem(text={ Text(name) },trailingIcon={ if(i==sort) Icon(Ic.Done,null) },
                                                    onClick={ sort=i; sortOpen=false; scope.launch { grid.scrollToItem(0) } })
                                            }
                                        }
                                    }
                                    Tool(if(model.listMode) Ic.GridView else if(model.carousel) Icons.AutoMirrored.Rounded.ViewList else Ic.ViewCarousel,"Cambiar vista",size=toolSize){ model.toggleView() }
                                    Tool(Ic.Sync,"Volver a escanear",size=toolSize){ model.root?.let{model.scan(it.toUri())} ?: pick() }
                                }
                            }
                            Spacer(Modifier.height(gap))
                            if(model.scanning!=null){
                                Text("Explorando carpeta…  ${model.scanning}",fontSize=13.sp,color=Cyan)
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                            PullToRefreshBox(model.scanning!=null,{ model.root?.let{model.scan(it.toUri())} ?: pick() },Modifier.weight(1f).fillMaxWidth()){
                            if(shown.isEmpty()) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
                                Column(Modifier.verticalScroll(rememberScrollState()).padding(10.dp),
                                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
                                    Icon(icons[page],null,Modifier.size(38.dp),tint=Cyan)
                                    Text(when {
                                        !model.ready -> "Preparando biblioteca…"
                                        filter!="" || query!="" -> "No hay coincidencias"
                                        page==1 -> "Marca la estrella de un juego para verlo aquí."
                                        page==2 -> "Aquí aparecerán tus últimas partidas."
                                        else -> "Selecciona una carpeta con tus juegos."
                                    },color=Ice)
                                    if(filter!="" || searching) Command(Ic.ClearAll,"Quitar filtros"){ filter="";closeSearch() }
                                    else if(page==0) Command(Ic.CreateNewFolder,"Elegir carpeta",onClick=pick)
                                    else Command(Ic.GridView,"Ver biblioteca"){ change(0) }
                                }
                            } else if(model.carousel && activeGame!=null) {
                                Box(Modifier.fillMaxSize()){
                                    key(page,filter,sort,query,remember(shown){Any()}){
                                        Spotlight(shown,activeGame,searching,{last=it.id},{detailId=it.id},{launch(it)},{model.extras[it.id]?.logo},
                                            {g->model.extras[g.id]?.details.orEmpty().split("  ·  ").map{it.trim()}.filter{it.isNotBlank() && !it.startsWith("Posible")}},
                                            {g->model.changes[g.id]?.details?.takeIf{it.isNotBlank()}})
                                    }
                                }
                            } else BoxWithConstraints(Modifier.fillMaxSize()) {
                                val columns=if(model.listMode) 1 else if(wide) (maxWidth.value/110).toInt().coerceIn(3,8)
                                    else (maxWidth.value/158).toInt().coerceIn(2,5)
                                val focus=remember { FocusRequester() }
                                val target=activeGame?.id ?: shown.first().id
                                var folded by rememberSaveable { mutableStateOf("") }
                                val sectioned=page==0 && filter.isEmpty() && query.isEmpty() && sort==0 && !model.listMode
                                val sections=remember(shown,sectioned){
                                    if(!sectioned) listOf("" to shown) else {
                                        val fav=shown.filter{it.favorite}
                                        val recent=shown.filter{!it.favorite && it.played>0}.sortedByDescending{it.played}.take(12)
                                        val used=(fav+recent).map{it.id}.toSet()
                                        listOf("Favoritos" to fav,"Recientes" to recent,"Todos" to shown.filter{it.id !in used}).filter{it.second.isNotEmpty()}
                                    }
                                }
                                LazyVerticalGrid(GridCells.Fixed(columns),state=grid,
                                    horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(12.dp),
                                    contentPadding=PaddingValues(bottom=10.dp)) {
                                    for((name,list) in sections){
                                        if(name.isNotEmpty()) item(key="h-$name",span={GridItemSpan(maxLineSpan)}){
                                            SectionHeader(name,list.size,name !in folded){ folded=if(name in folded) folded.replace("$name|","") else folded+"$name|" }
                                        }
                                        if(name.isEmpty() || name !in folded) items(list,key={it.id}) { game ->
                                            GameTile(game,model.listMode,false,(if(game.id==target) Modifier.focusRequester(focus) else Modifier).animateItem()
                                                .onFocusChanged { if(it.isFocused) last=game.id },
                                                info={last=game.id;detailId=game.id}) {
                                                last=game.id
                                                launch(game)
                                            }
                                        }
                                    }
                                }
                                LaunchedEffect(page,searching){ if(!searching) { withFrameNanos { }; mode.requestInputMode(InputMode.Keyboard); runCatching { focus.requestFocus() } } }
                            }
                            }
                            if(wide && !compact) {
                                Row(Modifier.fillMaxWidth().height(39.dp).padding(horizontal=4.dp),
                                    horizontalArrangement=Arrangement.spacedBy(16.dp),verticalAlignment=Alignment.CenterVertically) {
                                    Hint("A","Jugar")
                                    Hint("START","Detalles (o mantener)")
                                    Hint("X","Favorito")
                                    Hint("Y","Buscar")
                                    Hint("LB  RB","Sección")
                                    Spacer(Modifier.weight(1f))
                                    if(deckWidth>690.dp) Text("OmniDeck   /   "+appVersion(LocalContext.current),color=Muted,fontSize=11.sp)
                                }
                            }
                        }
                    }
                }
            }
            if(!wide && !useSecondDisplay && !searching) Tabs(page,false,::change)
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(end=14.dp,bottom=if(wide) 46.dp else 76.dp).widthIn(max=250.dp)){if(!useSecondDisplay && page!=4 && detail==null)DownloadBanner(model)}
    }
}



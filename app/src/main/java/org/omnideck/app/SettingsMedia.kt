package org.omnideck.app

import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Un campo de clave: guardada se muestra vacío con una pista; no se vuelve a mostrar el valor. */
@Composable private fun KeyField(label: String, saved: Boolean, hidden: Boolean, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        placeholder = { if (saved) Text("Guardada · escribe para reemplazar") },
        visualTransformation = if (hidden) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None)
}

@Composable private fun Card(title: String, state: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Glass, RoundedCornerShape(14.dp)).padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Ice, fontSize = 16.sp)
            Text(state, color = if (state.startsWith("Conectad")) Cyan else Muted, fontSize = 13.sp)
        }
        content()
    }
}

@Composable private fun KeyActions(saved: Boolean, canSave: Boolean, save: suspend () -> KeyCheck, forget: () -> Unit, changed: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<KeyCheck?>(null) }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    status?.let { Text(it.message, color = if (it.ok) Cyan else Gold, fontSize = 13.sp) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Command(Ic.Check, "Guardar y comprobar", primary = false, compact = true) {
            if (canSave && !busy) { busy = true; status = null
                scope.launch { val r = withContext(Dispatchers.IO) { save() }; busy = false; status = r; if (r.ok) changed() } }
        }
        if (saved) Command(Ic.Delete, "Quitar", primary = false, compact = true) { forget(); status = null; changed() }
    }
}

/** Servicios con clave, opcionales: cada uno es una tarjeta independiente. */
enum class ArtService(val label: String, val blurb: String) {
    TheGamesDB("TheGamesDB", "Portadas y fondos"), SteamGridDB("SteamGridDB", "Portadas y fondos HD"),
    IGDB("IGDB", "Portadas, fondos y descripción"), RetroAchievements("RetroAchievements", "Logros")
}
fun serviceConnected(c: android.content.Context, s: ArtService) = when (s) {
    ArtService.TheGamesDB -> Secrets.has(c, Secrets.TGDB)
    ArtService.SteamGridDB -> Secrets.has(c, Secrets.SGDB)
    ArtService.IGDB -> Secrets.has(c, Secrets.IGDB_ID) && Secrets.has(c, Secrets.IGDB_SECRET)
    ArtService.RetroAchievements -> Secrets.has(c, Secrets.RA_TOKEN)
}

@Composable fun ServiceCard(service: ArtService, changed: () -> Unit = {}) {
    val ctx = LocalContext.current
    var rev by remember { mutableIntStateOf(0) }
    val bump = { rev++; changed() }
    key(rev) {
        val saved = serviceConnected(ctx, service)
        when (service) {
            ArtService.TheGamesDB -> {
                var k by remember { mutableStateOf("") }
                Card(service.label, if (saved) "Conectado" else "Sin conectar") {
                    KeyField("API key", saved, true, k) { k = it.trim() }
                    KeyActions(saved, k.isNotBlank(), { checkTgdb(k).also { if (it.ok) Secrets.put(ctx, Secrets.TGDB, k) } }, { Secrets.put(ctx, Secrets.TGDB, null) }, bump)
                }
            }
            ArtService.SteamGridDB -> {
                var k by remember { mutableStateOf("") }
                Card(service.label, if (saved) "Conectado" else "Sin conectar") {
                    KeyField("API key", saved, true, k) { k = it.trim() }
                    KeyActions(saved, k.isNotBlank(), { checkSgdb(k).also { if (it.ok) Secrets.put(ctx, Secrets.SGDB, k) } }, { Secrets.put(ctx, Secrets.SGDB, null) }, bump)
                }
            }
            ArtService.IGDB -> {
                var id by remember { mutableStateOf("") }; var sec by remember { mutableStateOf("") }
                Card(service.label, if (saved) "Conectado" else "Sin conectar") {
                    KeyField("Client ID", saved, false, id) { id = it.trim() }
                    KeyField("Client Secret", saved, true, sec) { sec = it.trim() }
                    KeyActions(saved, id.isNotBlank() && sec.isNotBlank(),
                        { checkIgdb(id, sec).also { if (it.ok) { Secrets.put(ctx, Secrets.IGDB_ID, id); Secrets.put(ctx, Secrets.IGDB_SECRET, sec) } } },
                        { Secrets.put(ctx, Secrets.IGDB_ID, null); Secrets.put(ctx, Secrets.IGDB_SECRET, null) }, bump)
                }
            }
            ArtService.RetroAchievements -> RetroAchievementsCard(bump)
        }
    }
}

/** Mosaico de servicios para la bienvenida: un toque abre solo el que quieras conectar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ServiceTiles() {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf<ArtService?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    key(tick) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 2) {
            for (s in ArtService.entries) {
                val on = serviceConnected(ctx, s); val shape = RoundedCornerShape(16.dp)
                Row(Modifier.weight(1f).heightIn(min = 76.dp).background(if (on) Cyan.copy(.14f) else Glass, shape)
                    .border(1.dp, if (on) Cyan else Stroke, shape).action(shape) { open = s }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(if (on) Ic.CheckCircle else Ic.AddCircleOutline, null, tint = if (on) Cyan else Muted)
                    Column(Modifier.weight(1f)) {
                        Text(s.label, color = Ice, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                        Text(if (on) "Conectado" else s.blurb, color = if (on) Cyan else Muted, fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
    open?.let { s ->
        Dialog(onDismissRequest = { open = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxWidth(.7f).widthIn(max = 560.dp).heightIn(max = 620.dp).clip(RoundedCornerShape(24.dp))
                .background(Panel).border(1.dp, Stroke, RoundedCornerShape(24.dp)).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ServiceCard(s) { tick++ }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { Button(onClick = { open = null }) { Text("Listo") } }
            }
        }
    }
}

/** Todos los servicios, para Ajustes. */
@Composable fun ProviderCards() {
    for (s in listOf(ArtService.TheGamesDB, ArtService.SteamGridDB, ArtService.IGDB)) ServiceCard(s)
    Text("Las claves se guardan cifradas en este dispositivo.", color = Muted, fontSize = 12.sp)
}

/** Cuenta de RetroAchievements. Se guarda el token de sesión, nunca la contraseña. */
@Composable fun RetroAchievementsCard(changed: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var rev by remember { mutableIntStateOf(0) }
    var user by remember { mutableStateOf("") }; var pass by remember { mutableStateOf("") }
    var st by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }
    val who = key(rev) { Secrets.get(ctx, Secrets.RA_USER).takeIf { Secrets.has(ctx, Secrets.RA_TOKEN) } }
    Card("RetroAchievements", if (who != null) "Conectado como $who" else "Sin conectar") {
        if (who == null) {
            OutlinedTextField(user, { user = it.trim() }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Usuario") })
            OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Contraseña") },
                visualTransformation = PasswordVisualTransformation())
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        st?.let { Text(it, color = if (it.startsWith("Sesión")) Cyan else Gold, fontSize = 13.sp) }
        if (who == null) Command(Ic.Check, "Iniciar sesión", primary = false, compact = true) {
            if (user.isNotBlank() && pass.isNotEmpty() && !busy) {
                busy = true; st = null
                val u = user; val p = pass
                scope.launch {
                    val r = withContext(Dispatchers.IO) { raLogin(u, p) }
                    busy = false; st = r.message
                    if (r.ok) { Secrets.put(ctx, Secrets.RA_USER, r.user); Secrets.put(ctx, Secrets.RA_TOKEN, r.token); pass = ""; rev++; changed() }
                }
            }
        } else Command(Ic.Delete, "Cerrar sesión", primary = false, compact = true) {
            Secrets.put(ctx, Secrets.RA_USER, null); Secrets.put(ctx, Secrets.RA_TOKEN, null); st = null; rev++; changed()
        }
        Text("La contraseña no se guarda. Los logros en partida llegarán más adelante.", color = Muted, fontSize = 12.sp)
    }
}

@Composable private fun Pick(label: String, on: Boolean, click: () -> Unit) {
    FilterChip(on, click, { Text(label) }, leadingIcon = { if (on) Icon(Ic.Check, null, Modifier.size(18.dp)) })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { Label(title); content() }
}

private fun sourceNote(s: ArtSource?) = when (s) {
    null -> "Pregunta a cada servicio conectado y muestra todo lo que encuentren."
    ArtSource.SteamGridDB -> "Portadas verticales y fondos anchos de la comunidad."
    ArtSource.IGDB -> "Portadas, ilustraciones y capturas de IGDB."
    ArtSource.TheGamesDB -> "Cajas frontales, fondos y capturas de TheGamesDB."
    ArtSource.Nintendo -> "Iconos y fondos del catálogo público de Nintendo Switch."
    ArtSource.Libretro -> "Portadas y pantallas de título de la base pública de Libretro. Sin cuenta."
}

/** Descarga masiva: qué, a qué juegos y de dónde, con opciones en fichas. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun BatchDialog(m: LibraryModel, close: () -> Unit) {
    val ctx = LocalContext.current
    val all by m.games.collectAsState()
    val present = remember(all) { all.filter { it.demo < 0 }.map { it.system }.distinct() }
    var covers by remember { mutableStateOf(true) }; var bgs by remember { mutableStateOf(true) }; var info by remember { mutableStateOf(false) }
    var missing by remember { mutableStateOf(true) }
    var source by remember { mutableStateOf<ArtSource?>(null) }
    var chosen by remember { mutableStateOf(present.toSet()) }
    val ready = ArtSource.entries.filter { connected(ctx, it) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(24.dp)
        Column(Modifier.fillMaxWidth(.8f).widthIn(max = 760.dp).heightIn(max = 640.dp).clip(shape).background(Panel, shape)
            .border(1.dp, Stroke, shape).padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Descargar para la biblioteca", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Ice)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Section("QUÉ") { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pick("Portadas", covers) { covers = !covers }; Pick("Fondos", bgs) { bgs = !bgs }
                    Pick("Descripción (IGDB)", info) { info = !info } } }
                Section("JUEGOS") { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pick("Solo los que faltan", missing) { missing = !missing }
                    Pick("Todos los sistemas", chosen.size == present.size) { chosen = if (chosen.size == present.size) emptySet() else present.toSet() }
                    for (sys in present) Pick(systems.getValue(sys), sys in chosen) { chosen = if (sys in chosen) chosen - sys else chosen + sys }
                } }
                Section("DE DÓNDE") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pick("Todas", source == null) { source = null }
                        for (s in ready) Pick(s.label, source == s) { source = s }
                    }
                    Text(sourceNote(source), color = Muted, fontSize = 12.5.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = close) { Text("Cancelar") }
                Button(enabled = (covers || bgs || info) && chosen.isNotEmpty() && ready.isNotEmpty(),
                    onClick = { m.runArtBatch(LibraryModel.ArtBatch(covers, bgs, info, source, missing, chosen)); close() }) { Text("Descargar") }
            }
        }
    }
}

@Composable internal fun VideoProviderSettings(){
    val context=LocalContext.current
    var configured by remember{mutableStateOf(GameClips.configured(context))}
    var editing by remember{mutableStateOf(false)}
    var id by remember{mutableStateOf("")}
    var password by remember{mutableStateOf("")}
    var failed by remember{mutableStateOf(false)}
    Option(Ic.VideoLibrary,"ScreenScraper",
        if(configured) "Credenciales de desarrollador guardadas" else "Configura las credenciales de desarrollador para buscar videos."){
        editing=!editing
    }
    if(editing){
        KeyField("Identificador de desarrollador",configured,false,id){id=it}
        KeyField("Contraseña de desarrollador",configured,true,password){password=it}
        Button(enabled=id.isNotBlank() && password.isNotBlank(),onClick={
            failed=runCatching{GameClips.save(context,id,password)}.isFailure
            if(!failed){id="";password="";configured=true;editing=false}
        }){Text("Guardar")}
        if(failed)Text("No se pudieron guardar las credenciales.",color=Gold)
    }
}

@Composable private fun SavedGameArt(model:LibraryModel,game:Game){
    val extra=model.extras[game.id]
    val cover=model.changes[game.id]?.image ?: game.cover ?: extra?.image
    val images=listOfNotNull(cover?.let{"Portada" to it},model.backgrounds[game.id]?.let{"Fondo" to it},
        extra?.logo?.let{"Logo" to it})
    val video=model.videos[game.id]!=null
    val info=!model.changes[game.id]?.details.isNullOrBlank() || !extra?.details.isNullOrBlank() || !extra?.about.isNullOrBlank()
    if(images.isEmpty() && !video && !info)return
    Section("RECURSOS GUARDADOS"){
        LazyRow(horizontalArrangement=Arrangement.spacedBy(10.dp)){
            items(images,key={it.first}){(label,uri)->
                Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                    AsyncImage(uri,label,Modifier.height(86.dp).width(if(label=="Fondo")134.dp else 85.dp)
                        .clip(RoundedCornerShape(10.dp)).background(Ink),contentScale=ContentScale.Fit)
                    Text(label,color=Ice,fontSize=12.sp)
                }
            }
        }
        if(info)Text("Información guardada",color=Muted,fontSize=13.sp)
        if(video)Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Icon(Ic.Check,null,Modifier.size(18.dp),tint=Cyan)
            Text("Video guardado",color=Ice,fontSize=13.sp)
            TextButton(onClick={model.setVideo(game.id,null)}){Text("Quitar video")}
        }
    }
}

private class Found(val kind: ArtKind) {
    val items = mutableStateListOf<Candidate>()
    var loading by mutableStateOf(false)
}

private enum class PreviewState { Loading, Ready, Failed }

@Composable
private fun ArtThumbnail(candidate:Candidate,portrait:Boolean,selected:Boolean,applying:Boolean,
    canApply:Boolean,onApply:()->Unit){
    var attempt by remember(candidate.url){mutableIntStateOf(0)}
    var state by remember(candidate.url,attempt){mutableStateOf(PreviewState.Loading)}
    val shape=RoundedCornerShape(12.dp)
    val imageLabel=if(portrait) "Portada de ${candidate.source.label}" else "Fondo de ${candidate.source.label}"
    val click=when(state){
        PreviewState.Loading -> Modifier
        PreviewState.Failed -> Modifier.action(shape){attempt++}
        PreviewState.Ready -> if(canApply)Modifier.action(shape,onApply) else Modifier
    }
    Box(Modifier.height(if(portrait) 170.dp else 110.dp)
        .aspectRatio(if(portrait) 5f/7 else 16f/9).clip(shape).background(Glass)
        .border(if(selected) 2.dp else 1.dp,if(selected) Cyan else Stroke,shape).then(click)){
        key(attempt){
            AsyncImage(candidate.url,imageLabel,Modifier.fillMaxSize(),
                onLoading={state=PreviewState.Loading},
                onSuccess={state=PreviewState.Ready},
                onError={state=PreviewState.Failed},
                contentScale=if(portrait) ContentScale.Fit else ContentScale.Crop)
        }
        if(applying || state==PreviewState.Loading){
            CircularProgressIndicator(Modifier.align(Alignment.Center).size(26.dp),strokeWidth=2.dp)
        }else if(state==PreviewState.Failed){
            Column(Modifier.align(Alignment.Center).padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally,
                verticalArrangement=Arrangement.spacedBy(3.dp)){
                Icon(Ic.BrokenImage,null,Modifier.size(22.dp),tint=Muted)
                Text("No disponible",color=Ice,fontSize=11.sp)
                Icon(Ic.Refresh,"Reintentar imagen",Modifier.size(16.dp),tint=Cyan)
            }
        }
        Text(candidate.source.label,Modifier.align(Alignment.BottomStart)
            .background(Ink.copy(.9f),RoundedCornerShape(topEnd=8.dp)).padding(horizontal=7.dp,vertical=2.dp),
            fontSize=10.sp,color=Ice)
        if(selected)Icon(Ic.Check,"Seleccionada",Modifier.align(Alignment.TopEnd).padding(5.dp)
            .background(Cyan,CircleShape).padding(3.dp).size(14.dp),tint=Ink)
    }
}

/**
 * «Arte» de un juego, como en Comp-app: primero qué buscar y de dónde; después las imágenes por categoría, cada una con su fuente.
 * Tocar una miniatura la aplica; «Listo» cierra.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun ArtDialog(g: Game, m: LibraryModel, close: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val ready = ArtSource.entries.filter { connected(ctx, it) && (it!=ArtSource.Nintendo || g.system=="NSW") }
    var cover by remember { mutableStateOf(true) }; var hero by remember { mutableStateOf(true) }
    var source by remember { mutableStateOf<ArtSource?>(null) }
    var searching by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    val covers = remember { Found(ArtKind.Cover) }; val heroes = remember { Found(ArtKind.Background) }
    var failed by remember { mutableStateOf(listOf<String>()) }
    var busyUrl by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var rev by remember { mutableIntStateOf(0) }
    var videoOptions by remember{mutableStateOf<List<GameClip>?>(null)}
    var loadingVideos by remember{mutableStateOf(false)}
    val canFindVideos=m.videoDownloads && GameClips.configured(ctx) && GameClips.supports(g)
    val chosenCover = remember(rev) { m.artUrl(g.id, ArtKind.Cover) }; val chosenHero = remember(rev) { m.artUrl(g.id, ArtKind.Background) }
    val title = m.displayTitle(g)

    fun search() {
        searchJob?.cancel()
        searching = true; failed = emptyList(); note = null
        for (f in listOf(covers, heroes)) { f.items.clear(); f.loading = false }
        val kinds = listOfNotNull(covers.takeIf { cover }, heroes.takeIf { hero })
        val sources = if (source != null) listOf(source!!) else ready
        kinds.forEach { it.loading = true }
        searchJob = scope.launch {
            for (f in kinds) launch {
                val jobs = sources.map { s -> launch {
                    try {
                        val found=withContext(Dispatchers.IO){candidates(ctx,g,title,if(s==ArtSource.Libretro)m.artCatalogName(g) else m.catalogName(g),f.kind,s)}
                        f.items.addAll(found)
                    }catch(e:CancellationException){throw e}
                    catch(_:Exception){if(s.label !in failed)failed=failed+s.label}
                } }
                jobs.forEach { it.join() }
                f.loading = false
            }
        }
    }
    Dialog(onDismissRequest = { if (busyUrl == null) { if(searching){searchJob?.cancel();searching=false} else close() } }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(24.dp)
        Column(Modifier.fillMaxWidth(.9f).widthIn(max = 880.dp).heightIn(max = 660.dp).clip(shape).background(Panel, shape)
            .border(1.dp, Stroke, shape).padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(if (searching) "Elige la imagen" else "Arte del juego", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Ice)
                    Text(title, color = Muted, fontSize = 13.sp, maxLines = 1)
                }
                if (searching) {
                    if (covers.loading || heroes.loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    if(busyUrl==null)Tool(Ic.Refresh,"Reintentar búsqueda",onClick=::search)
                }
                Button(enabled=busyUrl==null,onClick = close) { Text("Listo") }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SavedGameArt(m,g)
                if (!searching) {
                    if (ready.isEmpty()) Text("Activa Libretro o conecta un servicio en Ajustes → Portadas y medios.", color = Gold)
                    Section("QUÉ BUSCAR") { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pick("Portada", cover) { cover = !cover }; Pick("Fondo", hero) { hero = !hero } } }
                    Section("DE DÓNDE") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pick("Todas", source == null) { source = null }
                            for (s in ready) Pick(s.label, source == s) { source = s }
                        }
                        Text(sourceNote(source), color = Muted, fontSize = 12.5.sp)
                    }
                    if(m.videoDownloads && m.videos[g.id]==null)Section("VIDEO"){
                        if(canFindVideos){
                            TextButton(enabled=!loadingVideos && busyUrl==null,onClick={
                                loadingVideos=true
                                note=null
                                videoOptions=null
                                scope.launch{
                                    try{videoOptions=withContext(Dispatchers.IO){GameClips.find(ctx,g,title)}}
                                    catch(e:CancellationException){throw e}
                                    catch(_:Exception){note="No se pudo consultar ScreenScraper."}
                                    finally{loadingVideos=false}
                                }
                            }){Text(if(loadingVideos) "Buscando…" else "Buscar videos")}
                            if(videoOptions?.isEmpty()==true)Text("No hay videos para este juego.",color=Muted)
                            for(clip in videoOptions.orEmpty()){
                                Option(Ic.VideoLibrary,"Video de ScreenScraper",
                                    if(clip.kind=="video-normalized") "Versión normalizada" else "Versión original"){
                                    if(busyUrl==null){
                                        busyUrl="video"
                                        note="Descargando video…"
                                        scope.launch{
                                            try{m.downloadClip(g,clip);note="Video guardado."}
                                            catch(e:CancellationException){throw e}
                                            catch(_:Exception){note="No se pudo descargar el video."}
                                            finally{busyUrl=null}
                                        }
                                    }
                                }
                            }
                        }else Text(if(!GameClips.supports(g)) "No hay búsqueda de videos para este sistema."
                            else "Configura ScreenScraper en Ajustes → Portadas y medios.",color=Muted,fontSize=13.sp)
                    }
                    if (m.backgrounds[g.id] != null || connected(ctx, ArtSource.IGDB) || Hasheous.enabled(ctx) || g.system=="NSW") Section("OTROS") { FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (m.backgrounds[g.id] != null) AssistChip({ m.setBackground(g.id, null); m.setArtUrl(g.id, ArtKind.Background, null); rev++; note = "Fondo quitado." }, { Text("Quitar fondo") })
                        if ((connected(ctx, ArtSource.IGDB) || Hasheous.enabled(ctx) || g.system=="NSW") && m.extras[g.id]?.about==null) AssistChip({ scope.launch {
                            note = if (runCatching { m.refreshGameDescription(g) }.getOrDefault(false)) "Descripción guardada." else "No se encontró información." } },
                            { Text("Descargar descripción") }, leadingIcon = { Icon(Ic.Info, null, Modifier.size(18.dp)) })
                    } }
                    note?.let { Text(it, color = Cyan, fontSize = 13.sp) }
                } else {
                    if (m.hasCover(g) && g.cover != null) Text("Este juego tiene una portada junto a la ROM; la elegida aquí tiene prioridad.", color = Muted, fontSize = 12.sp)
                    for ((f, current) in listOf(covers to chosenCover, heroes to chosenHero)) {
                        if (!((f === covers && cover) || (f === heroes && hero))) continue
                        val portrait = f.kind == ArtKind.Cover
                        Section(f.kind.label.uppercase()) {
                            if (f.items.isEmpty()) Text(if (f.loading) "Buscando…" else "Ningún servicio tiene una imagen de este juego.", color = Muted, fontSize = 13.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(2.dp)) {
                                items(f.items.distinctBy { it.url },key={it.url}){ c->
                                    val selected=c.url==current
                                    val saved=if(portrait)m.changes[g.id]?.image else m.backgrounds[g.id]
                                    val thumbnail=if(selected && saved!=null) Candidate(saved,c.source) else c
                                    ArtThumbnail(thumbnail,portrait,selected,busyUrl==c.url,busyUrl==null && !selected){
                                        busyUrl=c.url
                                        note=null
                                        scope.launch{
                                            try {m.applyArt(g,f.kind,c.url);rev++}
                                            catch(e:CancellationException){throw e}
                                            catch(_:Exception){note="No se pudo descargar esa imagen."}
                                            finally {busyUrl=null}
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (failed.isNotEmpty()) Text("No se pudo consultar: ${failed.joinToString(", ")}.", color = Gold, fontSize = 12.sp)
                    note?.let { Text(it, color = Cyan, fontSize = 13.sp) }
                }
            }
            if (!searching) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(enabled = busyUrl==null && (cover || hero) && ready.isNotEmpty(), onClick = { search() }) { Icon(Ic.Search, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Buscar") }
            }
        }
    }
}

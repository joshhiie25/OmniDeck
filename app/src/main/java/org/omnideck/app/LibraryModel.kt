package org.omnideck.app

import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.core.content.edit
import android.provider.DocumentsContract as Docs
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

internal data class MediaTransfer(val gameId:String?,val title:String?,val item:String,val source:String)

private data class Entry(val uri: Uri, val name: String, val size: Long)
private data class Scan(val games: List<Game>, val skipped: Int)

private suspend fun scanFolder(resolver: ContentResolver, root: Uri, progress: (Int)->Unit): Scan {
    val queue = ArrayDeque<String>()
    val hints = hashMapOf<String,String?>()
    queue.add(Docs.getTreeDocumentId(root))
    val seen = hashSetOf<String>()
    val result = linkedMapOf<String,Game>()
    val fields = arrayOf(Docs.Document.COLUMN_DOCUMENT_ID,Docs.Document.COLUMN_DISPLAY_NAME,
        Docs.Document.COLUMN_MIME_TYPE, Docs.Document.COLUMN_SIZE)
    var skipped = 0
    while(queue.isNotEmpty()) {
        currentCoroutineContext().ensureActive()
        val dir=queue.removeFirst()
        if (!seen.add(dir)) continue
        val hint=hints[dir]
        val rows=mutableListOf<Entry>()
        val images=mutableMapOf<String,String>()
        val sizes=mutableMapOf<String,Long>()
        val children = Docs.buildChildDocumentsUriUsingTree(root,dir)
        val cursor=resolver.query(children,fields,null,null,null) ?: error("Carpeta no disponible")
        cursor.use {
            while (it.moveToNext()) {
                val id = it.getString(0) ?: continue
                val name = it.getString(1) ?: continue
                val uri=Docs.buildDocumentUriUsingTree(root,id)
                sizes[name.lowercase()]=it.getLong(3)
                when {
                    it.getString(2)==Docs.Document.MIME_TYPE_DIR -> { queue.add(id); hints[id]=systemForFolder(name) ?: hint }
                    name.substringAfterLast('.').lowercase() in listOf("png","jpg","jpeg","webp") ->
                        images[name.substringBeforeLast('.').lowercase()]=uri.toString()
                    systemFor(name,hint)!=null -> rows.add(Entry(uri,name,it.getLong(3)))
                }
            }
        }
        for (file in rows) {
            currentCoroutineContext().ensureActive()
            val system=systemFor(file.name,hint) ?: continue
            val stem=file.name.substringBeforeLast('.')
            val title=if(system=="RPG" && file.name.equals("RPG_RT.ldb",true))
                dir.substringAfterLast('/').substringAfterLast(':').ifBlank{stem}
            else stem.replace('_',' ').trim().ifEmpty { file.name }
            val cover=images[stem.lowercase()]
            val path=file.uri.toString()
            val game=try {
                if(system=="GB" || system=="GBC") {
                    val data=resolver.openInputStream(file.uri)?.use { it.readCart() } ?: error("No accesible")
                    Game(sha(data),title,inspect(data),path,cover=cover,size=data.size.toLong())
                } else {
                    // El .cue pesa unos bytes: el tamaño del disco es el de los archivos que comparten su nombre.
                    val size=if(system=="PS1" && stem.isNotEmpty()) sizes.filter{(n,_)->n.startsWith(stem.lowercase()) && !n.endsWith(".cue")}.values.sum().takeIf{it>0} ?: file.size else file.size
                    Game(sha(path.toByteArray()),title,system,path,cover=cover,size=size)
                }
            } catch(e: Exception) { skipped++; continue }
            if(result.putIfAbsent(game.id,game)!=null) skipped++
            if (result.size%10==0) progress(result.size)
        }
    }
    return Scan(result.values.toList(),skipped)
}

internal fun firstOpening(seen:Boolean,priorCatalog:Boolean,priorSettings:Boolean)=
    !seen && !priorCatalog && !priorSettings

class LibraryModel(app: Application) : AndroidViewModel(app) {
    // Check before Room creates a new catalog. Older builds had no welcome flag.
    private val priorCatalog=app.getDatabasePath(Catalog.FILE_NAME).exists()
    private val dao=Catalog.dao(app)
    val games=dao.all().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val prefs=app.getSharedPreferences("deck", Context.MODE_PRIVATE)
    var accent by mutableIntStateOf(prefs.getInt("accent",0))
        private set
    var wall by mutableIntStateOf(prefs.getInt("wall",0))
        private set
    init { applyTheme(accent,wall) }
    fun pickAccent(i:Int){accent=i;applyTheme(accent,wall);prefs.edit{putInt("accent",i)}}
    fun pickWall(i:Int){wall=i;applyTheme(accent,wall);prefs.edit{putInt("wall",i)}}
    private val cards=app.getSharedPreferences("cards",Context.MODE_PRIVATE)
    var changes by mutableStateOf(cards.all.mapNotNull { (id,value)->
        runCatching{
            val row=org.json.JSONObject(value as String)
            id to Info(row.getString("title"),row.optString("details"),row.optString("image").ifBlank{null})
        }.getOrNull()
    }.toMap())
        private set
    fun updateCard(id:String,info:Info?){
        val old=changes[id]?.image
        if(info==null){
            changes=changes-id
            cards.edit{remove(id)}
        }else{
            changes=changes+(id to info)
            val row=org.json.JSONObject().put("title",info.title).put("details",info.details).put("image",info.image)
            cards.edit{putString(id,row.toString())}
        }
        if(old!=null && changes.values.none{it.image==old})runCatching{
            getApplication<Application>().contentResolver.releasePersistableUriPermission(old.toUri(),Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    fun details(id:String)=changes[id]?.details?.takeIf{it.isNotBlank()} ?: extras[id]?.details
    fun hasPriorSettings()=prefs.all.keys.any{it!="setupPending"} || changes.isNotEmpty()
    fun showWelcome():Boolean {
        if(prefs.getBoolean("setupPending",false))return true
        val first=firstOpening(prefs.getBoolean("welcome1",false),priorCatalog,hasPriorSettings())
        if(first)prefs.edit(commit=true){putBoolean("setupPending",true)}
        return first
    }
    fun markWelcomeSeen(){prefs.edit{putBoolean("welcome1",true);remove("setupPending")}}
    fun currentProfile()=prefs.getInt("hardwareProfile",-1)
    fun applyProfile(level:Int,dual:Boolean){
        require(level in 0..2)
        listMode=level==0
        carousel=level==2
        panel=dual
        coverLevel=level
        prefs.edit{
            putInt("hardwareProfile",level);putBoolean("list",listMode)
            putBoolean("carousel2",carousel);putBoolean("panel",panel)
        }
    }
    init {coverLevel=currentProfile().takeIf{it in 0..2} ?: 1}
    private val media=Media(app)
    /** Libretro es la fuente base y siempre está activa. */
    val online=true
    var panel by mutableStateOf(prefs.getBoolean("panel",false))
        private set
    var extras by mutableStateOf<Map<String,Info>>(emptyMap())
        private set
    var downloading by mutableStateOf<Int?>(null)
        private set
    private var job:Job?=null
    /** Imagen del perfil: «p:N» = una de las del sistema, «f:ruta» = una del dispositivo. */
    var avatar by mutableStateOf(prefs.getString("avatar","p:0") ?: "p:0")
        private set
    fun pickAvatar(value:String){
        avatar.takeIf{it.startsWith("f:") && it!=value}?.let{runCatching{java.io.File(it.removePrefix("f:")).delete()}}
        avatar=value;prefs.edit{putString("avatar",value)}
    }
    fun setAvatarFile(uri:Uri){
        viewModelScope.launch {
            try {
                saveAvatar{getApplication<Application>().contentResolver.openInputStream(uri)!!.use(it)}
            }catch(e:CancellationException){throw e}
            catch(_:Exception){messages.emit("No se pudo usar esa imagen.")}
        }
    }

    internal suspend fun setOnlineAvatar(url:String)=saveAvatar{useAvatarUrl(url,it)}

    private suspend fun saveAvatar(read:(block:(java.io.InputStream)->Unit)->Unit){
        val file=withContext(Dispatchers.IO){
            val avatar=java.io.File.createTempFile("avatar-", ".image",getApplication<Application>().filesDir)
            try {
                read{input->
                    avatar.outputStream().use{output->
                        val buffer=ByteArray(32768)
                        var size=0
                        while(true){
                            val count=input.read(buffer)
                            if(count<0)break
                            size+=count
                            require(size<=8_388_608)
                            output.write(buffer,0,count)
                        }
                    }
                }
                val bounds=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true}
                android.graphics.BitmapFactory.decodeFile(avatar.path,bounds)
                require(bounds.outWidth in 1..4096 && bounds.outHeight in 1..4096)
                avatar
            }catch(e:Exception){avatar.delete();throw e}
        }
        pickAvatar("f:"+file.path)
    }
    var players by mutableIntStateOf(prefs.getInt("players",1).coerceIn(1,4))
        private set
    fun savePlayers(n:Int){players=n.coerceIn(1,4);prefs.edit{putInt("players",players)}}
    /** Controles táctiles en pantalla: 0 automático (se ocultan si hay mando), 1 siempre, 2 nunca. */
    var overlay by mutableIntStateOf(prefs.getInt("overlay",0))
        private set
    fun saveOverlay(n:Int){overlay=n;prefs.edit{putInt("overlay",n)}}
    internal var importedMusic by mutableStateOf(readMusicTracks(prefs.getString("importedMusic",null)))
        private set
    internal var customMusic by mutableStateOf(prefs.getString("customMusic",null))
        private set
    internal var musicPlaying by mutableStateOf(false)
    private val includedMusic by lazy{bundledMusic(getApplication<Application>())}
    internal val menuPlaylist get()=includedMusic.map{(number,id)->
        MenuSong(id,"Pista $number","OmniDeck",number)
    }+importedMusic.map{MenuSong(it.uri,it.title,it.artist)}
    internal val currentSong get()=menuPlaylist.firstOrNull{song->
        if(customMusic!=null)song.source==customMusic else song.number==musicTrack
    }
    internal var musicShuffle by mutableStateOf(prefs.getBoolean("musicShuffle",false))
        private set
    private var shuffledSongs=emptyList<Any>()
    internal fun updateMusicOrder(shuffle:Boolean){
        if(shuffle!=musicShuffle)shuffledSongs=emptyList()
        musicShuffle=shuffle
        prefs.edit{putBoolean("musicShuffle",shuffle)}
    }
    internal fun stepMusic(direction:Int){
        val playlist=menuPlaylist
        val sources=playlist.map{it.source}
        val current=currentSong?.source
        val order=if(musicShuffle){
            if(shuffledSongs.toSet()!=sources.toSet()){
                shuffledSongs=shuffledMenuOrder(sources,current)
            }
            shuffledSongs
        }else sources
        val currentIndex=order.indexOf(current)
        val next=nextMenuSong(order.size,currentIndex,direction) ?: return
        val source=order[next]
        val song=playlist.first{it.source==source}
        if(song.number!=null)selectMusic(song.number)
        else importedMusic.firstOrNull{it.uri==song.source}?.let(::chooseMusic)
    }
    internal fun addMusic(uris:List<Uri>){
        val resolver=getApplication<Application>().contentResolver
        viewModelScope.launch{
            val tracks=withContext(Dispatchers.IO){
                uris.distinct().mapNotNull{uri->
                    runCatching{
                        val name=resolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)
                            ?.use{if(it.moveToFirst())it.getString(0) else null} ?: "Pista importada"
                        val metadata=android.media.MediaMetadataRetriever()
                        val track=try{
                            metadata.setDataSource(getApplication<Application>(),uri)
                            check(metadata.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)=="yes")
                            val title=metadata.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE)
                            val artist=metadata.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST)
                            MenuTrack(uri.toString(),title?.takeIf{it.isNotBlank()} ?: name,artist.orEmpty())
                        }finally{metadata.release()}
                        resolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        track
                    }.getOrNull()
                }
            }
            importedMusic=(importedMusic+tracks).distinctBy{it.uri}
            saveImportedMusic()
            if(tracks.size!=uris.size)messages.emit("Algunas pistas no se pudieron abrir.")
        }
    }
    internal fun chooseMusic(track:MenuTrack){
        customMusic=track.uri
        prefs.edit{putString("customMusic",track.uri)}
    }
    internal fun removeMusic(track:MenuTrack){
        val wasPlaying=customMusic==track.uri
        importedMusic=importedMusic.filterNot{it.uri==track.uri}
        if(wasPlaying){
            selectMusic(0)
            stepMusic(1)
        }
        saveImportedMusic()
        runCatching{getApplication<Application>().contentResolver
            .releasePersistableUriPermission(track.uri.toUri(),Intent.FLAG_GRANT_READ_URI_PERMISSION)}
    }
    private fun saveImportedMusic(){
        val list=org.json.JSONArray()
        importedMusic.forEach{list.put(org.json.JSONObject().put("uri",it.uri).put("title",it.title).put("artist",it.artist))}
        prefs.edit{putString("importedMusic",list.toString())}
    }
    var musicTrack by mutableIntStateOf(prefs.getInt("musicTrack",1).coerceIn(0,4))
        private set
    var musicVolume by mutableFloatStateOf(prefs.getFloat("musicVolume",.35f).coerceIn(0f,1f))
        private set
    fun selectMusic(track:Int){
        musicTrack=track.coerceIn(0,4)
        customMusic=null
        prefs.edit{putInt("musicTrack",musicTrack);remove("customMusic")}
    }
    fun updateMusicVolume(volume:Float){
        musicVolume=volume.coerceIn(0f,1f)
        prefs.edit{putFloat("musicVolume",musicVolume)}
    }
    fun saveSecondScreen(enabled:Boolean){panel=enabled;prefs.edit{putBoolean("panel",enabled)}}
    fun togglePanel()=saveSecondScreen(!panel)
    internal var fetchItem by mutableStateOf<MediaTransfer?>(null)
        private set
    internal var artItem by mutableStateOf<MediaTransfer?>(null)
        private set
    private val skippedFetch=mutableSetOf<String>()
    private val skippedArt=mutableSetOf<String>()
    internal var cancellingFetch by mutableStateOf(false)
        private set
    internal var cancellingArt by mutableStateOf(false)
        private set
    internal fun skipMedia(item:MediaTransfer,art:Boolean){
        val current=if(art)artItem else fetchItem
        if(current?.gameId!=item.gameId)return
        val id=item.gameId ?: return
        (if(art)skippedArt else skippedFetch).add(id)
        if(art)artItem=item.copy(item="Omitiendo este juego…") else fetchItem=item.copy(item="Omitiendo este juego…")
    }
    fun cancelFetch(){
        if(job?.isActive==true){cancellingFetch=true;job?.cancel()}
    }
    fun fetch(entries:List<Game> = games.value){
        val previous=job
        previous?.cancel()
        job=viewModelScope.launch {
            previous?.join()
            val selected=entries.filter{it.demo<0}
            skippedFetch.clear()
            cancellingFetch=false
            downloading=0
            fetchTotal=selected.size
            val buffer=java.util.concurrent.ConcurrentHashMap<String,Info>()
            var last=0L
            fun flush(){
                if(buffer.isEmpty())return
                val copy=HashMap(buffer)
                buffer.clear()
                extras=extras+copy
            }
            try {
                val matches=withContext(Dispatchers.IO){
                    media.retrieve(selected,{n->withContext(Dispatchers.Main){
                        downloading=n
                        val now=android.os.SystemClock.elapsedRealtime()
                        if(now-last>700){last=now;flush()}
                    }},{game,item,source->withContext(Dispatchers.Main){
                        if(game!=null && game.id in skippedFetch)false
                        else {
                            fetchItem=MediaTransfer(game?.id,game?.let(::displayTitle),item,source)
                            true
                        }
                    }},{game,uri->withContext(Dispatchers.Main){
                        if(uri!=null && backgrounds[game.id]==null)setBackground(game.id,uri)
                        backgrounds[game.id]!=null
                    }},{id,info->buffer[id]=info})
                }
                flush()
                extras=extras+matches
                messages.emit("Juegos identificados · ${matches.size} de ${selected.size}")
            }catch(e:CancellationException){
                flush()
                if(cancellingFetch)messages.tryEmit("Descarga de medios cancelada")
                throw e
            }catch(_:Exception){
                messages.emit("No se pudo completar la descarga. Revisa tu conexión.")
            }finally{
                downloading=null
                fetchItem=null
                cancellingFetch=false
                skippedFetch.clear()
            }
        }
    }
    val messages=MutableSharedFlow<String>(extraBufferCapacity=4)

    // ---- portadas, fondos y videos elegidos por el usuario ----
    private val art=app.getSharedPreferences("art",Context.MODE_PRIVATE)
    private fun artMap(prefix:String)=art.all.filterKeys{it.startsWith(prefix)}.mapNotNull{(k,v)->(v as? String)?.let{k.removePrefix(prefix) to it}}.toMap()
    var backgrounds by mutableStateOf(artMap("bg:"))
        private set
    var videos by mutableStateOf(artMap("video:"))
        private set
    var artStatus by mutableStateOf<String?>(null)
        private set
    /** Juegos totales de la pasada de datos (para la barra de progreso global). */
    var fetchTotal by mutableIntStateOf(0)
        private set
    var artDone by mutableIntStateOf(0)
        private set
    var artTotal by mutableIntStateOf(0)
        private set
    private var artJob:Job?=null
    fun cancelArt(){
        if(artJob?.isActive==true){cancellingArt=true;artJob?.cancel()}
    }
    fun setBackground(id:String,uri:String?){
        backgrounds.get(id)?.let{old->if(old.startsWith("file:"))runCatching{java.io.File(old.toUri().path!!).delete()}}
        backgrounds=if(uri==null)backgrounds-id else backgrounds+(id to uri)
        art.edit{if(uri==null)remove("bg:$id") else putString("bg:$id",uri)}
    }
    var videoDownloads by mutableStateOf(prefs.getBoolean("videoDownloads",false))
        private set
    fun toggleVideoDownloads(){
        videoDownloads=!videoDownloads
        prefs.edit{putBoolean("videoDownloads",videoDownloads)}
    }
    internal var videoTransfer by mutableStateOf<Pair<String,Int?>?>(null)
        private set
    internal suspend fun downloadClip(game:Game,clip:GameClip){
        check(videoDownloads && videoTransfer==null)
        val directory=java.io.File(getApplication<Application>().filesDir,"videos").apply{mkdirs()}
        val file=java.io.File.createTempFile("clip-", ".mp4",directory)
        try{
            val title=displayTitle(game)
            videoTransfer=title to null
            val downloadContext=currentCoroutineContext()
            withContext(Dispatchers.IO){
                GameClips.download(getApplication<Application>(),clip,file){percent->
                    downloadContext.ensureActive()
                    if(videoTransfer?.second!=percent)videoTransfer=title to percent
                }
            }
            setVideo(game.id,file.toUri().toString())
        }catch(e:Exception){file.delete();throw e}
        finally{videoTransfer=null}
    }
    fun setVideo(id:String,uri:String?){
        val previous=videos[id]
        videos=if(uri==null)videos-id else videos+(id to uri)
        art.edit{if(uri==null)remove("video:$id") else putString("video:$id",uri)}
        if(previous!=null && previous!=uri && previous !in videos.values){
            val old=previous.toUri()
            if(old.scheme=="file")old.path?.let{path->
                val file=java.io.File(path)
                if(file.parentFile==java.io.File(getApplication<Application>().filesDir,"videos"))file.delete()
            }
            if(old.scheme=="content")runCatching{
                getApplication<Application>().contentResolver.releasePersistableUriPermission(old,Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }
    fun artUrl(id:String,kind:ArtKind):String?=art.getString("url:${kind.name}:$id",null)
    fun setArtUrl(id:String,kind:ArtKind,url:String?)=art.edit{if(url==null)remove("url:${kind.name}:$id") else putString("url:${kind.name}:$id",url)}
    fun displayTitle(g:Game)=changes[g.id]?.title ?: extras[g.id]?.title ?: g.title
    fun hasCover(g:Game)=g.cover!=null || changes[g.id]?.image!=null || extras[g.id]?.image!=null
    fun catalogName(g:Game)=media.catalogName(g)
    internal fun originalTitle(g:Game)=games.value.firstOrNull{it.id==g.id}?.title ?: g.title
    internal fun artCatalogName(g:Game)=media.findCatalogName(g,originalTitle(g))
    internal suspend fun refreshGameDescription(g:Game):Boolean{
        val info=withContext(Dispatchers.IO){media.findDescription(g,displayTitle(g))}
        if(info!=null)extras=extras+(g.id to info)
        return info?.about!=null
    }
    private val dirArt get()=java.io.File(getApplication<Application>().filesDir,"art")

    /** Candidatos de todos los servicios conectados (o solo de [only]) para el juego; los que fallan se omiten y se cuentan. */
    suspend fun artOptions(g:Game,kind:ArtKind,only:ArtSource?):Pair<List<Candidate>,Int> = withContext(Dispatchers.IO){
        val ctx=getApplication<Application>()
        var failed=0
        val list=(if(only!=null) listOf(only) else ArtSource.entries).filter{connected(ctx,it)}.flatMap{s->
            runCatching{candidates(ctx,g,displayTitle(g),if(s==ArtSource.Libretro)artCatalogName(g) else catalogName(g),kind,s)}.getOrElse{failed++;emptyList()}
        }
        list to failed
    }
    /** Descarga la imagen elegida y la aplica al juego. */
    suspend fun applyArt(g:Game,kind:ArtKind,url:String){
        withContext(Dispatchers.IO){
            val file=java.io.File(dirArt,g.id+(if(kind==ArtKind.Cover)"-cover-" else "-bg-")+System.currentTimeMillis())
            downloadImage(url,file)
            withContext(Dispatchers.Main){
                setArtUrl(g.id,kind,url)
                if(kind==ArtKind.Cover){
                    val old=changes[g.id]
                    val previous=old?.image
                    updateCard(g.id,Info(old?.title ?: displayTitle(g),old?.details ?: extras[g.id]?.details.orEmpty(),file.toUri().toString()))
                    if(previous!=null && previous.startsWith("file:"))runCatching{java.io.File(previous.toUri().path!!).delete()}
                } else setBackground(g.id,file.toUri().toString())
            }
        }
    }
    suspend fun applyFacts(g:Game):Boolean=withContext(Dispatchers.IO){
        val f=igdbFacts(getApplication(),g,displayTitle(g)) ?: return@withContext false
        val text=listOfNotNull(f.line.ifBlank{null},f.summary).joinToString("\n\n").take(600)
        if(text.isBlank())return@withContext false
        withContext(Dispatchers.Main){
            val old=changes[g.id]
            updateCard(g.id,Info(old?.title ?: displayTitle(g),text,old?.image))
        }
        true
    }

    class ArtBatch(val covers:Boolean,val backgrounds:Boolean,val info:Boolean,val source:ArtSource?,val onlyMissing:Boolean,val systems:Set<String>)
    fun runArtBatch(b:ArtBatch){
        if(artJob?.isCompleted==false)return
        artJob=viewModelScope.launch {
            val list=games.value.filter{it.demo<0 && it.system in b.systems}
            var done=0;var got=0;var failed=0
            artTotal=list.size
            skippedArt.clear()
            cancellingArt=false
            try{
                games@ for(g in list){
                    ensureActive()
                    artStatus="Descargando ${++done} de ${list.size}";artDone=done
                    val kinds=listOfNotNull(ArtKind.Cover.takeIf{b.covers && (!b.onlyMissing || !hasCover(g))},
                        ArtKind.Background.takeIf{b.backgrounds && (!b.onlyMissing || backgrounds[g.id]==null)})
                    for(k in kinds){
                        if(g.id in skippedArt)continue@games
                        artItem=MediaTransfer(g.id,displayTitle(g),"Buscando ${k.label.lowercase()}",b.source?.label ?: "Fuentes conectadas")
                        val (options,bad)=artOptions(g,k,b.source)
                        ensureActive()
                        failed+=bad
                        if(options.isEmpty())continue
                        var saved=false
                        for(candidate in options.take(3)){
                            if(g.id in skippedArt)continue@games
                            artItem=MediaTransfer(g.id,displayTitle(g),k.label,candidate.source.label)
                            saved=runCatching{applyArt(g,k,candidate.url)}.isSuccess
                            ensureActive()
                            if(saved)break
                        }
                        if(saved)got++ else failed++
                    }
                    if(g.id in skippedArt)continue@games
                    if(b.info && (!b.onlyMissing || changes[g.id]?.details.isNullOrBlank())){
                        artItem=MediaTransfer(g.id,displayTitle(g),"Información","IGDB")
                        if(runCatching{applyFacts(g)}.getOrDefault(false))got++
                        ensureActive()
                    }
                    artItem=null
                    kotlinx.coroutines.delay(350)
                }
                messages.emit("Listo · $got elementos descargados" + if(failed>0)"   Sin resultado o con error · $failed" else "")
            }catch(e:CancellationException){messages.tryEmit("Descarga cancelada · $got elementos descargados");throw e}
            finally{artStatus=null;artItem=null;cancellingArt=false;skippedArt.clear()}
        }
    }
    var root by mutableStateOf(prefs.getString("folder",null))
        private set
    var scanning by mutableStateOf<Int?>(null)
        private set
    var carousel by mutableStateOf(prefs.getBoolean("carousel2",false))
        private set
    var listMode by mutableStateOf(prefs.getBoolean("list",false))
        private set
    var sound by mutableStateOf(prefs.getBoolean("sound",true))
        private set
    var palette by mutableIntStateOf(prefs.getInt("palette",0))
        private set
    var ready by mutableStateOf(false)
        private set
    init {
        viewModelScope.launch {
            val local=dao.all().first().filter{it.demo<0}
            extras=withContext(Dispatchers.IO){local.mapNotNull{g->media.cached(g)?.let{g.id to it}}.toMap()}
            ready=true
        }
    }
    fun toggleView() { val old=carousel
        carousel=!listMode && !old
        listMode=old
        prefs.edit { putBoolean("list",listMode);putBoolean("carousel2",carousel) } }
    fun toggleSound() { sound=!sound; prefs.edit { putBoolean("sound",sound) } }
    fun cycle() { palette=(palette+1)%3; prefs.edit { putInt("palette",palette) } }
    fun star(g: Game) { viewModelScope.launch { dao.star(g.id) } }
    fun launched(g: Game) { viewModelScope.launch { dao.played(g.id,System.currentTimeMillis()) } }

    private val resolver get() = getApplication<Application>().contentResolver
    private fun release(path: String?) {
        if (path!=null) runCatching {
            resolver.releasePersistableUriPermission(path.toUri(),Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    fun forget() {
        if (scanning!=null) return
        viewModelScope.launch {
            scanning=0
            job?.cancel();downloading=null
            dao.deactivate()
            release(root)
            root=null
            prefs.edit { remove("folder") }
            scanning=null
        }
    }
    fun scan(uri: Uri, prepareEmulators:Boolean=true) {
        if (scanning!=null) return
        scanning=0
        viewModelScope.launch {
            try {
                resolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
                val result=withContext(Dispatchers.IO) {
                    scanFolder(resolver,uri) { count -> viewModelScope.launch { if(scanning!=null) scanning=count } }
                }
                if(result.games.isEmpty()) {
                    if(root!=uri.toString()) release(uri.toString())
                    messages.emit("Sin juegos compatibles. Revisa la carpeta o las cabeceras de las ROM.")
                } else {
                    dao.refresh(result.games,false)
                    if(online) fetch(result.games)
                    val previous=root
                    root=uri.toString()
                    prefs.edit { putString("folder",root) }
                    if (previous!=root) release(previous)
                      if(prepareEmulators){
                          val app=getApplication<Application>()
                          val plan=emulatorPlan(result.games.map{it.system}.toSet(),app::choice,app::detect,
                              android.os.Build.SUPPORTED_ABIS.toList(),android.os.Build.VERSION.SDK_INT,app.hasEmulatorDisplay())
                          for((system,emulator) in plan)startEmulatorDownload(app,system,emulator.id,automatic=true)
                      }
                    messages.emit("Juegos en la carpeta · ${result.games.size}" +
                        if(result.skipped>0) "   Omitidos o duplicados · ${result.skipped}" else "")
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (root!=uri.toString()) release(uri.toString())
                messages.emit("No se pudo leer la carpeta. Vuelve a seleccionarla.")
            } finally { scanning=null }
        }
    }
}





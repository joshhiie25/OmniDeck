package org.omnideck.app

import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import android.content.*
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.material.icons.rounded.*
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.*
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import javax.net.ssl.HttpsURLConnection

private const val limit=256L*1024*1024
internal fun transfer(input:InputStream,out:OutputStream,max:Long=limit,progress:(Long)->Unit={}):String{
    val sha=MessageDigest.getInstance("SHA-256")
    val buf=ByteArray(65536)
    var count=0L
    while(true){
        val n=input.read(buf)
        if(n<0)break
        count+=n
        require(count<=max){"Archivo demasiado grande"}
        sha.update(buf,0,n)
        out.write(buf,0,n)
        progress(count)
    }
    require(count>0){"Archivo vacío"}
    return sha.digest().joinToString(""){"%02x".format(it)}
}
internal fun downloadError(e:Exception):String=
    if(e is IOException)"Conexión interrumpida o sin red. Pulsa Descargar para reintentar."
    else "No se pudo verificar la descarga. "+(e.message ?: "").take(85)
internal fun staleDownloadFiles(cache:File):List<File> =
    cache.listFiles{f->f.isFile && (f.name.startsWith("pending") && f.name.endsWith(".part") || f.name.startsWith("verify") && f.name.endsWith(".apk"))}?.toList().orEmpty()
internal fun unpack(input:InputStream,out:OutputStream){
    ZipInputStream(input).use { zip->
        val name=zip.nextEntry?.name.orEmpty()
        require(name.matches(Regex("[A-Za-z0-9._-]+[.]apk"))){"Formato ZIP inesperado"}
        transfer(zip,out)
        require(zip.nextEntry==null){"Se esperaba un único APK"}
    }
}
internal fun <T> fetchHttps(url:String,read:(InputStream)->T):T{
    val conn=URL(url).openConnection() as HttpsURLConnection
    try{
        conn.connectTimeout=12000
        conn.readTimeout=20000
        conn.setRequestProperty("User-Agent","OmniDeck-Android")
        require(conn.responseCode==200){"Servidor HTTP "+conn.responseCode}
        return conn.inputStream.buffered().use(read)
    }finally{ conn.disconnect() }
}
private data class Asset(val url:String,val sha:String,val size:Long,val zip:Boolean)
private val manualSources=mapOf(
    "com.retroarch.aarch64" to "https://www.retroarch.com/?page=platforms",
    "com.retroarch.ra32" to "https://www.retroarch.com/?page=platforms",
    masterGearId to "https://play.google.com/store/apps/details?id=com.fms.mg",
    "org.ppsspp.ppssppgold" to "https://play.google.com/store/apps/details?id=org.ppsspp.ppssppgold",
    "org.ppsspp.ppsspplegacy" to "https://www.ppsspp.org/download/",
    "org.mupen64plusae.v3.fzurita" to "https://play.google.com/store/apps/details?id=org.mupen64plusae.v3.fzurita",
    "org.mupen64plusae.v3.fzurita.pro" to "https://play.google.com/store/apps/details?id=org.mupen64plusae.v3.fzurita.pro",
    "dev.eden.eden_emulator.nightly" to "https://eden-emu.dev/"
)
private val githubSources=mapOf(
    azaharId to "azahar-emu/azahar",
    azaharPlayId to "azahar-emu/azahar",
    flycastId to "flyinghead/flycast",
    vita3kId to "Vita3K/Vita3K-Android",
    "me.magnum.melonds" to "rafaelvcaetano/melonDS-android",
    "me.magnum.melondualds" to "SapphireRhodonite/WatermelonDS",
    "info.cemu.cemu" to "SSimco/Cemu",
    cemuPlusId to "danielcamilo1/cemu-plus",
    "com.seleuco.mame4d2024" to "seleuco/MAME4droid-Current",
    "xyz.aethersx2.android" to "Trixarian/NetherSX2-patch"
)
internal fun emulatorSource(id:String):String = manualSources[id] ?: when(id){
    retroArchId -> "https://www.retroarch.com/?page=platforms"
    easyRpgId -> "https://easyrpg.org/player/downloads/"
    dolphinId -> "https://dolphin-emu.org/download/"
    duckStationId -> "https://downloads.duckstation.org/android-testing/"
    "org.ppsspp.ppsspp" -> "https://www.ppsspp.org/download/"
    "org.mupen64plusae.v3.alpha" -> "https://f-droid.org/packages/org.mupen64plusae.v3.alpha/"
    "dev.eden.eden_emulator" -> "https://eden-emu.dev/"
    else -> githubSources[id]?.let{"https://github.com/$it/releases"}
        ?: "https://github.com/Rakashazi/emu-ex-plus-alpha/releases/tag/Pre-release"
}
internal fun downloadable(id:String)=id !in manualSources && profiles.values.any{apps->apps.any{it.id==id}}
internal fun compatible(id:String,abis:List<String>,sdk:Int=android.os.Build.VERSION.SDK_INT)=when(id){
    dolphinId,saturnId -> "arm64-v8a" in abis || "x86_64" in abis
    vita3kId -> "arm64-v8a" in abis
    azaharId,azaharPlayId -> sdk>=29 && ("arm64-v8a" in abis || "x86_64" in abis)
    "com.explusalpha.Snes9x" -> "armeabi-v7a" in abis
    "info.cemu.cemu" -> sdk>=30
    cemuPlusId -> sdk>=30 && "arm64-v8a" in abis
    "com.seleuco.mame4d2024" -> sdk>=29 && "arm64-v8a" in abis
    "xyz.aethersx2.android","dev.eden.eden_emulator" -> "arm64-v8a" in abis
    else -> true
}

internal fun emulatorPlan(
    systemsWithGames:Set<String>, choice:(String)->String, installed:(String)->Set<String>,
    abis:List<String>, sdk:Int, dual:Boolean=true
):List<Pair<String,Emulator>> = systemsWithGames.mapNotNull{system->
    val selected=choice(system)
    if(selected=="ask")return@mapNotNull null
    val found=installed(system)
    if(resolveProfile(system,selected,found,dual)!=null)return@mapNotNull null
    profilesFor(system,dual).firstOrNull{
        (selected=="auto" || it.id==selected) && it.id !in found && downloadable(it.id) && compatible(it.id,abis,sdk)
    }?.let{system to it}
}
internal fun releaseFile(id:String)=when(id){
    atari2600Id->"2600Emu.zip"
    "me.magnum.melonds"->"app-gitHub-prod-release.apk"
    "com.explusalpha.Snes9xPlus"->"Snes9xEXPlus.zip"
    "com.explusalpha.Snes9x"->"Snes9xEX.zip"
    "com.PceEmu"->"PceEmu.zip"
    else->id.substringAfterLast('.')+".zip"
}
private fun release(system:String,id:String):Asset{
    require(downloadable(id) && profiles.getValue(system).any{it.id==id})
    if(id==easyRpgId)return Asset("https://easyrpg.org/downloads/player/0.8.1.1/easyrpg-player-0.8.1.1-android.apk",
        "06fae3b0bb39e3efd11c624c16fff343fa192741329444d037a38fbcfa1c2cd6",31760040L,false)
    if(id==retroArchId)return Asset("https://buildbot.libretro.com/stable/1.22.2/android/RetroArch.apk",
        "2eca60b3a540697cd7676edea2fbabdfaf54c3ae958584168231981099d2868a",198332624L,false)
    if(id==dolphinId)return Asset("https://dl.dolphin-emu.org/releases/2609b/dolphin-2609b.apk",
        "9171e6d39a8d691e5a1fe1e518c56f909768fa837ee21437a06241f87f4b5130",21998829L,false)
    if(id==duckStationId)return Asset("https://downloads.duckstation.org/android-testing/downloads/duckstation-12735.apk",
        "ac27af88e376462ccb3eb7ce37a5595bfa21637ad419386412a77a71f2246ea3",114265058L,false)
    if(id==vita3kId)return Asset("https://github.com/Vita3K/Vita3K-Android/releases/download/v12/vita3k-android-release-12.apk",
        "59709b929ba2c3d73fc01920827f3bd901bef8db3b4ab653812260befc8914fe",14823479L,false)
    if(system=="N64")return Asset("https://f-droid.org/repo/org.mupen64plusae.v3.alpha_246.apk",
        "735117dc6590f8f6beb8ba153f194ee49cba3cb935bafbd9c49c661e7d6c14d5",19120004L,false)
    if(id=="org.ppsspp.ppsspp")return Asset("https://www.ppsspp.org/files/2_0_1/ppsspp.apk",
        "0e17e29946032b5efeb4e7984b84380f192a8a549100add2a7daf902065d581b",47276104L,false)
    val repo=githubSources[id]
    val path=repo?.let{"$it/releases/latest"} ?: "Rakashazi/emu-ex-plus-alpha/releases/tags/Pre-release"
    val eden=id=="dev.eden.eden_emulator"
    val match=when(id){
        azaharId -> Regex("azahar-android-vanilla-[0-9.]+[.]apk")
        azaharPlayId -> Regex("azahar-android-googleplay-[0-9.]+[.]apk")
        flycastId -> Regex("flycast-[0-9.]+[.]apk")
        "me.magnum.melondualds"->Regex("WatermelonDS-[0-9.]+[.]apk")
        "info.cemu.cemu"->Regex("Cemu-[0-9.]+[.]apk")
        cemuPlusId->Regex("Cemu-Plus-[0-9.]+[.]apk")
        "com.seleuco.mame4d2024"->Regex("MAME4droid[.][0-9]+-[0-9.]+-release[.]apk")
        "xyz.aethersx2.android"->Regex("NetherSX2-v[0-9.a-z]+-[0-9]+[.]apk")
        "dev.eden.eden_emulator"->Regex("Eden-Android-v[0-9.]+-standard[.]apk")
        else->Regex(Regex.escape(releaseFile(id)))
    }
    val assets=fetchHttps(if(eden)"https://stable.eden-emu.dev/latest/release.json" else "https://api.github.com/repos/"+path){
        val data=ByteArrayOutputStream()
        transfer(it,data,2_000_000)
        JSONObject(data.toString("UTF-8")).getJSONArray("assets")
    }
    val item=(0 until assets.length()).map{assets.getJSONObject(it)}.single { match.matches(it.getString("name")) }
    val url=item.getString("browser_download_url")
    require(url.startsWith(if(eden)"https://stable.eden-emu.dev/" else "https://github.com/"+path.substringBefore("/releases/")+"/releases/download/"))
    return Asset(url,item.getString("digest").removePrefix("sha256:"),item.getLong("size"),item.getString("name").endsWith(".zip"))
}
private suspend fun download(ctx:Context,system:String,id:String,progress:(Int)->Unit):File=withContext(Dispatchers.IO){
    val job=coroutineContext.job
    val asset=release(system,id)
    require(asset.size in 1..limit && asset.sha.matches(Regex("[a-f0-9]{64}")))
    val dir=File(ctx.cacheDir,"packages").apply{mkdirs()}
    val partial=File.createTempFile("pending",".part",ctx.cacheDir)
    val apk=File.createTempFile("verify",".apk",ctx.cacheDir)
    try{
        var previous=-1
        val digest=fetchHttps(asset.url){ input->
            partial.outputStream().use { output->
                transfer(input,output,asset.size){ count->
                    job.ensureActive()
                    val pct=(count*100/asset.size).toInt()
                    if(pct!=previous){progress(pct);previous=pct}
                }
            }
        }
        require(digest==asset.sha && partial.length()==asset.size){"SHA-256 incorrecto"}
        if(asset.zip)partial.inputStream().use{input->apk.outputStream().use{unpack(input,it)}} else partial.copyTo(apk,true)
        val expected=id
        val info=ctx.packageManager.getPackageArchiveInfo(apk.path,0)
        require(info?.packageName==expected){"Paquete no reconocido"}
        require((info?.applicationInfo?.minSdkVersion ?: Int.MAX_VALUE)<=android.os.Build.VERSION.SDK_INT){"Requiere una versión más reciente de Android"}
        job.ensureActive()
        val result=File(dir,id+".apk")
        check(apk.renameTo(result))
        result
    }finally{partial.delete();apk.delete()}
}

private class DownloadState {
    var task by mutableStateOf<Job?>(null)
    var ready by mutableStateOf<File?>(null)
    var message by mutableStateOf("")
    var pct by mutableIntStateOf(0)
    var cancelling by mutableStateOf(false)
    var installing by mutableStateOf(false)
    var installed by mutableStateOf(false)
}
internal fun emulatorDownloadPercentages()=activeDownloads.values.filter{it.task!=null}.map{it.pct}

private val activeDownloads=mutableStateMapOf<String,DownloadState>()
private val downloadScope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)

internal fun startEmulatorDownload(context:Context,system:String,id:String,automatic:Boolean=false){
    val prefs=context.getSharedPreferences("emulator_setup",Context.MODE_PRIVATE)
    val current=prefs.getStringSet(id,emptySet()).orEmpty()
    prefs.edit().putStringSet(id,current+system).commit() // síncrono: la cola debe sobrevivir a un cierre inmediato
    if(automatic)context.records().edit().putBoolean("auto:"+id,true).apply()
    val state=activeDownloads.getOrPut(id){DownloadState()}
    if(state.task!=null || state.ready?.isFile==true)return
    // Restos de descargas cortadas por cierre del proceso; solo se borran si no hay otra en curso.
    if(activeDownloads.values.none{it.task!=null})staleDownloadFiles(context.applicationContext.cacheDir).forEach{it.delete()}
    state.message="";state.pct=0
    scheduleDownloadResume(context.applicationContext)
    // El servicio mantiene vivo el proceso y muestra el avance; si Android lo rechaza, la descarga sigue mientras la app viva.
    runCatching{androidx.core.content.ContextCompat.startForegroundService(context.applicationContext,Intent(context.applicationContext,DownloadService::class.java))}
    state.task=downloadScope.launch(start=CoroutineStart.UNDISPATCHED) {
        try{
            var attempt=1
            while(true){
                try{state.ready=download(context.applicationContext,system,id){state.pct=it};break}
                catch(e:IOException){
                    if(attempt>=maxAttempts)throw e
                    state.message="Conexión interrumpida · reintentando ($attempt/${maxAttempts-1})";state.pct=0
                    delay(2000L*attempt);attempt++
                }
            }
            state.message=""
            state.ready?.let{rememberVerified(context.applicationContext,id,it)}
        }
        catch(e:CancellationException){state.message="Descarga cancelada";throw e}
        catch(e:Exception){state.message=downloadError(e)}
        finally{state.task=null;state.cancelling=false}
        installReady(context.applicationContext)
    }
}

/** Cambia con cada instalación por la conexión, para que las pantallas vuelvan a mirar. */
internal var linkInstalls by mutableIntStateOf(0)
    private set
private val installLock=Mutex()

/** Con la conexión emparejada, instala sin preguntar lo pedido y verificado. Si falla, queda el botón «Instalar». */
internal suspend fun installReady(app:Context):Unit=withContext(Dispatchers.Main){
    if(!AdbAccess.linked(app))return@withContext
    installLock.withLock{
        for(id in app.getSharedPreferences("emulator_setup",Context.MODE_PRIVATE).all.keys.toList()){
            if(!app.records().getBoolean("auto:"+id,false))continue
            if(runCatching{app.packageManager.getPackageInfo(id,0)}.isSuccess)continue
            val file=File(app.cacheDir,"packages/$id.apk")
            if(app.records().getString("ok:"+id,null)!="${file.length()}:${file.lastModified()}")continue
            val state=activeDownloads.getOrPut(id){DownloadState()}
            if(state.task!=null)continue
            if(AdbAccess.connect(app).isFailure)break
            state.installing=true
            try{
                AdbAccess.install(file).fold({
                    state.installed=true;state.message=""
                    app.records().edit().remove("ok:"+id).remove("notified:"+id).remove("auto:"+id).apply()
                    configureInstalled(app,::deckNotice)
                    linkInstalls++
                },{state.message="No se pudo instalar sola. Pulsa Instalar."})
            }finally{state.installing=false}
        }
    }
}

internal fun appVersion(ctx:Context):String=ctx.packageManager.getPackageInfo(ctx.packageName,0).versionName.orEmpty()
private const val maxAttempts=3
private fun Context.records()=getSharedPreferences("download_state",Context.MODE_PRIVATE)
// shortcut: se confía en tamaño y fecha del APK en la caché privada; reverificar el SHA-256 si algún día se comparte esa carpeta.
private fun rememberVerified(ctx:Context,id:String,file:File){
    // Un APK recién verificado merece un aviso nuevo aunque antes se avisara de otro con el mismo id.
    ctx.records().edit().putString("ok:"+id,"${file.length()}:${file.lastModified()}").remove("notified:"+id).apply()
}
internal fun saveSetupResume(ctx:Context,requested:List<String>){
    ctx.records().edit().apply{if(requested.isEmpty())remove("resume") else putString("resume",requested.joinToString(","))}.apply()
}
internal fun savedSetupResume(ctx:Context):List<String> =
    ctx.records().getString("resume",null)?.split(',')?.filter{it.isNotBlank()}.orEmpty()

/** El usuario cancela o elimina: se olvida el APK y se quita de la cola para que no se reanude solo. */
internal fun forgetEmulatorDownload(ctx:Context,id:String){
    val app=ctx.applicationContext
    // La red puede tardar en soltar la tarea: el botón lo refleja al momento.
    activeDownloads[id]?.let{it.cancelling=it.task!=null;it.task?.cancel();it.ready?.delete();it.ready=null;it.message=""}
    if(readyDownloads()==0)app.getSystemService(android.app.NotificationManager::class.java).cancel(DownloadWorker.DONE_ID)
    app.records().edit().remove("ok:"+id).remove("notified:"+id).remove("auto:"+id).apply()
    app.getSharedPreferences("emulator_setup",Context.MODE_PRIVATE).edit().remove(id).apply()
}

/** Recupera APK verificados y reanuda descargas pendientes tras cerrar o reiniciar la app. */
internal fun restoreDownloads(ctx:Context){
    val app=ctx.applicationContext
    val records=app.records()
    val dir=File(app.cacheDir,"packages")
    for((key,value) in records.all){
        if(!key.startsWith("ok:"))continue
        val id=key.removePrefix("ok:")
        val file=File(dir,"$id.apk")
        if(file.isFile && value=="${file.length()}:${file.lastModified()}"){
            val state=activeDownloads.getOrPut(id){DownloadState()}
            if(state.ready==null)state.ready=file
        }else records.edit().remove(key).apply()
    }
    val queue=app.getSharedPreferences("emulator_setup",Context.MODE_PRIVATE)
    for((id,value) in queue.all){
        val state=activeDownloads[id]
        if(state?.task!=null || state?.ready?.isFile==true || state?.message?.isNotEmpty()==true || !downloadable(id))continue
        val system=(value as? Set<*>)?.filterIsInstance<String>()?.firstOrNull{
            profiles[it]?.any{p->p.id==id}==true && id !in app.detect(it)
        } ?: continue
        startEmulatorDownload(app,system,id)
    }
    if(AdbAccess.linked(app))downloadScope.launch{installReady(app)}
}

/** Descargas pedidas por el usuario que aún no tienen APK verificado ni emulador instalado: (sistema, id). */
private fun pendingQueue(app:Context):List<Pair<String,String>>{
    val dir=File(app.cacheDir,"packages")
    val records=app.records()
    return app.getSharedPreferences("emulator_setup",Context.MODE_PRIVATE).all.mapNotNull{(id,value)->
        if(!downloadable(id))return@mapNotNull null
        val file=File(dir,"$id.apk")
        if(file.isFile && records.getString("ok:"+id,null)=="${file.length()}:${file.lastModified()}")return@mapNotNull null
        val system=(value as? Set<*>)?.filterIsInstance<String>()?.firstOrNull{
            profiles[it]?.any{p->p.id==id}==true && id !in app.detect(it)
        } ?: return@mapNotNull null
        system to id
    }
}

/**
 * Reanuda sin interfaz las descargas en cola (tras cerrar la app o reiniciar). Devuelve true si todas terminaron.
 * Omite las que ya gestiona este proceso. El usuario sigue confirmando la instalación en Android.
 */
internal suspend fun resumeQueuedDownloads(app:Context):Boolean{
    var complete=true
    for((system,id) in pendingQueue(app)){
        if(activeDownloads[id]?.task!=null)continue
        var attempt=1
        while(true){
            try{
                val file=download(app,system,id){
                    check(app.getSharedPreferences("emulator_setup",Context.MODE_PRIVATE).contains(id)){"Descarga cancelada"}
                }
                rememberVerified(app,id,file)
                break
            }catch(e:IOException){
                if(attempt>=maxAttempts){complete=false;break}
                delay(2000L*attempt);attempt++
            }catch(e:CancellationException){throw e
            }catch(e:Exception){complete=false;break} // verificación fallida o cancelada por el usuario: no se reintenta
        }
    }
    return complete
}

/** Cuántos APK verificados esperan instalación y cuáles aún no se han avisado. Marca como avisados los devueltos. */
internal fun takeUnnotifiedReady(app:Context):Int{
    val dir=File(app.cacheDir,"packages")
    val records=app.records()
    val fresh=records.all.keys.filter{it.startsWith("ok:")}.map{it.removePrefix("ok:")}.filter{id->
        File(dir,"$id.apk").isFile && !records.getBoolean("notified:"+id,false)
    }
    records.edit().apply{fresh.forEach{putBoolean("notified:"+it,true)}}.apply()
    return fresh.size
}
internal fun hasQueuedDownloads(app:Context)=pendingQueue(app).isNotEmpty()

/** Texto y porcentaje para la notificación; null si no hay descargas activas. */
internal fun activeDownloadSummary():Triple<String,Int,Int>?{
    val active=activeDownloads.entries.filter{it.value.task!=null}
    if(active.isEmpty())return null
    val id=active.first().key
    val title=profiles.values.flatten().firstOrNull{it.id==id}?.name ?: id
    return Triple(title,active.first().value.pct,active.size)
}
internal fun readyDownloads():Int=activeDownloads.values.count{it.ready?.isFile==true}

internal fun emulatorInstalling(id:String)=activeDownloads[id]?.installing==true
internal fun emulatorTransfer(id:String):Int?=activeDownloads[id]?.takeIf{it.task!=null}?.pct

/** Terminó sin APK (fallo o cancelada): hay un mensaje en su fila y se puede reintentar. */
internal fun emulatorFailed(id:String)=activeDownloads[id]?.let{it.task==null && it.ready==null && it.message.isNotBlank()}==true

internal fun verifiedEmulator(id:String):File?=activeDownloads[id]?.ready?.takeIf{it.isFile}

internal fun installerIntent(context:Context,file:File):Intent{
    val uri=FileProvider.getUriForFile(context,context.packageName+".downloads",file)
    return Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

@Composable fun DownloadOption(system:String,name:String,id:String){
    val ctx=LocalActivity.current ?: return
    val state=remember(id){activeDownloads.getOrPut(id){DownloadState()}}
    val file=state.ready
    val application=ctx.applicationContext
    // Sin este permiso Android 13+ descarta el progreso y el aviso de fin; se descarga aunque se niegue.
    val notifications=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){startEmulatorDownload(application,system,id)}
    when{
        state.task!=null -> {
            Text("Descargando "+name,color=Ice)
            DownloadAction(Ic.Close,if(state.cancelling)"Cancelando…" else "Cancelar · "+state.pct+"%",false){forgetEmulatorDownload(application,id)}
            DownloadProgress(state.pct)
        }
        state.installing -> Text("Instalando "+name+"…",color=Ice)
        state.installed -> Text(name+" instalado",color=Cyan)
        file!=null -> {
            Text("APK verificado · Listo para instalar",color=Cyan)
            DownloadAction(Ic.GetApp,"Instalar "+name){
                try{
                    if(!ctx.packageManager.canRequestPackageInstalls()){
                        state.message="Autoriza esta fuente si confías en ella. Vuelve y pulsa Instalar."
                        ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,("package:"+ctx.packageName).toUri()))
                    }else{
                        ctx.startActivity(installerIntent(ctx,file))
                        state.message="La instalación se gestiona en Android."
                    }
                }catch(_:Exception){state.message="No se pudo abrir el instalador. Usa la página del proyecto."}
            }
            TextButton(onClick={forgetEmulatorDownload(application,id)}){Text("Eliminar descarga")}
        }
        else->DownloadAction(Ic.CloudDownload,"Descargar"){
            if(android.os.Build.VERSION.SDK_INT>=33)notifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            else startEmulatorDownload(application,system,id)
        }
    }
    if(state.message.isNotEmpty())Text(state.message,color=Muted)
}

@Composable internal fun DownloadProgress(percent:Int){
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)).background(Stroke)){
        val shown by androidx.compose.animation.core.animateFloatAsState((percent/100f).coerceIn(0f,1f),label="avance")
        Box(Modifier.fillMaxWidth(shown).fillMaxHeight().background(Cyan))
    }
}

/** Barra global: qué se está descargando en segundo plano (emuladores, portadas y datos) y cuánto lleva. */
@Composable internal fun DownloadBanner(model:LibraryModel?=null){
    val active=activeDownloads.entries.filter{it.value.task!=null}
    val art=model?.takeIf{it.artStatus!=null}
    val info=model?.takeIf{it.downloading!=null && it.fetchTotal>0}
    val video=model?.videoTransfer
    val update=updateState.takeIf{it.busy && it.info!=null}
    if(active.isEmpty() && art==null && info==null && video==null && update==null)return
    Column(Modifier.fillMaxWidth().background(Ink.copy(.38f),RoundedCornerShape(10.dp)).padding(horizontal=10.dp,vertical=5.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
        @Composable fun row(label:String,detail:String,percent:Int?){
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(label,Modifier.weight(1f),color=Ice.copy(.9f),fontSize=11.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Text(detail,color=Cyan,fontSize=11.sp)
                }
                if(percent==null)LinearProgressIndicator(Modifier.fillMaxWidth(),color=Cyan) else DownloadProgress(percent)
            }
        }
        for((id,state) in active){
            val title=profiles.values.flatten().firstOrNull{it.id==id}?.name ?: id
            row("Descargando emulador · "+title,"${state.pct}%",state.pct)
        }
        if(info!=null)row("Portadas, logos e información","${info.downloading} de ${info.fetchTotal}",(info.downloading!!*100/info.fetchTotal))
        if(video!=null)row("Video · "+video.first,video.second?.let{"$it%"} ?: "En curso",video.second)
        if(update!=null)row("Actualización de OmniDeck","${update.pct}%",update.pct)
        if(art!=null && art.artTotal>0)row("Descarga de arte","${art.artDone} de ${art.artTotal}",art.artDone*100/art.artTotal)
    }
}

@Composable private fun MediaDownloadDetails(item:MediaTransfer?,percent:Int,cancelling:Boolean,
    onSkip:(MediaTransfer)->Unit,onCancel:()->Unit){
    var menu by remember{mutableStateOf(false)}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
            Text(if(cancelling) "Cancelando…" else item?.item ?: "Preparando…",
                color=Ice,fontWeight=FontWeight.SemiBold)
            if(item!=null)Text(listOfNotNull(item.title,item.source).joinToString(" · "),
                color=Muted,fontSize=13.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        if(!cancelling)Box{
            Tool(Ic.MoreVert,"Opciones de descarga",size=38){menu=true}
            DropdownMenu(menu,{menu=false}){
                if(item?.gameId!=null && item.item!="Omitiendo este juego…"){
                    DropdownMenuItem(text={Text("Omitir este juego")},leadingIcon={Icon(Ic.SkipNext,null)},
                        onClick={menu=false;onSkip(item)})
                }
                DropdownMenuItem(text={Text("Cancelar descarga")},leadingIcon={Icon(Ic.Close,null)},
                    onClick={menu=false;onCancel()})
            }
        }
    }
    DownloadProgress(percent.coerceIn(0,100))
}

/** Página Descargas: lo que está en curso, lo listo para instalar y lo que espera en cola. */
@Composable internal fun DownloadsPage(model:LibraryModel,wide:Boolean){
    val app=LocalContext.current.applicationContext
    var queued by remember{mutableStateOf(emptyList<Pair<String,String>>())}
    LaunchedEffect(Unit){ while(true){ queued=withContext(Dispatchers.IO){pendingQueue(app)}; delay(2000) } }
    val running=activeDownloads.entries.filter{it.value.task!=null}.map{it.key}
    val ready=activeDownloads.entries.filter{it.value.task==null && !it.value.installed && it.value.ready?.isFile==true}.map{it.key}
    val waiting=queued.filter{it.second !in running && it.second !in ready}
    fun name(id:String)=profiles.values.flatten().firstOrNull{it.id==id}?.name ?: id
    fun system(id:String)=profiles.entries.firstOrNull{e->e.value.any{it.id==id}}?.key ?: ""
    val art=model.artStatus!=null && model.artTotal>0
    val info=model.downloading!=null && model.fetchTotal>0
    val video=model.videoTransfer
    val update=updateState.takeIf{it.busy && it.info!=null}
    @Composable fun card(icon:androidx.compose.ui.graphics.vector.ImageVector,title:String,detail:String?=null,body:@Composable ColumnScope.()->Unit){
        Row(Modifier.fillMaxWidth().background(Ink.copy(.5f),RoundedCornerShape(18.dp)).border(1.dp,Stroke,RoundedCornerShape(18.dp)).padding(14.dp),
            horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.Top){
            Box(Modifier.size(44.dp).background(Cyan.copy(.14f),CircleShape),contentAlignment=Alignment.Center){Icon(icon,null,tint=Cyan)}
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(title,color=Ice,fontSize=16.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                if(detail!=null)Text(detail,color=Muted,fontSize=12.sp)
                body()
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=if(wide)20.dp else 12.dp,vertical=14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Text("Descargas",Modifier.weight(1f),fontSize=24.sp,fontWeight=FontWeight.Bold,color=Ice)
        }
        if(running.isEmpty() && ready.isEmpty() && waiting.isEmpty() && !art && !info && video==null && update==null){
            Column(Modifier.fillMaxWidth().padding(vertical=64.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){
                Icon(Ic.CloudDownload,null,Modifier.size(56.dp),tint=Muted.copy(.6f))
                Text("No hay descargas",color=Ice,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
                Text("Aquí verás los emuladores y el arte que estés descargando.",color=Muted,fontSize=13.sp)
            }
            return@Column
        }
        if(running.isNotEmpty() || art || info || video!=null || update!=null){
            Label("EN CURSO")
            if(info)card(Ic.Image,"Portadas, logos e información","${model.downloading} de ${model.fetchTotal} juegos"){
                MediaDownloadDetails(model.fetchItem,model.downloading!!*100/model.fetchTotal,model.cancellingFetch,
                    onSkip={model.skipMedia(it,art=false)},onCancel=model::cancelFetch)
            }
            if(art)card(Ic.Image,"Descarga de arte","${model.artDone} de ${model.artTotal} juegos"){
                MediaDownloadDetails(model.artItem,model.artDone*100/model.artTotal,model.cancellingArt,
                    onSkip={model.skipMedia(it,art=true)},onCancel=model::cancelArt)
            }
            if(video!=null)card(Ic.VideoLibrary,"Video",video.first){
                val percent=video.second
                if(percent==null)LinearProgressIndicator(Modifier.fillMaxWidth(),color=Cyan)
                else DownloadProgress(percent)
            }
            if(update!=null)card(Ic.SystemUpdate,"Actualización de OmniDeck","${update.pct}%"){DownloadProgress(update.pct)}
            for(id in running)card(Ic.CloudDownload,name(id),"Emulador"){key(id){DownloadOption(system(id),name(id),id)}}
        }
        if(ready.isNotEmpty()){
            Label("LISTAS PARA INSTALAR")
            for(id in ready)card(Ic.GetApp,name(id),"Emulador"){key(id){DownloadOption(system(id),name(id),id)}}
        }
        if(waiting.isNotEmpty()){
            Label("EN COLA")
            for((s,id) in waiting)card(Ic.Schedule,name(id),systems[s]){key(id){DownloadOption(s,name(id),id)}}
        }
    }
}

/** Completa la instalación sin convertir la selección automática en una preferencia fija. */
private fun configureInstalled(ctx:Context,notify:(String)->Unit){
    val prefs=ctx.getSharedPreferences("emulator_setup",Context.MODE_PRIVATE)
    val editor=prefs.edit()
    for((id,value) in prefs.all){
        val requested=(value as? Set<*>)?.filterIsInstance<String>().orEmpty()
        val installed=requested.filter{it in profiles && id in ctx.detect(it)}
        if(installed.isEmpty())continue
        editor.remove(id)
        if("NDS" in installed)notify("Nintendo DS listo. Abre el emulador y selecciona la carpeta de ROMs.")
        else notify("Emulador instalado · "+installed.joinToString { systems[it] ?: it })
    }
    editor.apply()
}

@Composable internal fun ConfigureInstalledDownloads(activity:MainActivity,onConfigured:(String)->Unit){
    val notify by rememberUpdatedState(onConfigured)
    val lifecycleState by activity.lifecycle.currentStateFlow.collectAsState()
    var prompting by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf(false)}
    val installer=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){
        prompting=false
        configureInstalled(activity){notify(it)}
    }
    AdbAccess.changes
    val linked=AdbAccess.linked(activity)
    val next=activeDownloads.entries.firstOrNull{(id,state)->
        state.ready?.isFile==true && state.task==null &&
            activity.records().getBoolean("auto:"+id,false)
    }
    LaunchedEffect(next?.key,lifecycleState,prompting,linked){
        if(next==null || prompting || linked || lifecycleState!=Lifecycle.State.RESUMED ||
            !activity.packageManager.canRequestPackageInstalls())return@LaunchedEffect
        val id=next.key
        val file=next.value.ready ?: return@LaunchedEffect
        activity.records().edit().remove("auto:"+id).apply()
        if(runCatching{activity.packageManager.getPackageInfo(id,0)}.isSuccess)return@LaunchedEffect
        prompting=true
        if(runCatching{installer.launch(installerIntent(activity,file))}.isFailure)prompting=false
    }
    DisposableEffect(activity){
        val listener=LifecycleEventObserver{_,event->
            if(event==Lifecycle.Event.ON_RESUME){
                configureInstalled(activity){notify(it)}
                restoreDownloads(activity)
            }
        }
        activity.lifecycle.addObserver(listener)
        onDispose{activity.lifecycle.removeObserver(listener)}
    }
}

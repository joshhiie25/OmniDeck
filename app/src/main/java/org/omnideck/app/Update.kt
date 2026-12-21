package org.omnideck.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.*
import androidx.core.net.toUri
import kotlinx.coroutines.*
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.File

internal const val UPDATE_REPO = "joshhiie25/OmniDeck"

internal data class UpdateInfo(val version:String,val url:String,val sha:String,val size:Long)

/** «v0.8.21», «0.8.21-alpha» → [0, 8, 21]. Devuelve null si no empieza por números separados por puntos. */
internal fun parseVersion(text:String):List<Int>? =
    Regex("^v?([0-9]+(?:[.][0-9]+)*)").find(text.trim())?.groupValues?.get(1)?.split('.')?.map{it.toIntOrNull() ?: return null}

internal fun isNewer(current:String,candidate:String):Boolean {
    val a=parseVersion(current) ?: return false
    val b=parseVersion(candidate) ?: return false
    for(i in 0 until maxOf(a.size,b.size)){
        val x=a.getOrElse(i){0}; val y=b.getOrElse(i){0}
        if(x!=y)return y>x
    }
    fun stage(version:String):Pair<Int,Int>{
        val suffix=version.trim().substringAfter('-',"")
        val name=suffix.substringBefore('.')
        val number=suffix.substringAfter('.',"0").toIntOrNull() ?: 0
        return (listOf("alpha","beta","rc","").indexOf(name)) to number
    }
    val (currentStage,currentBuild)=stage(current)
    val (candidateStage,candidateBuild)=stage(candidate)
    if(currentStage<0 || candidateStage<0)return false
    return candidateStage>currentStage || candidateStage==currentStage && candidateBuild>currentBuild
}

/**
 * Elige, entre las publicaciones de [repo], el APK más nuevo que [current] y sin borrador.
 * Exige un APK alfa con el nombre de su versión, un SHA-256 publicado y una dirección dentro del propio repositorio.
 */
internal fun pickUpdate(json:String,repo:String,current:String):UpdateInfo? {
    val releases=JSONArray(json)
    var best:UpdateInfo?=null
    for(i in 0 until releases.length()){
        val release=releases.getJSONObject(i)
        if(release.optBoolean("draft"))continue
        val tag=release.optString("tag_name")
        val version=tag.removePrefix("v")
        if(!version.matches(Regex("[0-9]+(?:[.][0-9]+)*(?:-alpha(?:[.][0-9]+)?)?")))continue
        val assetName="OmniDeck-"+if('-' in version)"$version.apk" else "$version-alpha.apk"
        if(!isNewer(current,version) || best!=null && !isNewer(best.version,version))continue
        val assets=release.optJSONArray("assets") ?: continue
        for(j in 0 until assets.length()){
            val asset=assets.getJSONObject(j)
            val url=asset.optString("browser_download_url")
            val sha=asset.optString("digest").removePrefix("sha256:")
            val size=asset.optLong("size")
            if(asset.optString("name")==assetName && sha.matches(Regex("[a-f0-9]{64}")) && size in 1..(128L*1024*1024) &&
                url=="https://github.com/$repo/releases/download/$tag/$assetName"){
                best=UpdateInfo(version,url,sha,size); break
            }
        }
    }
    return best
}

internal class UpdateState {
    var message by mutableStateOf("")
    var busy by mutableStateOf(false)
    var pct by mutableIntStateOf(0)
    var info by mutableStateOf<UpdateInfo?>(null)
    var ready by mutableStateOf<File?>(null)
}
internal val updateState=UpdateState()
private val updateScope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)

@Suppress("DEPRECATION")
private val signatureFlags=if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
@Suppress("DEPRECATION")
private fun signers(info:android.content.pm.PackageInfo?):Set<List<Byte>> =
    (if(Build.VERSION.SDK_INT>=28)info?.signingInfo?.apkContentsSigners else info?.signatures)
        ?.map{it.toByteArray().toList()}?.toSet().orEmpty()

private suspend fun fetchUpdate(ctx:Context):UpdateInfo? = withContext(Dispatchers.IO){
    val body=fetchHttps("https://api.github.com/repos/$UPDATE_REPO/releases?per_page=10"){
        val data=ByteArrayOutputStream(); transfer(it,data,2_000_000); data.toString("UTF-8")
    }
    pickUpdate(body,UPDATE_REPO,appVersion(ctx))
}

private suspend fun fetchApk(ctx:Context,info:UpdateInfo,progress:(Int)->Unit):File = withContext(Dispatchers.IO){
    val job=coroutineContext.job
    val dir=File(ctx.cacheDir,"packages").apply{mkdirs()}
    val partial=File.createTempFile("pending",".part",ctx.cacheDir)
    try{
        var previous=-1
        val digest=fetchHttps(info.url){ input->
            partial.outputStream().use{ out->
                transfer(input,out,info.size){ count->
                    job.ensureActive()
                    val pct=(count*100/info.size).toInt()
                    if(pct!=previous){progress(pct);previous=pct}
                }
            }
        }
        require(digest==info.sha && partial.length()==info.size){"SHA-256 incorrecto"}
        val pm=ctx.packageManager
        val candidate=pm.getPackageArchiveInfo(partial.path,signatureFlags)
        require(candidate?.packageName==ctx.packageName){"Paquete no reconocido"}
        require(candidate?.versionName==info.version){"Versión distinta de la anunciada"}
        val mine=signers(pm.getPackageInfo(ctx.packageName,signatureFlags))
        require(mine.isNotEmpty() && signers(candidate)==mine){"La firma no coincide con la de esta instalación"}
        val result=File(dir,"omnideck-update.apk")
        check(partial.renameTo(result) || partial.copyTo(result,true).exists())
        result
    }finally{partial.delete()}
}

internal fun checkForUpdate(ctx:Context){
    val st=updateState
    if(st.busy)return
    val app=ctx.applicationContext
    st.busy=true; st.message="Buscando…"; st.ready=null; st.info=null; st.pct=0
    updateScope.launch{
        try{
            val info=fetchUpdate(app)
            st.info=info
            st.message=if(info==null)"OmniDeck está al día (${appVersion(app)})." else "Hay una versión nueva: ${info.version}."
        }catch(e:CancellationException){throw e}
        catch(e:Exception){ st.message=downloadError(e).replace("Pulsa Descargar para reintentar.","Inténtalo de nuevo.") }
        finally{ st.busy=false }
    }
}

internal fun downloadUpdate(ctx:Context){
    val st=updateState; val info=st.info ?: return
    if(st.busy)return
    val app=ctx.applicationContext
    st.busy=true; st.pct=0; st.message="Descargando ${info.version}…"
    updateScope.launch{
        try{
            st.ready=fetchApk(app,info){st.pct=it}
            st.message="APK verificado (SHA-256 y firma) · Listo para instalar."
        }catch(e:CancellationException){throw e}
        catch(e:Exception){ st.message=downloadError(e) }
        finally{ st.busy=false }
    }
}

@Composable fun UpdateSection() {
    val ctx=LocalActivity.current ?: return
    val st=updateState
    LaunchedEffect(ctx){if(st.message.isEmpty())checkForUpdate(ctx)}
    val ready=st.ready?.takeIf{it.isFile}
    when{
        ready!=null -> Option(Ic.GetApp,"Instalar OmniDeck ${st.info?.version.orEmpty()}",st.message){
            if(!ctx.packageManager.canRequestPackageInstalls()){
                st.message="Autoriza esta fuente si confías en ella. Vuelve y pulsa Instalar."
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,("package:"+ctx.packageName).toUri()))
            } else ctx.startActivity(installerIntent(ctx,ready))
        }
        st.info!=null && !st.busy -> Option(Ic.CloudDownload,"Descargar OmniDeck ${st.info?.version.orEmpty()}",
            "${st.message}"){downloadUpdate(ctx)}
        else -> Option(Ic.Sync,if(st.busy) "Trabajando · ${if(st.pct>0) "${st.pct}%" else "…"}" else "Buscar actualizaciones",
            st.message){ if(!st.busy)checkForUpdate(ctx) }
    }
}

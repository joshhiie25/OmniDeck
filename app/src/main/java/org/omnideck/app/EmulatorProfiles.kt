package org.omnideck.app

import android.content.Context
import androidx.core.content.edit
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val catalogUrl="https://raw.githubusercontent.com/joshhiie25/OmniDeck-Emulator-Profiles/main/profiles.json"
private val tierKeys=listOf("low","medium","high")
private val tierNames=listOf("Gama baja","Gama media","Gama alta")
private val refreshLock=Mutex()

private fun Context.catalogPrefs()=getSharedPreferences("emulator_catalog",Context.MODE_PRIVATE)

private fun Context.catalog()=runCatching{
    JSONObject(catalogPrefs().getString("json",null) ?: return null)
}.getOrNull()

internal suspend fun refreshEmulatorProfiles(context:Context,force:Boolean=false)=withContext(Dispatchers.IO){
    refreshLock.withLock{
        val prefs=context.catalogPrefs()
        val now=System.currentTimeMillis()
        if(!force && now-prefs.getLong("updated",0) in 0 until 86_400_000L)return@withLock
        runCatching{
            val raw=fetchHttps(catalogUrl){input->
                val output=ByteArrayOutputStream()
                transfer(input,output,128*1024L)
                output.toString("UTF-8")
            }
            val json=JSONObject(raw)
            require(json.getInt("schemaVersion")==1 && json.has("emulators"))
            prefs.edit{
                putString("json",raw)
                putLong("updated",now)
            }
        }
        Unit
    }
}

internal fun Context.catalogDisplay(id:String):String?=
    catalog()?.optJSONObject("emulators")?.optJSONObject(id)?.optString("display")

internal fun Context.supportsPpssppLaunchProfile(id:String):Boolean{
    if(id !in setOf("org.ppsspp.ppsspp","org.ppsspp.ppssppgold"))return false
    return runCatching{packageManager.getPackageInfo(id,0).versionName.orEmpty()
        .removePrefix("v").substringBefore('-').split('.').map{it.toInt()}}
        .getOrNull()?.let{version->
            version.size>=3 && (version[0]>2 || version[0]==2 && (version[1]>0 || version[2]>=1))
        }==true
}

internal fun Context.usesPpssppLaunchProfile(id:String)=catalogPrefs().getBoolean("ppssppProfile:$id",false)

internal fun Context.setPpssppLaunchProfile(id:String,enabled:Boolean){
    catalogPrefs().edit{putBoolean("ppssppProfile:$id",enabled)}
}

private fun JSONObject.emulatorEntry(id:String):JSONObject?{
    val emulators=optJSONObject("emulators") ?: return null
    return emulators.optJSONObject(id)
        ?: if(id=="org.ppsspp.ppssppgold")emulators.optJSONObject("org.ppsspp.ppsspp") else null
}

internal fun Context.ppssppLaunchArguments(id:String):String?{
    if(!usesPpssppLaunchProfile(id) || !supportsPpssppLaunchProfile(id))return null
    val tier=tierKeys[inspectHardware(this).level]
    val scale=catalog()?.emulatorEntry(id)?.optJSONObject("launchSettings")
        ?.optJSONObject(tier)?.optInt("resolutionScale")?.takeIf{it in 1..4} ?: return null
    return "--resolution-scale=$scale"
}

internal fun Context.integratedCatalogProfile(system:String):GameProfile?{
    if(system !in internalSystems)return null
    val tier=tierKeys[inspectHardware(this).level]
    val settings=catalog()?.optJSONObject("integratedDefaults")?.optJSONObject(tier) ?: return null
    val scale=ScaleMode.entries.firstOrNull{it.name==settings.optString("scale")} ?: return null
    return GameProfile(scale=scale,smooth=settings.optBoolean("smooth"))
}

@Composable
internal fun EmulatorProfilesDialog(context:Context,app:Emulator,close:()->Unit){
    val level=inspectHardware(context).level
    var refresh by remember(app.id){mutableIntStateOf(0)}
    val result by produceState<Result<List<String>>?>(null,app.id,refresh){
        value=null
        refreshEmulatorProfiles(context,force=refresh>0)
        value=withContext(Dispatchers.IO){
            runCatching{
                val json=checkNotNull(context.catalog())
                val entry=json.emulatorEntry(app.id)
                if(entry==null)emptyList() else buildList{
                    for(field in listOf("permissions","folders")){
                        val items=entry.getJSONArray(field)
                        repeat(items.length()){add(items.getString(it))}
                    }
                    val recommendations=entry.getJSONObject("profiles")
                    add(tierNames[level]+" detectada · "+recommendations.getString(tierKeys[level]))
                    add(entry.getString("validation"))
                }
            }
        }
    }
    AlertDialog(
        onDismissRequest=close,
        title={Text("Perfiles · "+app.name)},
        text={
            val rows=result?.getOrNull()
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
                when{
                    result==null->Text("Descargando perfiles…")
                    rows==null->Text("No se pudo descargar el catálogo.")
                    rows.isEmpty()->Text(tierNames[level]+" detectada. El catálogo descargado no incluye este emulador.")
                    else->rows.forEach{Text(it)}
                }
            }
        },
        dismissButton={TextButton(enabled=result!=null,onClick={refresh++}){Text("Actualizar")}},
        confirmButton={TextButton(onClick=close){Text("Cerrar")}}
    )
}

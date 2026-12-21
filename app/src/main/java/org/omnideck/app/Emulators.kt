package org.omnideck.app

import android.content.*
import android.content.pm.PackageManager
import android.os.Environment
import android.provider.DocumentsContract
import androidx.core.net.toUri
import androidx.core.content.edit
data class Emulator(val id:String,val name:String,val activity:String)
private const val ds="me.magnum.melonds.ui.emulator.EmulatorActivity"
private const val eden="org.yuzu.yuzu_emu.activities.EmulationActivity"
private const val n64="paulscode.android.mupen64plusae.SplashActivity"
private const val mupenAeId="org.mupen64plusae.v3.alpha"
private const val mupenRomPath="paulscode.android.mupen64plusae.ActivityHelper.Keys.ROM_PATH"
internal const val dolphinId="org.dolphinemu.dolphinemu"
internal const val azaharId="org.azahar_emu.azahar"
internal const val azaharPlayId="io.github.lime3ds.android"
internal const val flycastId="com.flycast.emulator"
internal const val saturnId="com.explusalpha.SaturnEmu"
internal const val duckStationId="com.github.stenzek.duckstation"
internal const val vita3kId="org.vita3k.emulator"
internal const val masterGearId="com.fms.mg"
internal const val easyRpgId="org.easyrpg.player"
internal const val cemuPlusId="info.cemu.cemuplus"
internal const val retroArchId="com.retroarch"
internal const val atari2600Id="com.explusalpha.A2600Emu"
private const val retroArchActivity="com.retroarch.browser.retroactivity.RetroActivityFuture"
internal val retroArchIds=setOf(retroArchId,"com.retroarch.aarch64","com.retroarch.ra32")
private val retroArchCores=mapOf("32X" to "picodrive","A78" to "prosystem")
private val dolphin=Emulator(dolphinId,"Dolphin","org.dolphinemu.dolphinemu.ui.main.TvMainActivity")
private const val azaharActivity="org.citra.citra_emu.activities.EmulationActivity"
private fun ex(id:String,name:String)=listOf(Emulator("com.explusalpha."+id,name,"com.imagine.BaseActivity"))
private fun retroArchProfiles(core:String)=retroArchIds.map{id->
    val variant=when(id){"com.retroarch.aarch64"->" 64 bits";"com.retroarch.ra32"->" 32 bits";else->""}
    Emulator(id,"RetroArch$variant · $core",retroArchActivity)
}
val profiles=linkedMapOf(
    "NDS" to listOf(Emulator("me.magnum.melondualds","WatermelonDS",ds),Emulator("me.magnum.melonds","melonDS",ds)),
    "GBA" to ex("GbaEmu","GBA.emu"),
    "GB" to ex("GbcEmu","GBC.emu"), "GBC" to ex("GbcEmu","GBC.emu"),
    "N64" to listOf(Emulator(mupenAeId,"Mupen64Plus AE",n64),
        Emulator("org.mupen64plusae.v3.fzurita","M64Plus FZ",n64),
        Emulator("org.mupen64plusae.v3.fzurita.pro","M64Plus FZ Pro",n64)),
    "PCE" to listOf(Emulator("com.PceEmu","PCE.emu","com.imagine.BaseActivity")), "LNX" to ex("LynxEmu","Lynx.emu"),
    "NGP" to ex("NgpEmu","NGP.emu"), "NGC" to ex("NgpEmu","NGP.emu"),
    "WS" to ex("SwanEmu","Swan.emu"), "WSC" to ex("SwanEmu","Swan.emu"),
    "PSP" to listOf(
        Emulator("org.ppsspp.ppsspp","PPSSPP","org.ppsspp.ppsspp.PpssppActivity"),
        Emulator("org.ppsspp.ppssppgold","PPSSPP Gold","org.ppsspp.ppsspp.PpssppActivity"),
        Emulator("org.ppsspp.ppsspplegacy","PPSSPP Legacy","org.ppsspp.ppsspp.PpssppActivity")),
    "PS2" to listOf(Emulator("xyz.aethersx2.android","AetherSX2 / NetherSX2","xyz.aethersx2.android.EmulationActivity")),
    "NSW" to listOf(Emulator("dev.eden.eden_emulator","Eden",eden),Emulator("dev.eden.eden_emulator.nightly","Eden Nightly",eden)),
    "WIIU" to listOf(Emulator("info.cemu.cemu","Cemu","info.cemu.cemu.emulation.EmulationActivity"),
        Emulator(cemuPlusId,"Cemu Plus","info.cemu.cemu.emulation.EmulationActivity")),
    "ARC" to listOf(Emulator("com.seleuco.mame4d2024","MAME4droid","com.seleuco.mame4droid.MAME4droid")),
    "GC" to listOf(dolphin), "WII" to listOf(dolphin),
    "3DS" to listOf(Emulator(azaharId,"Azahar",azaharActivity),Emulator(azaharPlayId,"Azahar · Google Play",azaharActivity)),
    "DC" to listOf(Emulator(flycastId,"Flycast","com.flycast.emulator.MainActivity")),
    "NAOMI" to listOf(Emulator(flycastId,"Flycast","com.flycast.emulator.MainActivity")),
    "AW" to listOf(Emulator(flycastId,"Flycast","com.flycast.emulator.MainActivity")),
    "SCD" to ex("MdEmu","MD.emu"),
    "PCECD" to listOf(Emulator("com.PceEmu","PCE.emu","com.imagine.BaseActivity")),
    "SMS" to ex("MdEmu","MD.emu"),
    "GG" to listOf(Emulator(masterGearId,"MasterGear","com.fms.emulib.TVActivity")),
    "SAT" to ex("SaturnEmu","Saturn.emu"),
    "PS1" to listOf(Emulator(duckStationId,"DuckStation","com.github.stenzek.duckstation.EmulationActivity")),
    "VITA" to listOf(Emulator(vita3kId,"Vita3K","org.vita3k.emulator.Emulator")),
    "RPG" to listOf(Emulator(easyRpgId,"EasyRPG Player","org.easyrpg.player.InitActivity")),
    "32X" to retroArchProfiles("PicoDrive"),
    "A78" to retroArchProfiles("ProSystem"),
    "A26" to ex("A2600Emu","2600.emu"),
    "MSX" to ex("MsxEmu","MSX.emu"), "COL" to ex("MsxEmu","MSX.emu"),
    "NES" to ex("NesEmu","NES.emu"), "SNES" to (ex("Snes9xPlus","Snes9x EX+")+ex("Snes9x","Snes9x EX")), "MD" to ex("MdEmu","MD.emu")
)
internal fun profilesFor(system:String,dual:Boolean):List<Emulator>{
    val apps=profiles[system].orEmpty()
    return when{
        system=="NDS" && !dual->apps.sortedBy{it.id!="me.magnum.melonds"}
        system=="WIIU" && dual->apps.sortedBy{it.id!=cemuPlusId}
        else->apps
    }
}

fun resolveProfile(system:String,choice:String,available:Set<String>,dual:Boolean=true)=
    profilesFor(system,dual).firstOrNull { it.id in available && (choice=="auto" || choice==it.id) }

internal fun Context.hasEmulatorDisplay():Boolean =
    getSystemService(android.hardware.display.DisplayManager::class.java)
        .getDisplays(android.hardware.display.DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
        .any{it.isValid && it.displayId!=android.view.Display.DEFAULT_DISPLAY}

internal fun Context.detect(system:String)=profiles[system].orEmpty().filter {
    try {
        val info=packageManager.getActivityInfo(ComponentName(it.id,it.activity),0)
        info.enabled && info.exported && info.applicationInfo.enabled && info.permission.isNullOrEmpty()
    } catch(_:PackageManager.NameNotFoundException){ false } catch(_:SecurityException){false}
}.map { it.id }.toSet()
private fun Context.prefs()=getSharedPreferences("emulators",Context.MODE_PRIVATE)
internal fun Context.choice(system:String)=prefs().getString(system,"auto") ?: "auto"
fun Context.routeLabel(system:String):String {
    val choice=choice(system)
    return if(choice=="ask") "Elegir aplicación" else resolveProfile(system,choice,detect(system),hasEmulatorDisplay())?.name ?: "Configurar emulador"
}
fun Context.openExternal(game:Game,onLaunch:(Emulator?)->Unit={}):Boolean {
    val uri=game.location.toUri()
    if(uri.scheme!="content") return false
    val pick=engineChoice(game).takeIf{it!="auto" && it!="internal"}
    val choice=pick ?: choice(game.system)
    val app=resolveProfile(game.system,choice,detect(game.system),hasEmulatorDisplay())
    val legacyMupen=app?.id==mupenAeId && runCatching{
        androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(packageManager.getPackageInfo(mupenAeId,0))==246L
    }.getOrDefault(false)
    if(ExternalReturn.isStopping(app?.id)){
        deckNotice("Espera a que termine de cerrarse el emulador.")
        return true
    }
    val vitaTitle=if(app?.id==vita3kId)runCatching{vitaTitleId(uri)}.getOrNull() else null
    val localPath=if(app?.id==duckStationId || app?.id in retroArchIds)runCatching{externalStoragePath(uri)}.getOrNull() else null
    if((app?.id==duckStationId || app?.id in retroArchIds) && localPath==null){
        deckNotice("Este emulador necesita un juego en el almacenamiento interno o en la tarjeta SD.")
        return false
    }
    val read=Intent.FLAG_GRANT_READ_URI_PERMISSION
    val intent=when {
        choice=="ask" -> Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/octet-stream").addFlags(read),"Abrir con")
        app==null -> return false
        else -> Intent(Intent.ACTION_VIEW,uri).setClassName(app.id,app.activity).addFlags(read or Intent.FLAG_ACTIVITY_NEW_TASK).apply {
            if(legacyMupen){
                // AE 3.0.246 strips the authority from data URIs before forwarding them.
                data=null
                clipData=ClipData.newRawUri("Juego de Nintendo 64",uri)
                putExtra(mupenRomPath,uri.toString())
            }
            if(game.system=="PSP")ppssppLaunchArguments(app.id)?.let{
                putExtra("org.ppsspp.ppsspp.Args",it)
            }
            if(game.system=="PS2"){action=Intent.ACTION_MAIN;putExtra("bootPath",uri.toString())}
            if(game.system=="NSW") setDataAndType(uri,"application/octet-stream")
            if(game.system=="ARC") setDataAndType(uri,if(game.location.lowercase().endsWith(".7z")) "application/x-7z-compressed" else "application/zip")
            if(app.id==dolphinId){
                action=Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                putExtra("AutoStartFile",uri.toString())
            }
            if(app.id==azaharId || app.id==azaharPlayId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if(app.id==masterGearId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if(app.id==duckStationId){
                putExtra("resumeState",false)
                putExtra("bootPath",localPath)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            if(app.id in retroArchIds){
                action=Intent.ACTION_MAIN
                data=null
                putExtra("ROM",localPath)
                putExtra("LIBRETRO","/data/data/${app.id}/cores/${retroArchCores.getValue(game.system)}_libretro_android.so")
                putExtra("CONFIGFILE","${Environment.getExternalStorageDirectory()}/Android/data/${app.id}/files/retroarch.cfg")
            }
            if(app.id==easyRpgId){
                action=Intent.ACTION_MAIN
                data=null
                addCategory(Intent.CATEGORY_LAUNCHER)
                deckNotice("Elige el juego en EasyRPG Player.")
            }
            if(app.id==vita3kId){
                action=if(vitaTitle==null)Intent.ACTION_MAIN else "LAUNCH_$vitaTitle"
                if(vitaTitle!=null)putExtra("AppStartParameters",arrayOf("-r",vitaTitle))
                else deckNotice("Instala el juego en Vita3K y crea un archivo .psvita con su ID de título.")
            }
            if(game.system=="NDS"){
                action=app.id+".LAUNCH_ROM"
                putExtra("uri",uri.toString())
            }
        }
    }
    return try {
        if(app?.id in setOf(flycastId,saturnId) || game.system in setOf("SCD","PCECD")){
            val tracks=runCatching{if(game.system=="NAOMI")naomiDiscUris(uri) else discTrackUris(uri)}.getOrDefault(emptyList())
            if(tracks.isNotEmpty())intent.clipData=ClipData.newRawUri("Pistas del disco",uri).apply{
                tracks.forEach{addItem(ClipData.Item(it))}
            }
        }
        onLaunch(app)
        // These launchers finish before the emulation activity is done reading the ROM.
        if(app!=null && (app.id==dolphinId || legacyMupen))ExternalReturn.grantSessionRom(this,app.id,uri)
        val display=(this as? android.app.Activity)?.window?.decorView?.display?.displayId
        if(display==null)startActivity(intent)
        else startActivity(intent,android.app.ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle())
        true
    } catch(_:RuntimeException){false}
}

private fun externalStoragePath(uri:android.net.Uri):String?{
    if(uri.authority!="com.android.externalstorage.documents")return null
    val id=DocumentsContract.getDocumentId(uri)
    val path=id.substringAfter(':',"")
    if(path.isBlank() || path.split('/').any{it.isEmpty() || it==".." || it=="."})return null
    val volume=id.substringBefore(':')
    val root=when{
        volume=="primary"->Environment.getExternalStorageDirectory().path
        volume.matches(Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}"))->"/storage/$volume"
        else->return null
    }
    return "$root/$path"
}

/** Avisos de primer uso: se muestran en Ver detalles, nunca antes de jugar. */
internal val setupNotes=mapOf(
    "PS2" to "Abre AetherSX2 o NetherSX2 desde Gestionar emuladores. Completa su asistente, importa la BIOS de tu consola y selecciona la carpeta de juegos de PS2 antes de jugar.",
    "NDS" to "Nintendo DS: el emulador debe tener autorizada la carpeta de ROMs en sus propios ajustes.",
    "N64" to "Nintendo 64: Mupen64Plus AE pide su propio permiso de almacenamiento la primera vez.",
    "NSW" to "Switch: Eden necesita sus propias claves y firmware, que debes aportar tú. OmniDeck no los incluye ni los descarga.",
    "ARC" to "Arcade: cada ROM debe ser del set que espera la versión de MAME del emulador (y los juegos de Neo Geo necesitan su BIOS en el mismo ZIP o carpeta). Configura la carpeta de ROMs en MAME4droid.",
    "WIIU" to "Wii U: Cemu se configura por su cuenta (claves y ajustes gráficos). OmniDeck solo le pasa el juego.",
    "VITA" to "Instala primero el juego en Vita3K. OmniDeck lo abre por su ID de título, desde el VPK o un archivo .psvita.",
    "NAOMI" to "Configura tu BIOS de Naomi en Flycast. Si el juego usa un CHD, consérvalo en la subcarpeta con el nombre del ZIP.",
    "AW" to "Configura tu BIOS de Atomiswave en Flycast.",
    "SCD" to "Configura la BIOS de la región de tu disco en MD.emu.",
    "PCECD" to "Configura tu System Card de PC Engine CD en PCE.emu.",
    "32X" to "En RetroArch, instala el núcleo PicoDrive desde el descargador de núcleos y autoriza el acceso al almacenamiento.",
    "A78" to "En RetroArch, instala el núcleo ProSystem desde el descargador de núcleos y autoriza el acceso al almacenamiento.",
    "MSX" to "Para imágenes de disquete, configura los archivos de sistema de MSX en MSX.emu.",
    "COL" to "Configura tu BIOS de ColecoVision en MSX.emu.",
    "RPG" to "Añade la carpeta de juegos en EasyRPG Player. El emulador abre su propia biblioteca para elegir el título.")

/** Motores para un juego: el núcleo integrado (si existe) y los emuladores externos instalados. */
internal fun Context.engines(game:Game):List<Pair<String,String>> =
    (if(game.internal) listOf("internal" to coreName(game.system)+" · Integrado") else emptyList()) +
        profiles[game.system].orEmpty().filter{it.id in detect(game.system)}.map{it.id to it.name+" · Externo"}
internal fun Context.engineChoice(game:Game)=prefs().getString("engine:"+game.id,"auto") ?: "auto"
internal fun Context.setEngine(game:Game,id:String){prefs().edit{putString("engine:"+game.id,id)}}
/** Motor efectivo: «auto» usa el integrado si existe; una elección que ya no está instalada vuelve a automático. */
internal fun Context.engineFor(game:Game):String{
    val c=engineChoice(game)
    return if(engines(game).any{it.first==c}) c else if(game.internal) "internal" else "auto"
}
/** Paquete del emulador externo que abrirá el juego, o null si corre en el motor integrado. */
internal fun Context.engineApp(game:Game):String?{
    if(engineFor(game)=="internal")return null
    val pick=engineChoice(game).takeIf{it!="auto"}
    return resolveProfile(game.system,pick ?: choice(game.system),detect(game.system),hasEmulatorDisplay())?.id
}
internal fun Context.runsInternally(game:Game)=engineFor(game)=="internal"
internal fun Context.engineLabel(game:Game):String=engines(game).firstOrNull{it.first==engineFor(game)}?.second
    ?: if(game.internal) coreName(game.system)+" · Integrado" else routeLabel(game.system)

internal fun Context.setChoice(system:String,id:String){prefs().edit{putString(system,id)}}

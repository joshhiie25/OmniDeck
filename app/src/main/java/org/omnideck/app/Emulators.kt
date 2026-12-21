package org.omnideck.app

import android.content.*
import android.content.pm.PackageManager
import androidx.core.net.toUri
import androidx.core.content.edit
data class Emulator(val id:String,val name:String,val activity:String)
private const val ds="me.magnum.melonds.ui.emulator.EmulatorActivity"
private const val eden="org.yuzu.yuzu_emu.activities.EmulationActivity"
private const val n64="paulscode.android.mupen64plusae.SplashActivity"
private fun ex(id:String,name:String)=listOf(Emulator("com.explusalpha."+id,name,"com.imagine.BaseActivity"))
val profiles=linkedMapOf(
    "NDS" to listOf(Emulator("me.magnum.melondualds","WatermelonDS",ds),Emulator("me.magnum.melonds","melonDS",ds)),
    "GBA" to ex("GbaEmu","GBA.emu"),
    "N64" to listOf(Emulator("org.mupen64plusae.v3.alpha","Mupen64Plus AE",n64),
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
    "WIIU" to listOf(Emulator("info.cemu.cemu","Cemu","info.cemu.cemu.emulation.EmulationActivity")),
    "ARC" to listOf(Emulator("com.seleuco.mame4d2024","MAME4droid","com.seleuco.mame4droid.MAME4droid")),
    "NES" to ex("NesEmu","NES.emu"), "SNES" to (ex("Snes9xPlus","Snes9x EX+")+ex("Snes9x","Snes9x EX")), "MD" to ex("MdEmu","MD.emu")
)
fun sourceFor(system:String)=when(system){
    "NDS" -> "https://github.com/rafaelvcaetano/melonDS-android/releases/latest"
    "N64" -> "https://f-droid.org/packages/org.mupen64plusae.v3.alpha/"
    else -> "https://github.com/Rakashazi/emu-ex-plus-alpha/releases/tag/Pre-release"
}
fun resolveProfile(system:String,choice:String,available:Set<String>)=
    profiles[system]?.firstOrNull { it.id in available && (choice=="auto" || choice==it.id) }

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
    return if(choice=="ask") "Elegir aplicación" else resolveProfile(system,choice,detect(system))?.name ?: "Configurar emulador"
}
fun Context.openExternal(game:Game):Boolean {
    val uri=game.location.toUri()
    if(uri.scheme!="content") return false
    val pick=engineChoice(game).takeIf{it!="auto" && it!="internal"}
    val choice=pick ?: choice(game.system)
    val app=resolveProfile(game.system,choice,detect(game.system))
    val read=Intent.FLAG_GRANT_READ_URI_PERMISSION
    val intent=when {
        choice=="ask" -> Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/octet-stream").addFlags(read),"Abrir con")
        app==null -> return false
        else -> Intent(Intent.ACTION_VIEW,uri).setClassName(app.id,app.activity).addFlags(read).apply {
            if(game.system=="PS2"){action=Intent.ACTION_MAIN;putExtra("bootPath",uri.toString())}
            if(game.system=="NSW") setDataAndType(uri,"application/octet-stream")
            if(game.system=="ARC") setDataAndType(uri,if(game.location.lowercase().endsWith(".7z")) "application/x-7z-compressed" else "application/zip")
            if(game.system=="NDS"){
                action=app.id+".LAUNCH_ROM"
                putExtra("uri",uri.toString())
            }
        }
    }
    return try { startActivity(intent); true } catch(_:RuntimeException){false}
}

/** Avisos de primer uso: se muestran en Ver detalles, nunca antes de jugar. */
internal val setupNotes=mapOf(
    "NDS" to "Nintendo DS: el emulador debe tener autorizada la carpeta de ROMs en sus propios ajustes.",
    "N64" to "Nintendo 64: Mupen64Plus AE pide su propio permiso de almacenamiento la primera vez.",
    "NSW" to "Switch: Eden necesita sus propias claves y firmware, que debes aportar tú. OmniDeck no los incluye ni los descarga.",
    "ARC" to "Arcade: cada ROM debe ser del set que espera la versión de MAME del emulador (y los juegos de Neo Geo necesitan su BIOS en el mismo ZIP o carpeta). Configura la carpeta de ROMs en MAME4droid.",
    "WIIU" to "Wii U: Cemu se configura por su cuenta (claves y ajustes gráficos). OmniDeck solo le pasa el juego.")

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
    return resolveProfile(game.system,pick ?: choice(game.system),detect(game.system))?.id
}
internal fun Context.runsInternally(game:Game)=engineFor(game)=="internal"
internal fun Context.engineLabel(game:Game):String=engines(game).firstOrNull{it.first==engineFor(game)}?.second
    ?: if(game.internal) coreName(game.system)+" · Integrado" else routeLabel(game.system)

internal fun Context.setChoice(system:String,id:String){prefs().edit{putString(system,id)}}

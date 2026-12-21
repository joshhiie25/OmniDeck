package org.omnideck.app

import android.content.Context
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** Cómo se ajusta la imagen del juego a la pantalla. */
enum class ScaleMode(val label:String,val hint:String) {
    Original("Proporción original","Mantiene la forma de la imagen y rellena con bandas."),
    Stretch("Pantalla completa","Estira la imagen hasta ocupar toda la pantalla."),
    Integer("Píxeles enteros","Amplía en múltiplos exactos para bordes nítidos; deja más bandas.")
}

/** Ajustes propios de un juego. [palette] y [sound] valen null cuando se usa el valor general de Ajustes. */
data class GameProfile(val scale:ScaleMode=ScaleMode.Original,val smooth:Boolean=false,val palette:Int?=null,val sound:Boolean?=null) {
    val isDefault get()=this==GameProfile()
    fun encode()="${scale.name},${if(smooth)1 else 0},${palette ?: -1},${when(sound){null->-1;true->1;false->0}}"
    companion object {
        /** Lee un perfil guardado; cualquier dato dañado o desconocido devuelve el perfil por defecto. */
        fun decode(text:String?):GameProfile {
            val p=text?.split(',') ?: return GameProfile()
            if(p.size!=4)return GameProfile()
            val scale=ScaleMode.entries.firstOrNull{it.name==p[0]} ?: return GameProfile()
            val pal=p[2].toIntOrNull()?.takeIf{it in 0..2}
            return GameProfile(scale,p[1]=="1",pal,when(p[3]){"1"->true;"0"->false;else->null})
        }
    }
}

private fun Context.profiles()=getSharedPreferences("profiles",Context.MODE_PRIVATE)
internal fun Context.coreProfile(system:String)=profiles().getString("core:$system",null)?.let(GameProfile::decode)
    ?: integratedCatalogProfile(system) ?: GameProfile()
fun Context.profile(id:String,system:String=""):GameProfile {
    val saved=profiles().getString(id,null)
    return if(saved==null)coreProfile(system) else GameProfile.decode(saved)
}
fun Context.setProfile(id:String,profile:GameProfile,inherit:Boolean=true){
    profiles().edit{ if(profile.isDefault && inherit)remove(id) else putString(id,profile.encode()) }
}

/** Tamaño de la imagen en una vista de [vw]×[vh] para un fotograma de [fw]×[fh] con proporción [ratio]. */
internal fun destSize(vw:Int,vh:Int,fh:Int,ratio:Float,mode:ScaleMode):Pair<Int,Int> = when(mode){
    ScaleMode.Stretch -> vw to vh
    ScaleMode.Integer -> {
        val k=minOf(vw/(fh*ratio),vh.toFloat()/fh).toInt()
        if(k>=1) (fh*k*ratio).toInt() to fh*k else destSize(vw,vh,fh,ratio,ScaleMode.Original)
    }
    ScaleMode.Original -> minOf(vw.toFloat(),vh*ratio).toInt() to minOf(vh.toFloat(),vw/ratio).toInt()
}

private val paletteNames=listOf("Clásica","Blanco y negro","Otoño")

/** Diálogo con el perfil de un juego. Cada cambio se guarda al momento. */
@androidx.compose.runtime.Composable fun ProfileDialog(context:Context,g:Game,onEngineChanged:()->Unit={},onClose:()->Unit){
    var p by androidx.compose.runtime.remember{androidx.compose.runtime.mutableStateOf(context.profile(g.id,g.system))}
    var engine by androidx.compose.runtime.remember(g.id){androidx.compose.runtime.mutableStateOf(context.engineChoice(g))}
    fun update(n:GameProfile){ p=n; context.setProfile(g.id,n,inherit=false) }
    androidx.compose.material3.AlertDialog(onDismissRequest=onClose,containerColor=Panel,
        title={androidx.compose.material3.Text("Ajustes del juego")},
        text={androidx.compose.foundation.layout.Column(
            Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),verticalArrangement=androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)){
            Label("MOTOR")
            Option(Ic.AutoAwesome,"Automático","Usar el motor predeterminado",engine=="auto"){
                context.setEngine(g,"auto");engine="auto";onEngineChanged()
            }
            for((id,name) in context.engines(g)){
                Option(Ic.SportsEsports,name,"Motor para este juego",engine==id){
                    context.setEngine(g,id);engine=id;onEngineChanged()
                }
            }
            if(context.runsInternally(g)){
                CoreOptions(g.system,p,::update)
                Label("PERFIL")
                Option(Ic.Sync,"Usar ajustes del emulador","Restaura el perfil general de este núcleo."){
                    context.setProfile(g.id,GameProfile())
                    p=context.coreProfile(g.system)
                }
                if(biosCatalog.any{it.system==g.system && it.internal}){
                    Label("BIOS")
                    BiosSection(g.system)
                }
            }
            val external=profiles[g.system].orEmpty().mapNotNull{emulator->
                context.packageManager.getLaunchIntentForPackage(emulator.id)?.let{emulator to it}
            }
            if(external.isNotEmpty()){
                Label("EMULADORES EXTERNOS")
                for((emulator,intent) in external){
                    Option(Ic.Settings,emulator.name,"Abrir la aplicación para configurar sus opciones"){
                        runCatching{context.startActivity(intent)}.onFailure{
                            deckNotice("No se pudo abrir "+emulator.name)
                        }
                    }
                }
            }else if(!context.runsInternally(g)){
                Text("Instala un emulador compatible desde Ajustes de emulación.",color=Muted)
            }
        }},confirmButton={androidx.compose.material3.TextButton(onClick=onClose){androidx.compose.material3.Text("Cerrar")}})
}

@androidx.compose.runtime.Composable internal fun CoreOptions(system:String,p:GameProfile,update:(GameProfile)->Unit){
    Label("PANTALLA")
    Option(Ic.Tune,"Escala · "+p.scale.label,p.scale.hint){
        update(p.copy(scale=ScaleMode.entries[(p.scale.ordinal+1)%ScaleMode.entries.size]))
    }
    Option(Ic.Palette,"Suavizado de imagen","Suaviza los bordes al ampliar.",p.smooth){update(p.copy(smooth=!p.smooth))}
    if(system=="GB" || system=="GBC")Option(Ic.Palette,"Paleta · "+(p.palette?.let{paletteNames[it]} ?: "Clásica"),""){
        update(p.copy(palette=((p.palette ?: 0)+1)%paletteNames.size))
    }
    Label("AUDIO")
    Option(Icons.AutoMirrored.Rounded.VolumeUp,"Sonido",when(p.sound){
        null->"Predeterminado"
        true->"Activado"
        false->"Silenciado"
    }){update(p.copy(sound=when(p.sound){null->true;true->false;false->null}))}
}

@androidx.compose.runtime.Composable internal fun CoreSettings(context:Context,system:String){
    var profile by androidx.compose.runtime.remember(system){androidx.compose.runtime.mutableStateOf(context.coreProfile(system))}
    CoreOptions(system,profile){
        profile=it
        context.setProfile("core:$system",it)
    }
    if(!profile.isDefault)Option(Ic.Refresh,"Restablecer este emulador",""){
        profile=GameProfile()
        context.setProfile("core:$system",profile)
    }
}

/** Idiomas declarados en etiquetas del juego; la región no garantiza un idioma. */
internal fun gameLanguages(vararg titles:String?):String {
    val labels=mapOf("en" to "Inglés","es" to "Español","fr" to "Francés","de" to "Alemán",
        "it" to "Italiano","ja" to "Japonés","pt" to "Portugués","nl" to "Neerlandés",
        "ru" to "Ruso","ko" to "Coreano","zh" to "Chino","sv" to "Sueco","fi" to "Finés",
        "da" to "Danés","no" to "Noruego","pl" to "Polaco")
    val named=mapOf("español" to "Español","spanish" to "Español","english" to "Inglés",
        "japanese" to "Japonés","french" to "Francés","german" to "Alemán","italian" to "Italiano")
    val languages=titles.filterNotNull().flatMap{title->
        val groups=Regex("""[\(\[]([^\)\]]+)[\)\]]""").findAll(title).flatMap{group->
            val codes=group.groupValues[1].lowercase().split(',').map{it.trim()}
            if(codes.all{it in labels})codes.mapNotNull(labels::get).asSequence() else emptySequence()
        }.toList()
        groups+title.lowercase().split(Regex("""[^\p{L}]+""")).mapNotNull(named::get)
    }.distinct()
    return languages.joinToString(", ").ifBlank{"No identificado"}
}

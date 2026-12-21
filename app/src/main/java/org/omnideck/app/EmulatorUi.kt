package org.omnideck.app

import androidx.compose.ui.draw.clip
import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.platform.LocalContext
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import androidx.core.net.toUri
import androidx.lifecycle.*

private val green=Color(0xff72ebba)
private val tileShape=RoundedCornerShape(16.dp)
private fun hue(s:String)=when(s){
    "NDS"->Color(0xff63dcff)
    "GBA","SNES"->Color(0xffbd9aff)
    "N64","NES"->Color(0xffff907d)
    "GB"->Color(0xffadf18c)
    "PCE","NGC","WSC"->Color(0xffffcb75)
    "MD","WS","PS1"->Color(0xff76aaff)
    else->Color(0xffeb9ecb)
}

private val consoleIcons = mapOf(
    "GB" to R.drawable.console_gb,
    "GBC" to R.drawable.console_gbc,
    "GBA" to R.drawable.console_gba,
    "NDS" to R.drawable.console_nds,
    "N64" to R.drawable.console_n64,
    "NES" to R.drawable.console_nes,
    "SNES" to R.drawable.console_snes,
    "MD" to R.drawable.console_md,
    "PCE" to R.drawable.console_pce,
    "LNX" to R.drawable.console_lnx,
    "NGP" to R.drawable.console_ngp,
    "NGC" to R.drawable.console_ngc,
    "WS" to R.drawable.console_ws,
    "WSC" to R.drawable.console_wsc
)

@Composable internal fun ConsoleArt(s:String,side:Int=50){
    val icon=consoleIcons[s]
    Box(Modifier.size(side.dp).background(hue(s).copy(.11f),RoundedCornerShape(13.dp)).padding(4.dp),
        contentAlignment=Alignment.Center){
        if(icon!=null)Image(androidx.compose.ui.res.painterResource(icon),null,Modifier.fillMaxSize())
        else Icon(Ic.SportsEsports,null,tint=hue(s))
    }
}

internal data class SystemCard(val id:String,val games:Int,val active:String?,val pending:String?,val ask:Boolean,val downloads:Int){
    val missing get()=active==null && !ask
}
internal fun systemCards(counts:Map<String,Int>,found:Map<String,Set<String>>,abis:List<String>,choice:(String)->String):List<SystemCard>{
    val rows=profiles.map{(s,apps)->
        val installed=found[s].orEmpty()
        val mode=choice(s)
        val active=resolveProfile(s,mode,installed)?.name
        SystemCard(s,counts[s] ?: 0,active,apps.firstOrNull{it.id==mode && it.id !in installed}?.name,
            mode=="ask",apps.count{it.id !in installed && downloadable(it.id) && compatible(it.id,abis)})
    }+SystemCard("GB",(counts["GB"] ?: 0)+(counts["GBC"] ?: 0),"Gearboy",null,false,0)
    return rows.sortedBy{when{it.games>0->0;it.active!=null->1;else->2}}
}

@Composable internal fun SystemBrowser(counts:Map<String,Int>,found:Map<String,Set<String>>,revision:Int,open:(String)->Unit){
    val ctx=LocalActivity.current ?: return
    val cards=remember(counts,found,revision){systemCards(counts,found,Build.SUPPORTED_ABIS.toList()){ctx.choice(it)}}
    var filter by rememberSaveable{mutableIntStateOf(if(counts.values.any{it>0})1 else 0)}
    val sets=listOf(cards,cards.filter{it.games>0},cards.filter{it.missing && (it.games>0 || it.pending!=null)})
    val shown=sets[filter]
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)){
        listOf("Todas","Con juegos","Pendientes").forEachIndexed{i,text->
            val on=filter==i
            Row(Modifier.background(if(on)Cyan else Glass,CircleShape).action(CircleShape){filter=i}.padding(horizontal=13.dp,vertical=9.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                Text(text,color=if(on)Ink else Ice,fontWeight=FontWeight.SemiBold,fontSize=13.sp)
                Text(sets[i].size.toString(),color=if(on)Ink else if(i==2 && sets[i].isNotEmpty())Gold else Muted,fontWeight=FontWeight.Bold,fontSize=12.sp)
            }
        }
    }
    if(shown.isEmpty())Text(if(filter==1)"Escanea tu carpeta para ver aquí las consolas de tus juegos." else "No hay emuladores pendientes en tu biblioteca.",color=Muted)
    Crossfade(shown,label="Filtro de consolas") { visible->
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val n=if(maxWidth>=528.dp)2 else 1
        Column(verticalArrangement=Arrangement.spacedBy(9.dp)){
            for((brand,entries) in visible.groupBy { family(it.id) }){
                Label(brand.uppercase())
                for(pair in entries.chunked(n))Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                for(card in pair)key(card.id){
                    val s=card.id
                    val col=hue(s)
                    val state=when{
                        s=="GB"->"Gearboy integrado"
                        card.ask->"Elegir al abrir"
                        card.pending!=null->card.pending+" · Pendiente"
                        card.active!=null->card.active
                        card.downloads==1->"1 descarga disponible"
                        card.downloads>1->card.downloads.toString()+" descargas disponibles"
                        else->"Elegir aplicación"
                    }
                    Row(Modifier.weight(1f).background(Brush.horizontalGradient(listOf(col.copy(.115f),Glass)),tileShape)
                        .border(1.dp,col.copy(.17f),tileShape).action(tileShape){open(s)}.padding(12.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)){
                        ConsoleArt(s,46)
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                            Text(if(s=="GB")"Game Boy / Color" else systems.getValue(s),color=Ice,fontSize=15.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                                val tone=when{card.active!=null->green;card.missing && card.games>0->Gold;else->Muted}
                                Icon(if(card.active!=null)Ic.CheckCircle else if(card.ask)Ic.Tune else Ic.CloudDownload,null,Modifier.size(14.dp),tint=tone)
                                Text(state,color=tone,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                        if(card.games>0)Text(card.games.toString(),Modifier.background(col.copy(.15f),CircleShape).padding(horizontal=8.dp,vertical=4.dp),color=col,fontSize=12.sp,fontWeight=FontWeight.Bold)
                        else Icon(Ic.ChevronRight,null,Modifier.size(18.dp),tint=Muted)
                    }
                }
                if(pair.size<n)Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    }
}

private fun family(system:String)=when(system){
    "GB","GBA","NDS","N64","NES","SNES","NSW","WIIU"->"Nintendo"
    "ARC"->"Arcade"
    "MD"->"SEGA"
    "PS1"->"Sony"
    "LNX"->"Atari"
    "PCE"->"NEC"
    "NGP","NGC"->"SNK"
    "WS","WSC"->"Bandai"
    else->"Otros"
}

@Composable private fun AppMark(emulator:Emulator,system:String){
    val pm=LocalContext.current.packageManager
    val icon=remember(pm,emulator.id){runCatching{pm.getApplicationIcon(emulator.id)}.getOrNull()}
    val supplied=when(emulator.id){
        "com.explusalpha.GbaEmu"->R.drawable.emu_gba
        "org.mupen64plusae.v3.alpha"->R.drawable.emu_n64
        "com.explusalpha.Snes9x"->R.drawable.emu_snes
        "com.explusalpha.LynxEmu"->R.drawable.emu_lynx
        "com.explusalpha.NgpEmu"->R.drawable.emu_ngp
        "com.PceEmu"->R.drawable.emu_pce
        "com.explusalpha.SwanEmu"->R.drawable.emu_swan
        "me.magnum.melonds"->R.drawable.emu_melon
        "me.magnum.melondualds"->R.drawable.emu_water
        "com.explusalpha.NesEmu"->R.drawable.emu_nes
        "com.explusalpha.Snes9xPlus"->R.drawable.emu_snesplus
        "com.explusalpha.MdEmu"->R.drawable.emu_md
        else->null
    }
    val image=icon ?: supplied
    if(image==null)ConsoleArt(system,36) else
        coil.compose.AsyncImage(image,null,Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)))
}

@Composable private fun Choice(title:String,sub:String,on:Boolean,mark:(@Composable ()->Unit)?=null,click:()->Unit){
    val tint by animateColorAsState(if(on)Cyan.copy(.11f) else Glass,label="Selección")
    Row(Modifier.fillMaxWidth().background(tint,tileShape)
        .border(1.dp,if(on)Cyan.copy(.65f) else Stroke,tileShape).action(tileShape,click).padding(12.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        Icon(if(on)Ic.RadioButtonChecked else Ic.RadioButtonUnchecked,null,Modifier.size(20.dp),tint=if(on)Cyan else Muted)
        mark?.invoke()
        Column(Modifier.weight(1f)){
            Text(title,color=if(on)Cyan else Ice,fontWeight=FontWeight.Bold,fontSize=15.sp)
            Text(sub,color=Muted,fontSize=12.sp,lineHeight=16.sp)
        }
    }
}

@Composable internal fun DownloadAction(icon:ImageVector,label:String,primary:Boolean=true,click:()->Unit){
    Row(Modifier.fillMaxWidth().height(42.dp).background(if(primary)Cyan else Glass,RoundedCornerShape(12.dp))
        .action(RoundedCornerShape(12.dp),click),horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterHorizontally),
        verticalAlignment=Alignment.CenterVertically){
        Icon(icon,null,Modifier.size(18.dp),tint=if(primary)Ink else Ice)
        Text(label,color=if(primary)Ink else Ice,fontWeight=FontWeight.Bold,fontSize=14.sp)
    }
}

@Composable fun EmulatorDialog(initial:String?,close:()->Unit){
    val host=LocalActivity.current as? MainActivity ?: return
    var system by rememberSaveable { mutableStateOf(initial) }
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(host){
        val listener=LifecycleEventObserver { _, event -> if(event==Lifecycle.Event.ON_RESUME) revision++ }
        host.lifecycle.addObserver(listener)
        onDispose { host.lifecycle.removeObserver(listener) }
    }
    val s=system
    val nested=initial==null && s!=null
    val back:()->Unit={if(nested)system=null else close()}
    Dialog(onDismissRequest=back,properties=DialogProperties(usePlatformDefaultWidth=false)){
        BoxWithConstraints(Modifier.fillMaxWidth(.94f).fillMaxHeight(.92f),contentAlignment=Alignment.Center){
            val wide=maxWidth>=592.dp
            val panel=RoundedCornerShape(24.dp)
            Column(Modifier.widthIn(max=850.dp).fillMaxWidth().fillMaxHeight().clip(panel)
                .background(Brush.linearGradient(listOf(Panel,Rail,Surface)))
                .border(1.dp,Stroke,panel).padding(horizontal=if(wide)20.dp else 14.dp,vertical=14.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)){
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    if(nested)DeckBackButton(onClick=back)
                    if(s!=null)ConsoleArt(s,46)
                    Column(Modifier.weight(1f)){
                        Text(if(s==null)"EMULADORES" else "CONFIGURACIÓN",color=if(s==null)Cyan else hue(s),fontSize=10.sp,letterSpacing=1.6.sp,fontWeight=FontWeight.Bold)
                        Text(when(s){null->"Consolas";"GB"->"Game Boy / Color";else->systems.getValue(s)},color=Ice,fontSize=21.sp,fontWeight=FontWeight.Bold)
                    }
                    Tool(Ic.Close,"Cerrar",onClick=close)
                }
                HorizontalDivider(color=Stroke)
                DownloadBanner()
                key(s){
                    when(s){
                        null->{
                            val apps=remember(revision){profiles.keys.associateWith{host.detect(it)}}
                            val games by (androidx.lifecycle.viewmodel.compose.viewModel<LibraryModel>(viewModelStoreOwner=host)).games.collectAsState()
                            val totals=remember(games){games.filter{it.demo<0}.groupingBy{it.system}.eachCount()}
                            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
                                SystemBrowser(totals,apps,revision){system=it}
                            }
                        }
                        "GB"->Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
                            Choice("Gearboy","Integrado · Game Boy y Game Boy Color",true,click={})
                            Text("Abre archivos .gb y .gbc sin comprimir. Puedes ajustar el sonido y la paleta desde Ajustes → Emulación.",color=Muted)
                            DownloadAction(Ic.Check,"Listo",click=back)
                        }
                        else->{
                            val found=remember(revision){host.detect(s)}
                            val selected=remember(revision){host.choice(s)}
                            fun choose(id:String){host.setChoice(s,id);revision++}
                            val auto=resolveProfile(s,"auto",found)
                            val list=profiles.getValue(s)
                            val options=list.filter{it.id !in found && downloadable(it.id)}
                            val pending=list.firstOrNull{it.id==selected && it.id !in found}
                            @Composable fun Left(){
                                Label("ABRIR JUEGOS CON")
                                Choice("Automático",auto?.name ?: "Usar la primera app compatible",selected=="auto"){choose("auto")}
                                for(e in list.filter{it.id in found})Choice(e.name,if(e==auto)"Instalado · Recomendado" else "Instalado",selected==e.id,{AppMark(e,s)}){choose(e.id)}
                                Choice("Preguntar siempre","Mostrar el selector de Android",selected=="ask"){choose("ask")}
                                if(pending!=null)Text(pending.name+" será el predeterminado al instalarlo.",color=Gold,fontSize=13.sp)
                                if(s=="NDS" && auto!=null){
                                    val app=resolveProfile(s,selected,found) ?: auto
                                    DownloadAction(Ic.FolderOpen,"Abrir "+app.name,false){
                                        val intent=host.packageManager.getLaunchIntentForPackage(app.id)
                                        if(intent==null || runCatching{host.startActivity(intent)}.isFailure)
                                            deckNotice("Abre la app desde Android.")
                                    }
                                    Text("Escanea la misma carpeta de juegos dentro del emulador.",color=Muted,fontSize=13.sp,lineHeight=17.sp)
                                }
                            }
                            @Composable fun Right(){
                                Label("DESCARGAS")
                                if(options.isEmpty())Text("Ya tienes instaladas todas las opciones disponibles.",color=green)
                                for(e in options)key(e.id){
                                    Column(Modifier.fillMaxWidth().background(Glass,tileShape).border(1.dp,Stroke,tileShape).padding(13.dp),
                                        verticalArrangement=Arrangement.spacedBy(9.dp)){
                                        val url=if(e.id=="me.magnum.melondualds")"https://github.com/SapphireRhodonite/WatermelonDS/releases/latest" else sourceFor(s)
                                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                                            AppMark(e,s)
                                            Column(Modifier.weight(1f)){
                                                Text(e.name,fontWeight=FontWeight.Bold,color=Ice,fontSize=17.sp)
                                                Text((if(e==list.first() && auto==null)"Recomendado · " else "")+when(s){"N64"->"F-Droid · 3.0.246 beta";"NDS"->"GitHub · Última versión";else->"GitHub · Versión preliminar"},color=Muted,fontSize=12.sp)
                                            }
                                            Tool(Ic.OpenInBrowser,"Ver origen de "+e.name,size=38){
                                                if(runCatching{host.startActivity(Intent(Intent.ACTION_VIEW,url.toUri()))}.isFailure)
                                                    deckNotice("No se pudo abrir el navegador.")
                                            }
                                        }
                                        if(!compatible(e.id,Build.SUPPORTED_ABIS.toList()))Text("Requiere ARM de 32 bits",color=Gold)
                                        else{
                                            DownloadOption(s,e.name,e.id)
                                            val checked=selected==e.id
                                            Row(Modifier.fillMaxWidth().action(RoundedCornerShape(8.dp)){choose(if(checked)"auto" else e.id)}.padding(vertical=7.dp),
                                                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                                                Icon(if(checked)Ic.CheckBox else Ic.CheckBoxOutlineBlank,null,Modifier.size(19.dp),tint=if(checked)Cyan else Muted)
                                                Text("Usar por defecto al instalar",color=if(checked)Cyan else Ice,fontSize=13.sp)
                                            }
                                        }
                                    }
                                }
                                if(options.isNotEmpty())Text("Puedes continuar navegando durante la descarga. Android confirmará la instalación.",color=Muted,fontSize=13.sp,lineHeight=17.sp)
                            }
                            if(wide)Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){Left()}
                                VerticalDivider(color=Stroke)
                                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){Right()}
                            }else Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){Left();Right()}
                        }
                    }
                }
            }
        }
    }
}



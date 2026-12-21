package org.omnideck.app

import androidx.compose.ui.draw.clip
import android.content.Intent
import androidx.compose.animation.*
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import androidx.core.net.toUri
import androidx.lifecycle.*
import kotlinx.coroutines.launch

private val tileShape=RoundedCornerShape(18.dp)

@Composable private fun EmulatorIcon(icon:ImageVector,side:Int){
    Box(Modifier.size(side.dp).background(Cyan.copy(.14f),CircleShape),contentAlignment=Alignment.Center){
        Icon(icon,null,Modifier.size((side/2).dp),tint=Cyan)
    }
}

@Composable internal fun ConsoleArt(s:String,side:Int=50){
    val icon=when(s){
        "GB","GBC","GBA","PSP","VITA","GG","LNX","NGP","NGC","WS","WSC"->Ic.Smartphone
        "NDS","3DS"->Ic.TabletAndroid
        else->Ic.SportsEsports
    }
    EmulatorIcon(icon,side)
}

internal data class SystemCard(val id:String,val games:Int,val active:String?,val pending:String?,val ask:Boolean,val downloads:Int){
    val missing get()=active==null && !ask
}
internal fun systemCards(counts:Map<String,Int>,found:Map<String,Set<String>>,abis:List<String>,dual:Boolean=true,
    choice:(String)->String):List<SystemCard>{
    val rows=profiles.filterKeys{it!="GBC"}.map{(s,apps)->
        val installed=found[s].orEmpty()
        val mode=choice(s)
        val active=resolveProfile(s,mode,installed,dual)?.name ?: "Gearboy".takeIf{s=="GB"}
        val count=(counts[s] ?: 0)+if(s=="GB")counts["GBC"] ?: 0 else 0
        SystemCard(s,count,active,apps.firstOrNull{it.id==mode && it.id !in installed}?.name,
            mode=="ask",apps.count{it.id !in installed && downloadable(it.id) && compatible(it.id,abis)})
    }
    return rows.sortedBy{when{it.games>0->0;it.active!=null->1;else->2}}
}

@Composable internal fun SystemBrowser(
    counts:Map<String,Int>,found:Map<String,Set<String>>,revision:Int,
    management:Boolean=false,open:(String)->Unit
){
    val ctx=LocalActivity.current ?: return
    val dual=ctx.hasEmulatorDisplay()
    val cards=remember(counts,found,revision,dual){systemCards(counts,found,Build.SUPPORTED_ABIS.toList(),dual){ctx.choice(it)}}
    var filter by rememberSaveable{mutableIntStateOf(if(counts.values.any{it>0})1 else 0)}
    var query by rememberSaveable{mutableStateOf("")}
    val sets=listOf(cards,cards.filter{it.games>0},cards.filter{it.missing && (it.games>0 || it.pending!=null)})
    val term=query.trim().normalized()
    val shown=if(term.isEmpty())sets[filter] else cards.filter{
        term in systems.getValue(it.id).normalized() || term in it.id.lowercase() ||
            term in it.active.orEmpty().normalized() ||
            profiles[it.id].orEmpty().any{app->term in app.name.normalized()}
    }
    if(management){
        OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),placeholder={Text("Buscar consola o emulador")},
            leadingIcon={Icon(Ic.Search,null)},trailingIcon={
                if(query.isNotEmpty())IconButton(onClick={query=""}){Icon(Ic.Close,"Borrar búsqueda")}
            },singleLine=true,shape=tileShape,
            colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=Cyan,unfocusedBorderColor=Stroke,
                focusedTextColor=Ice,unfocusedTextColor=Ice,focusedLeadingIconColor=Cyan,unfocusedLeadingIconColor=Muted,
                focusedPlaceholderColor=Muted,unfocusedPlaceholderColor=Muted,focusedTrailingIconColor=Cyan,
                unfocusedTrailingIconColor=Muted,cursorColor=Cyan))
    }
    if(term.isEmpty()){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)){
        listOf("Todas","Con juegos","Pendientes").forEachIndexed{i,text->
            val on=filter==i
            Row(Modifier.background(if(on)Cyan else Glass,CircleShape).action(CircleShape){filter=i}.padding(horizontal=13.dp,vertical=9.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                Text(text,color=if(on)Ink else Ice,fontWeight=FontWeight.SemiBold,fontSize=13.sp)
                Text(sets[i].size.toString(),color=if(on)Ink else Muted,fontWeight=FontWeight.Bold,fontSize=12.sp)
            }
        }
    }
    }
    if(shown.isEmpty())Text(when{
        term.isNotEmpty()->"No hay consolas ni emuladores que coincidan con la búsqueda."
        filter==1->"Escanea tu carpeta para ver aquí las consolas de tus juegos."
        else->"No hay emuladores pendientes en tu biblioteca."
    },color=Muted)
    Crossfade(shown,label="Filtro de consolas") { visible->
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val n=if(maxWidth>=528.dp)2 else 1
        Column(verticalArrangement=Arrangement.spacedBy(9.dp)){
            for((brand,entries) in visible.groupBy { family(it.id) }){
                Label(brand.uppercase())
                for(pair in entries.chunked(n))Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                for(card in pair)key(card.id){
                    val s=card.id
                    val state=when{
                        card.ask->"Elegir al abrir"
                        card.pending!=null->card.pending+" · Pendiente"
                        s in internalSystems && (card.active==null || s=="GB" && card.active=="Gearboy")->coreName(s)+" · Integrado"
                        card.active!=null->card.active
                        card.downloads==1->"1 descarga disponible"
                        card.downloads>1->card.downloads.toString()+" descargas disponibles"
                        else->"Elegir aplicación"
                    }
                    Row(Modifier.weight(1f).background(Glass,tileShape)
                        .border(1.dp,Stroke,tileShape).action(tileShape){open(s)}.padding(12.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)){
                        ConsoleArt(s,46)
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                            Text(if(s=="GB")"Game Boy / Color" else systems.getValue(s),color=Ice,fontSize=15.sp,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                                val ready=card.active!=null || s in internalSystems && card.pending==null && !card.ask
                                val tone=if(ready)Cyan else Muted
                                Icon(if(ready)Ic.CheckCircle else if(card.ask)Ic.Tune else Ic.CloudDownload,null,Modifier.size(14.dp),tint=tone)
                                Text(state,color=tone,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                        if(card.games>0)Text(card.games.toString(),Modifier.background(Cyan.copy(.14f),CircleShape).padding(horizontal=8.dp,vertical=4.dp),color=Cyan,fontSize=12.sp,fontWeight=FontWeight.Bold)
                        Icon(Ic.ChevronRight,null,Modifier.size(18.dp),tint=Muted)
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
    "GB","GBA","NDS","N64","NES","SNES","NSW","WIIU","GC","WII","3DS"->"Nintendo"
    "ARC"->"Arcade"
    "MD","DC","SAT","SMS","GG","NAOMI","SCD","32X"->"SEGA"
    "AW"->"Sammy"
    "PS1","PS2","PSP","VITA"->"PlayStation"
    "LNX","A26","A78"->"Atari"
    "MSX"->"MSX"
    "COL"->"Coleco"
    "PCE","PCECD"->"NEC"
    "NGP","NGC"->"SNK"
    "WS","WSC"->"Bandai"
    else->"Otros"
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
    val screens=rememberSaveableStateHolder()
    linkInstalls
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
                .background(Brush.verticalGradient(listOf(Surface,Panel)))
                .border(1.dp,Stroke,panel).padding(horizontal=if(wide)20.dp else 14.dp,vertical=14.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)){
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    if(nested)DeckBackButton(onClick=back)
                    if(s!=null)ConsoleArt(s,46)
                    Column(Modifier.weight(1f)){
                        Text(when(s){null->"Gestionar emuladores";"GB"->"Game Boy / Color";else->systems.getValue(s)},color=Ice,fontSize=23.sp,fontWeight=FontWeight.Bold)
                    }
                    Tool(Ic.Close,"Cerrar",onClick=close)
                }
                HorizontalDivider(color=Stroke)
                DownloadBanner()
                screens.SaveableStateProvider(s ?: "consoles"){
                    when(s){
                        null->{
                            val apps=remember(revision,linkInstalls){profiles.keys.associateWith{host.detect(it)}}
                            val games by (androidx.lifecycle.viewmodel.compose.viewModel<LibraryModel>(viewModelStoreOwner=host)).games.collectAsState()
                            val totals=remember(games){games.filter{it.demo<0}.groupingBy{it.system}.eachCount()}
                            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
                                SystemBrowser(totals,apps,revision,management=true){system=it}
                            }
                        }
                        else->{
                            val found=remember(revision,linkInstalls){host.detect(s)}
                            val selected=remember(revision){host.choice(s)}
                            fun choose(id:String){host.setChoice(s,id);revision++}
                            val dual=host.hasEmulatorDisplay()
                            val auto=resolveProfile(s,"auto",found,dual)
                            val list=profiles[s].orEmpty()
                            val options=list.filter{it.id !in found}
                            val pending=list.firstOrNull{it.id==selected && it.id !in found}
                            @Composable fun Left(){
                                if(s in internalSystems){
                                    Row(Modifier.fillMaxWidth().background(Glass,tileShape).border(1.dp,Stroke,tileShape).padding(14.dp),
                                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                        Icon(Ic.CheckCircle,null,tint=Cyan)
                                        Column{
                                            Text(coreName(s),color=Ice,fontWeight=FontWeight.Bold)
                                            Text("Motor integrado · Listo para jugar",color=Muted,fontSize=13.sp)
                                        }
                                    }
                                }
                                if(list.isEmpty())return
                                Label(if(s in internalSystems)"EMULADOR EXTERNO" else "ABRIR JUEGOS CON")
                                Choice("Automático",auto?.name ?: "Usar la primera app compatible instalada",selected=="auto"){choose("auto")}
                                for(e in list.filter{it.id in found})Choice(e.name,if(e==auto)"Instalado · Recomendado" else "Instalado",selected==e.id,{EmulatorIcon(Ic.Extension,36)}){choose(e.id)}
                                Choice("Preguntar siempre","Mostrar el selector de Android",selected=="ask"){choose("ask")}
                                if(pending!=null)Text(pending.name+" será el predeterminado al instalarlo.",color=Muted,fontSize=13.sp)
                                val active=resolveProfile(s,selected,found,dual)
                                val installed=list.filter{it.id in found}
                                if(dual && installed.isNotEmpty()){
                                    Label("SEGUNDA PANTALLA DURANTE EL JUEGO")
                                    for(e in installed)Option(Ic.Cast,e.name,
                                        if(host.usesGamePanel(e.id)) "Dos pantallas · Botón flotante" else "Una pantalla · Panel auxiliar",
                                        host.usesGamePanel(e.id)){
                                        host.setGamePanel(e.id,!host.usesGamePanel(e.id));revision++
                                    }
                                    if(installed.any{host.usesGamePanel(it.id)} && !android.provider.Settings.canDrawOverlays(host))
                                        Option(Ic.OpenInBrowser,"Habilitar botón flotante","Se muestra sobre el juego en la pantalla inferior."){
                                            host.openReturnPermission()
                                        }
                                }
                                for(app in installed.sortedBy{it!=active}){
                                    val packageUri="package:${app.id}".toUri()
                                    val scope=rememberCoroutineScope()
                                    var grantPending by remember(app.id){mutableStateOf(false)}
                                    var granting by remember(app.id){mutableStateOf(false)}
                                    var showProfiles by remember(app.id){mutableStateOf(false)}
                                    if(showProfiles)EmulatorProfilesDialog(host,app){showProfiles=false}
                                    Option(Ic.Tune,"Perfiles por gama · "+app.name,"Consultar permisos, carpetas y ajustes recomendados."){showProfiles=true}
                                    if(host.supportsPpssppLaunchProfile(app.id)){
                                        val enabled=host.usesPpssppLaunchProfile(app.id)
                                        Option(Ic.Tune,"Aplicar perfil al iniciar · "+app.name,
                                            if(enabled)"Usa la resolución del catálogo para esta sesión." else "Usa la resolución guardada en el emulador.",
                                            enabled){
                                            host.setPpssppLaunchProfile(app.id,!enabled)
                                            revision++
                                        }
                                    }
                                    if(app.id=="info.cemu.cemu")Text(
                                        "Para usar el GamePad en la segunda pantalla, instala una edición de Cemu con soporte de pantalla externa y actívala en Cemu.",
                                        color=Muted,fontSize=13.sp,lineHeight=17.sp)
                                    DownloadAction(Ic.FolderOpen,"Configurar carpetas · "+app.name,false){
                                        val intent=host.packageManager.getLaunchIntentForPackage(app.id)
                                        if(intent==null || runCatching{host.startActivity(intent)}.isFailure)
                                            deckNotice("Abre la app desde Android.")
                                    }
                                    val needsFiles=Build.VERSION.SDK_INT>=30 && app.id in setOf(azaharId,azaharPlayId)
                                    fun openPermissions(){
                                        val appSettings=Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,packageUri)
                                        val permissionSettings=if(needsFiles)Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,packageUri) else appSettings
                                        if(runCatching{host.startActivity(permissionSettings)}.isFailure &&
                                            runCatching{host.startActivity(appSettings)}.isFailure)
                                            deckNotice("Abre los permisos de "+app.name+" en Android.")
                                    }
                                    Option(Ic.Settings,if(needsFiles)"Acceso a archivos · "+app.name else "Permisos · "+app.name,
                                        if(granting)"Aplicando permiso…" else if(needsFiles)"Requerido por Azahar para completar su configuración." else "Abrir los permisos de la app en Android."){
                                        if(!granting){
                                            if(needsFiles && AdbAccess.linked(host))grantPending=true else openPermissions()
                                        }
                                    }
                                    if(grantPending)AlertDialog(
                                        onDismissRequest={grantPending=false},
                                        title={Text("Permitir acceso a archivos")},
                                        text={Text(app.name+" requiere acceso a todos los archivos compartidos para iniciar su configuración.")},
                                        dismissButton={TextButton(onClick={grantPending=false}){Text("Cancelar")}},
                                        confirmButton={TextButton(onClick={
                                            grantPending=false
                                            granting=true
                                            scope.launch {
                                                try{
                                                    val granted=AdbAccess.connect(host).isSuccess &&
                                                        AdbAccess.shell(grantStorageCommand(app.id,true)+" && echo OMNIDECK_GRANTED")
                                                            .getOrNull()?.lineSequence()?.any{it=="OMNIDECK_GRANTED"}==true
                                                    if(granted)deckNotice("Acceso concedido a "+app.name) else openPermissions()
                                                }finally{granting=false}
                                            }
                                        }){Text("Conceder")}}
                                    )
                                }
                                if(installed.isNotEmpty())setupNotes[s]?.let{Text(it,color=Muted,fontSize=13.sp,lineHeight=17.sp)}
                            }
                            @Composable fun Right(){
                                if(options.isEmpty())Text("Todos los emuladores de esta consola están instalados.",color=Muted)
                                for(e in options)key(e.id){
                                    Column(Modifier.fillMaxWidth().background(Glass,tileShape).border(1.dp,Stroke,tileShape).padding(13.dp),
                                        verticalArrangement=Arrangement.spacedBy(9.dp)){
                                        val url=emulatorSource(e.id)
                                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                                            EmulatorIcon(Ic.Extension,42)
                                            Column(Modifier.weight(1f)){
                                                Text(e.name,fontWeight=FontWeight.Bold,color=Ice,fontSize=17.sp)
                                                Text(if(downloadable(e.id))"APK del desarrollador" else "Instalación manual",color=Muted,fontSize=12.sp)
                                            }
                                            if(downloadable(e.id))Tool(Ic.OpenInNew,"Ver origen de "+e.name,size=38){openEmulatorSource(host,url)}
                                        }
                                        if(!compatible(e.id,Build.SUPPORTED_ABIS.toList()))Text("Incompatible con este dispositivo",color=Muted)
                                        else if(downloadable(e.id)){
                                            DownloadOption(s,e.name,e.id)
                                            val checked=selected==e.id
                                            Row(Modifier.fillMaxWidth().action(RoundedCornerShape(8.dp)){choose(if(checked)"auto" else e.id)}.padding(vertical=7.dp),
                                                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                                                Icon(if(checked)Ic.CheckBox else Ic.CheckBoxOutlineBlank,null,Modifier.size(19.dp),tint=if(checked)Cyan else Muted)
                                                Text("Usar por defecto al instalar",color=if(checked)Cyan else Ice,fontSize=13.sp)
                                            }
                                        }else DownloadAction(Ic.OpenInNew,"Abrir página de descarga",false){openEmulatorSource(host,url)}
                                    }
                                }
                            }
                            var downloads by rememberSaveable{mutableStateOf(found.isEmpty() && s !in internalSystems)}
                            if(list.isNotEmpty())Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                listOf("Motores","Descargas").forEachIndexed{index,title->
                                    val active=downloads==(index==1)
                                    Text(title,Modifier.weight(1f)
                                        .background(if(active)Cyan.copy(.13f) else Glass,tileShape)
                                        .border(1.dp,if(active)Cyan else Stroke,tileShape)
                                        .action(tileShape){downloads=index==1}.padding(12.dp),
                                        color=if(active)Cyan else Ice,fontWeight=FontWeight.SemiBold,
                                        textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                                }
                            }
                            key(downloads){
                                Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                                    verticalArrangement=Arrangement.spacedBy(10.dp)){
                                    if(downloads && list.isNotEmpty())Right() else Left()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openEmulatorSource(host:MainActivity,url:String){
    if(runCatching{host.startActivity(Intent(Intent.ACTION_VIEW,url.toUri()))}.isFailure)
        deckNotice("No se pudo abrir el navegador.")
}


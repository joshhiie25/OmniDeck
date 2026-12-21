package org.omnideck.app

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.launch

/** Emuladores instalados que OmniDeck conoce; los comandos solo aceptan estos identificadores. */
internal fun Context.installedEmulatorIds():List<Pair<String,String>> =
    profiles.keys.flatMap{system->profiles.getValue(system).filter{it.id in detect(system)}}.distinctBy{it.id}.map{it.id to it.name}

internal fun grantStorageCommand(id:String,allow:Boolean)="appops set $id MANAGE_EXTERNAL_STORAGE "+if(allow)"allow" else "default"

/** Abre la depuración inalámbrica, o la información del equipo si aún no hay opciones de desarrollador. */
private fun Context.openWirelessDebugging(){
    val tile=Intent("android.service.quicksettings.action.QS_TILE_PREFERENCES").setPackage("com.android.settings")
        .putExtra(Intent.EXTRA_COMPONENT_NAME,ComponentName("com.android.settings","com.android.settings.development.qstile.DevelopmentTiles\$WirelessDebugging"))
    val screens=listOf(tile,Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
    // En tarea aparte: así el icono de OmniDeck abre OmniDeck y no los ajustes que quedaron encima.
    screens.firstOrNull{runCatching{startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}.isSuccess}
}

/** Paso obligatorio hasta emparejar por primera vez; después no vuelve a salir. */
@Composable fun ConnectGate(){
    val ctx=LocalContext.current
    val pairingStatus by pairingMessage.collectAsState()
    fun start(){showPairNotification(ctx);ctx.openWirelessDebugging()}
    fun enabled(key:String)=Settings.Global.getInt(ctx.contentResolver,key,0)==1
    var developerEnabled by remember{mutableStateOf(enabled(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED))}
    var wirelessEnabled by remember{mutableStateOf(enabled("adb_wifi_enabled"))}
    val showDeveloper by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf(!developerEnabled)}
    val offset=if(showDeveloper)1 else 0
    var blocked by remember{mutableStateOf(false)}
    val notifications=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        if(granted)start() else{
            // A la segunda negativa Android ya no pregunta: se abren los ajustes de notificaciones.
            if(blocked)runCatching{ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,ctx.packageName))}
            blocked=true
        }
    }
    LifecycleResumeEffect(Unit){
        developerEnabled=enabled(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)
        wirelessEnabled=enabled("adb_wifi_enabled")
        // En Android 13+ están apagadas hasta que se piden; solo antes de eso el usuario las pudo apagar a mano.
        if(ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled())blocked=false
        else if(Build.VERSION.SDK_INT<33)blocked=true
        onPauseOrDispose{}
    }
    val heading:@Composable ()->Unit={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
            Icon(Ic.Devices,null,Modifier.size(32.dp),tint=Cyan)
            Text("Vincula OmniDeck",color=Ice,fontWeight=FontWeight.Black,fontSize=28.sp)
            Text("Activa la depuración inalámbrica para que OmniDeck pueda instalar los emuladores.",
                color=Muted,fontSize=14.sp,lineHeight=20.sp)
        }
    }
    val checklist:@Composable ()->Unit={
            val shape=RoundedCornerShape(20.dp)
            Column(Modifier.fillMaxWidth().background(Panel,shape).border(1.dp,Stroke,shape).padding(12.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(showDeveloper)PairingStep(1,Ic.Info,"Activa las opciones de desarrollador",
                    "En Información del dispositivo, toca Número de compilación 7 veces.",
                    developerEnabled){
                    runCatching{ctx.startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))}
                }
                PairingStep(1+offset,Ic.Wifi,"Activa Depuración inalámbrica",
                    "Abre la sección y activa el interruptor.",wirelessEnabled || pairingStatus.busy){
                    ctx.openWirelessDebugging()
                }
                PairingStep(2+offset,Ic.Pin,"Envía el código de vinculación",
                    "Abre «Vincular dispositivo con código». Sin cerrar el diálogo, desliza desde arriba y toca «Escribir código» en la notificación de OmniDeck.",
                    pairingStatus.codeReceived){
                    if(Build.VERSION.SDK_INT>=33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                        notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else start()
                }
                PairingStep(3+offset,Ic.Link,"Vincula OmniDeck",
                    if(pairingStatus.busy)pairingStatus.message else "OmniDeck continúa al establecer la conexión.",
                    pairingStatus.connected,pairingStatus.busy)
                if(!pairingStatus.busy && pairingStatus.message.isNotBlank())
                    Text(pairingStatus.message,color=Cyan,fontSize=13.sp)
                if(blocked)Text("Activa las notificaciones de OmniDeck para poder enviar el código.",color=Gold,fontSize=13.sp)
            }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.linearGradient(wallColors)).safeDrawingPadding()){
        val wide=maxWidth>=620.dp && maxWidth>maxHeight
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(if(wide) 20.dp else 16.dp),
            contentAlignment=Alignment.Center){
            if(wide)Row(Modifier.widthIn(max=980.dp).fillMaxWidth(),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(24.dp)){
                Box(Modifier.weight(.85f)){heading()}
                Box(Modifier.weight(1.65f)){checklist()}
            }else Column(Modifier.widthIn(max=600.dp).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(12.dp)){
                heading()
                checklist()
            }
        }
    }
}

@Composable private fun PairingStep(number:Int,icon:ImageVector,title:String,detail:String,
    complete:Boolean,busy:Boolean=false,action:(()->Unit)?=null){
    val shape=RoundedCornerShape(14.dp)
    val tint by animateColorAsState(if(complete)Color(0xff72e7a9) else Cyan,label="Estado")
    val fill by animateColorAsState(if(complete)Color(0xff174735) else Glass,label="Fondo")
    Row(Modifier.fillMaxWidth().background(fill,shape).border(1.dp,if(complete)tint else Stroke,shape)
        .then(if(action!=null && !complete)Modifier.clickable(onClick=action) else Modifier)
        .semantics{stateDescription=if(complete) "Completado" else if(busy) "En curso" else "Pendiente"}
        .padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(12.dp)){
        if(busy)CircularProgressIndicator(Modifier.size(24.dp),color=tint,strokeWidth=2.dp)
        else Icon(if(complete) Ic.CheckCircle else icon,null,Modifier.size(24.dp),tint=tint)
        Column(Modifier.weight(1f)){
            Text("$number. $title",color=if(complete)tint else Ice,fontWeight=FontWeight.Bold)
            if(!complete)Text(detail,color=Muted,fontSize=13.sp,lineHeight=17.sp)
        }
        if(action!=null && !complete)Icon(Ic.ChevronRight,null,tint=Cyan)
    }
}

@Composable fun AdvancedDialog(close:()->Unit){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var status by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var connected by remember{mutableStateOf(AdbAccess.connected)}
    var pending by remember{mutableStateOf<Pair<String,String>?>(null)} // título, comando
    val emulators=remember{ctx.installedEmulatorIds()}
    fun run(task:suspend ()->String){
        busy=true
        scope.launch{status=task();connected=AdbAccess.connected;busy=false}
    }
    fun connect()=run{AdbAccess.connect(ctx).fold({""},{it.message ?: "Sin conexión"})}
    LaunchedEffect(Unit){connect()}
    pending?.let{(title,command)->
        AlertDialog(onDismissRequest={pending=null},
            title={Text(title)},
            text={Text("OmniDeck ejecutará exactamente este comando con permisos de shell:\n\n$command\n\nSe puede revertir desde esta misma pantalla.")},
            confirmButton={TextButton(enabled=!busy,onClick={
                pending=null
                run{AdbAccess.shell(command).fold({if(it.isBlank())"Hecho" else it},{"Error: "+(it.message ?: "desconocido")})}
            }){Text("Ejecutar")}},
            dismissButton={TextButton(onClick={pending=null}){Text("Cancelar")}})
    }
    AlertDialog(onDismissRequest={close()},
        title={Text("Modo avanzado")},
        text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                if(connected){
                    Text("Conectado con permisos de shell.",fontSize=14.sp)
                    Text("Acceso a todos los archivos por emulador",fontSize=13.sp)
                    if(emulators.isEmpty())Text("No hay emuladores compatibles instalados.",fontSize=13.sp)
                    for((id,name) in emulators){
                        Row(horizontalArrangement=Arrangement.spacedBy(4.dp)){
                            TextButton(enabled=!busy,onClick={pending="Conceder a $name" to grantStorageCommand(id,true)}){Text("Conceder · $name")}
                            TextButton(enabled=!busy,onClick={pending="Revertir en $name" to grantStorageCommand(id,false)}){Text("Revertir")}
                        }
                    }
                }else if(!busy)TextButton(onClick={connect()}){Text("Reintentar conexión")}
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                if(status.isNotEmpty())Text(status,fontSize=13.sp)
            }
        },
        confirmButton={TextButton(onClick={close()}){Text("Cerrar")}})
}

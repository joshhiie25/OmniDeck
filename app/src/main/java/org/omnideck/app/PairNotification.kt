package org.omnideck.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val CHANNEL="emparejar_codigo"
private const val ID=21
private const val KEY="codigo"
internal data class PairStatus(val message:String="",val busy:Boolean=false,val codeReceived:Boolean=false,val connected:Boolean=false)
private val pairMessage=MutableStateFlow(PairStatus())
internal val pairingMessage=pairMessage.asStateFlow()

/** Notificación con campo de respuesta para escribir el código sin salir de la pantalla de vinculación de Android. */
fun showPairNotification(ctx:Context,message:String="Con el diálogo de Android abierto, toca «Escribir código». Envía el puerto y el código separados por un espacio.",withInput:Boolean=true,busy:Boolean=false,connected:Boolean=false){
    pairMessage.value=PairStatus(message,busy,codeReceived=busy || connected,connected=connected)
    val nm=ctx.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel(CHANNEL,"Emparejamiento",NotificationManager.IMPORTANCE_DEFAULT))
    val b=deckNotification(ctx,CHANNEL)
        .setContentTitle("Emparejar OmniDeck").setContentText(message)
        .setStyle(Notification.BigTextStyle().bigText(message)).setOnlyAlertOnce(true)
        .setVisibility(Notification.VISIBILITY_PRIVATE)
    if(busy)b.setProgress(0,0,true)
    if(withInput){
        val intent=PendingIntent.getBroadcast(ctx,0,Intent(ctx,PairReceiver::class.java).setPackage(ctx.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
        b.addAction(Notification.Action.Builder(null,"Escribir código",intent)
            .addRemoteInput(RemoteInput.Builder(KEY).setLabel("Puerto y código de 6 dígitos").build()).build())
    }
    else b.setAutoCancel(true).setContentIntent(PendingIntent.getActivity(ctx,0,Intent(ctx,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE))
    nm.notify(ID,b.build())
}

class PairReceiver:BroadcastReceiver(){
    override fun onReceive(ctx:Context,intent:Intent){
        val text=RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY)?.toString().orEmpty()
        val n=Regex("[0-9]+").findAll(text).map{it.value}.toList()
        // Basta el código; «puerto código» sirve si la búsqueda automática del puerto falla en algún equipo.
        val port=n.firstOrNull()?.toIntOrNull()?.takeIf{it in 1024..65535}
        if(n.size !in 1..2 || n.last().length!=6 || (n.size==2 && port==null)){
            showPairNotification(ctx,"Escribe el puerto y luego el código de seis dígitos. Pulsa Enviar.")
            return
        }
        showPairNotification(ctx,"Código recibido. Vinculando…",withInput=false,busy=true)
        // Buscar el puerto y conectar pasa de los 10 s que Android da a un receptor (y cierra la app): va como tarea.
        WorkManager.getInstance(ctx).enqueueUniqueWork(CHANNEL,ExistingWorkPolicy.REPLACE,OneTimeWorkRequestBuilder<PairWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(workDataOf("code" to n.last(),"port" to (if(n.size==2) port ?: 0 else 0))).build())
    }
}

class PairWorker(private val ctx:Context,params:WorkerParameters):CoroutineWorker(ctx,params){
    override suspend fun doWork():Result{
        val started=android.os.SystemClock.elapsedRealtime()
        val port=inputData.getInt("port",0).takeIf{it>0}
        val msg=AdbAccess.pair(ctx,inputData.getString("code").orEmpty(),port).fold(
            {
                Log.i("OmniDeck","Código validado en "+(android.os.SystemClock.elapsedRealtime()-started)+" ms")
                showPairNotification(ctx,"Código validado. Conectando con la Thor…",withInput=false,busy=true)
                AdbAccess.connect(ctx,justPaired=true).fold({"Emparejado y conectado."},{"Emparejado. Conectar falló: "+(it.message ?: "")})},
            {Log.w("OmniDeck","Falló la vinculación: "+it.javaClass.simpleName)
                "No se pudo vincular. Abre un código nuevo y envía el puerto y los seis dígitos."})
        Log.i("OmniDeck","Intento de vinculación terminado en "+(android.os.SystemClock.elapsedRealtime()-started)+" ms")
        val connected=msg.startsWith("Emparejado y")
        showPairNotification(ctx,msg,withInput=!connected,connected=connected)
        // Con la conexión hecha, vuelve solo a OmniDeck.
        if(connected)AdbAccess.shell("cmd statusbar collapse; am start --activity-reorder-to-front --activity-single-top -n ${ctx.packageName}/${MainActivity::class.java.name}")
        return Result.success()
    }

    // Android 11 ejecuta las tareas urgentes como servicio en primer plano y pide su aviso.
    override suspend fun getForegroundInfo():ForegroundInfo{
        val n=deckNotification(ctx,CHANNEL).setContentTitle("Emparejando…").build()
        return if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q)ForegroundInfo(ID+1,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else ForegroundInfo(ID+1,n)
    }
}

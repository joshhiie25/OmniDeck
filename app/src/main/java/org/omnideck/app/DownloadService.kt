package org.omnideck.app

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.*

/**
 * Mantiene vivo el proceso mientras se descargan emuladores y muestra el avance.
 * No instala nada: la instalación sigue pasando por el instalador de Android con confirmación del usuario.
 */
class DownloadService: Service() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
    private var loop:Job?=null

    override fun onBind(intent:Intent?):IBinder?=null

    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        val manager=getSystemService(NotificationManager::class.java)
        DownloadWorker.channel(this)
        DownloadWorker.doneChannel(this)
        val first=activeDownloadSummary()
        val notification=build(first?.let{text(it)} ?: "Preparando descarga",first?.second ?: 0)
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q)startForeground(ID,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(ID,notification)
        if(loop?.isActive!=true)loop=scope.launch{
            var idle=0
            while(idle<3){ // tolera el instante entre iniciar el servicio y registrar la tarea
                val summary=activeDownloadSummary()
                if(summary==null)idle++ else{
                    idle=0
                    manager.notify(ID,build(text(summary),summary.second))
                }
                delay(1000)
            }
            val ready=readyDownloads()
            if(ready>0 && !AdbAccess.linked(this@DownloadService)){manager.notify(DownloadWorker.DONE_ID,done(ready));takeUnnotifiedReady(this@DownloadService)} // el trabajo de reanudación no repite este aviso
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    // Android 15 limita los servicios de sincronización a 6 h.
    override fun onTimeout(startId:Int,fgsType:Int){stopSelf()}

    override fun onDestroy(){scope.cancel();super.onDestroy()}

    private fun text(summary:Triple<String,Int,Int>)=
        "Descargando "+summary.first+if(summary.third>1)" · "+summary.third+" en curso" else ""

    private fun builder()=deckNotification(this,CHANNEL)
        .setContentIntent(PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE))

    private fun build(title:String,percent:Int):Notification=builder().setContentTitle(title)
        .setProgress(100,percent,false).setOngoing(true).setOnlyAlertOnce(true)
        // Sin esto Android 12+ retrasa 10 s el aviso y las descargas cortas terminan sin mostrar avance.
        .apply{ if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.S)setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE) }.build()

    private fun done(count:Int):Notification=deckNotification(this,DownloadWorker.DONE_CHANNEL)
        .setContentIntent(PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE))
        .setContentTitle(if(count==1)"1 emulador listo para instalar" else "$count emuladores listos para instalar")
        .setContentText("Abre OmniDeck para continuar con el instalador de Android.").setAutoCancel(true).build()

    private companion object{
        const val CHANNEL="descargas"
        const val ID=7
    }
}

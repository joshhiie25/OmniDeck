package org.omnideck.app

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.*
import java.util.concurrent.TimeUnit

/**
 * Reanuda en segundo plano las descargas de emuladores que el usuario pidió y quedaron a medias
 * (cierre de la app, reinicio, sin red). Con la app abierta no hace nada: la gestiona el propio proceso.
 * Con la conexión emparejada instala lo verificado; si no, avisa de que espera la confirmación del usuario.
 */
class DownloadWorker(private val ctx:Context,params:WorkerParameters):CoroutineWorker(ctx,params){
    override suspend fun doWork():Result{
        if(!hasQueuedDownloads(ctx))return finish()
        runCatching{setForeground(foreground())}
        return if(resumeQueuedDownloads(ctx))finish() else Result.retry()
    }

    private suspend fun finish():Result{
        installReady(ctx.applicationContext)
        val ready=takeUnnotifiedReady(ctx)
        if(ready>0)notifyReady(ctx,ready)
        return Result.success()
    }

    private fun foreground():ForegroundInfo{
        channel(ctx)
        val n=deckNotification(ctx,CHANNEL)
            .setContentTitle("Reanudando descargas de emuladores").setOngoing(true).build()
        return if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q)ForegroundInfo(ID,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else ForegroundInfo(ID,n)
    }

    companion object{
        const val CHANNEL="descargas"
        /** Aviso de descarga terminada: prioridad normal (suena y marca el icono), aparte del progreso silencioso. */
        const val DONE_CHANNEL="descargas-fin"
        const val ID=9
        const val DONE_ID=8
        const val WORK="reanudar-descargas"
        fun channel(ctx:Context){
            ctx.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL,"Descargas en curso",NotificationManager.IMPORTANCE_LOW))
        }
        fun doneChannel(ctx:Context){
            ctx.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(DONE_CHANNEL,"Descargas finalizadas",NotificationManager.IMPORTANCE_DEFAULT))
        }
    }
}

/** Una sola tarea pendiente: si el proceso muere con descargas en cola, Android la ejecuta con red (también tras reiniciar). */
internal fun scheduleDownloadResume(app:Context){
    val request=OneTimeWorkRequestBuilder<DownloadWorker>()
        .setInitialDelay(2,TimeUnit.MINUTES)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,1,TimeUnit.MINUTES).build()
    WorkManager.getInstance(app).enqueueUniqueWork(DownloadWorker.WORK,ExistingWorkPolicy.REPLACE,request)
}

internal fun notifyReady(app:Context,count:Int){
    DownloadWorker.doneChannel(app)
    val n=deckNotification(app,DownloadWorker.DONE_CHANNEL)
        .setContentTitle(if(count==1)"1 emulador listo para instalar" else "$count emuladores listos para instalar")
        .setContentText("Abre OmniDeck para continuar con el instalador de Android.").setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(app,0,Intent(app,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)).build()
    app.getSystemService(NotificationManager::class.java).notify(DownloadWorker.DONE_ID,n)
}

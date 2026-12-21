package org.omnideck.app

import android.app.ActivityOptions
import android.content.Context
import android.content.res.ColorStateList
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.edit
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val dualScreenEmulators=setOf("me.magnum.melondualds","me.magnum.melonds",azaharId,azaharPlayId,cemuPlusId)

internal fun Context.usesGamePanel(id:String):Boolean{
    val choices=getSharedPreferences("emulator_displays",Context.MODE_PRIVATE)
    if(choices.contains(id))return choices.getBoolean(id,false)
    return id in dualScreenEmulators && catalogDisplay(id)!="single"
}

internal fun Context.setGamePanel(id:String,enabled:Boolean){
    getSharedPreferences("emulator_displays",Context.MODE_PRIVATE).edit{putBoolean(id,enabled)}
}

internal fun MainActivity.openReturnPermission(){
    runCatching{startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,"package:$packageName".toUri()))}
        .onFailure{deckNotice("Abre los ajustes de Android para permitir el botón flotante.")}
}

internal object ExternalReturn {
    private var floating:Pair<WindowManager,View>?=null
    private var watching:Pair<DisplayManager,DisplayManager.DisplayListener>?=null
    private var emulatorId:String?=null
    private var sessionRom:Triple<Context,String,Uri>?=null
    private val stoppingIds=mutableSetOf<String>()

    fun isStopping(id:String?)=id!=null && id in stoppingIds

    fun grantSessionRom(context:Context,id:String,uri:Uri){
        releaseSessionRom()
        val app=context.applicationContext
        app.grantUriPermission(id,uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
        sessionRom=Triple(app,id,uri)
    }

    private fun releaseSessionRom(){
        sessionRom?.let{(app,id,uri)->
            runCatching{app.revokeUriPermission(id,uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)}
        }
        sessionRom=null
    }

    fun show(host:MainActivity,game:Game,details:String?,emulator:Emulator?){
        close()
        val manager=host.getSystemService(DisplayManager::class.java)
        val companion=manager.deckDisplay(host) ?: return
        emulatorId=emulator?.id
        val main=host.window.decorView.display?.displayId ?: Display.DEFAULT_DISPLAY
        if(emulator!=null && host.usesGamePanel(emulator.id)){
            if(!Settings.canDrawOverlays(host))return
            if(!showButton(host.applicationContext,companion,main))return
        }else PlayingActivity.show(host,game,details,emulator?.name ?: "Emulador externo",main,companion.displayId)
        val listener=object:DisplayManager.DisplayListener{
            override fun onDisplayAdded(displayId:Int)=Unit
            override fun onDisplayChanged(displayId:Int)=Unit
            override fun onDisplayRemoved(displayId:Int){
                if(displayId==companion.displayId)closePanel()
            }
        }
        manager.registerDisplayListener(listener,null)
        watching=manager to listener
    }

    private fun showButton(app:Context,display:Display,main:Int):Boolean=runCatching{
        val type=WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        val displayContext=app.createDisplayContext(display)
        val context=if(Build.VERSION.SDK_INT>=30)displayContext.createWindowContext(type,null) else displayContext
        val windows=context.getSystemService(WindowManager::class.java)
        val density=context.resources.displayMetrics.density
        val margin=(12*density).roundToInt()
        val size=(56*density).roundToInt()
        val button=ImageButton(context).apply{
            contentDescription="Volver a OmniDeck"
            tooltipText=contentDescription
            setImageResource(R.drawable.ic_external_return)
            imageTintList=ColorStateList.valueOf(Ink.toArgb())
            scaleType=ImageView.ScaleType.CENTER
            background=RippleDrawable(
                ColorStateList.valueOf(Ink.copy(alpha=0.18f).toArgb()),
                GradientDrawable().apply{
                    shape=GradientDrawable.OVAL
                    setColor(Cyan.toArgb())
                },
                null
            )
            setPadding(0,0,0,0)
            setOnClickListener{restore(context,main)}
        }
        val params=WindowManager.LayoutParams(
            size,size,type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply{
            gravity=Gravity.BOTTOM or Gravity.END
            x=margin
            y=margin
        }
        windows.addView(button,params)
        floating=windows to button
    }.isSuccess

    fun restore(context:Context,originalDisplay:Int){
        val id=emulatorId
        val display=context.getSystemService(DisplayManager::class.java).getDisplay(originalDisplay)
        val target=display?.takeIf{it.isValid}?.displayId ?: Display.DEFAULT_DISPLAY
        val intent=Intent(context,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        runCatching{
            context.startActivity(intent,ActivityOptions.makeBasic().setLaunchDisplayId(target).toBundle())
        }.onSuccess{
            close()
            if(id!=null)stop(context.applicationContext,id)
        }.onFailure{deckNotice("Android no pudo abrir OmniDeck.")}
    }

    private fun stop(app:Context,id:String){
        if(!stoppingIds.add(id))return
        CoroutineScope(Dispatchers.Main).launch {
            try {
                val connected=AdbAccess.linked(app) && (AdbAccess.connected || AdbAccess.connect(app).isSuccess)
                val stopped=connected && stopAndVerify(id)
                if(!stopped)deckNotice("Volviste a OmniDeck. No se pudo confirmar el cierre del emulador.")
            }finally{
                stoppingIds.remove(id)
            }
        }
    }

    private suspend fun stopAndVerify(id:String):Boolean{
        if(profiles.values.none{apps->apps.any{it.id==id}})return false
        val command="""
            am force-stop $id >/dev/null 2>&1 || { echo STOP_FAILED; exit; }
            for attempt in 1 2 3 4; do
                names=$(ps -A -o NAME 2>/dev/null) || { echo CHECK_FAILED; exit; }
                printf '%s\n' "${'$'}names" | awk -v app='$id' '
                    $1 == app || index($1, app ":") == 1 { running=1 }
                    END { exit running }
                ' && { echo STOPPED; exit; }
                sleep 0.25
            done
            echo STILL_RUNNING
        """.trimIndent()
        return AdbAccess.shellReply(command).getOrNull()=="STOPPED"
    }

    fun close(){
        releaseSessionRom()
        closePanel()
    }

    private fun closePanel(){
        emulatorId=null
        watching?.let{(manager,listener)->manager.unregisterDisplayListener(listener)}
        watching=null
        floating?.let{(windows,button)->runCatching{windows.removeViewImmediate(button)}}
        floating=null
        PlayingActivity.current?.finish()
    }
}

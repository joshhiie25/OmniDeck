package org.omnideck.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.core.net.toUri
import androidx.core.graphics.createBitmap
import android.os.Handler
import android.os.Looper
import android.util.AtomicFile
import android.view.View
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking

/** Núcleo Libretro integrado. Cada implementación vive en su propio puente nativo. */
internal interface Engine {
    fun open(rom:ByteArray, colors:Int):Boolean
    fun step(screen:Bitmap, audio:ShortArray, mask:Int):Int
    fun snapshot(type:Int):ByteArray?
    fun restore(type:Int,data:ByteArray):Boolean
    fun reset()
    fun close()
    /** Botones de los jugadores 2 a 4 (los núcleos que solo admiten uno los ignoran). */
    fun pads(p2:Int,p3:Int,p4:Int){}
    fun rate():Int=44100
    /** Duración de un fotograma en nanosegundos. */
    fun period():Long=16742706L
}
internal object Core:Engine {
    init { System.loadLibrary("omnideck") }
    external override fun open(rom:ByteArray, colors:Int):Boolean
    external override fun step(screen:Bitmap, audio:ShortArray, mask:Int):Int
    external override fun snapshot(type:Int):ByteArray?
    external override fun restore(type:Int,data:ByteArray):Boolean
    external override fun reset()
    external override fun close()
}
internal object GbaCore:Engine {
    init { System.loadLibrary("omnideck") }
    external override fun open(rom:ByteArray, colors:Int):Boolean
    external override fun step(screen:Bitmap, audio:ShortArray, mask:Int):Int
    external override fun snapshot(type:Int):ByteArray?
    external override fun restore(type:Int,data:ByteArray):Boolean
    external override fun pads(p2:Int,p3:Int,p4:Int)
    external override fun reset()
    external override fun close()
    external override fun rate():Int
}
internal object NesCore:Engine {
    init { System.loadLibrary("omnideck") }
    external override fun open(rom:ByteArray, colors:Int):Boolean
    external override fun step(screen:Bitmap, audio:ShortArray, mask:Int):Int
    external override fun snapshot(type:Int):ByteArray?
    external override fun restore(type:Int,data:ByteArray):Boolean
    external override fun pads(p2:Int,p3:Int,p4:Int)
    external override fun reset()
    external override fun close()
    external override fun rate():Int
    override fun period()=16639267L // NTSC, 60,0988 Hz
}
internal object SnesCore:Engine {
    init { System.loadLibrary("omnideck") }
    external override fun open(rom:ByteArray, colors:Int):Boolean
    external override fun step(screen:Bitmap, audio:ShortArray, mask:Int):Int
    external override fun snapshot(type:Int):ByteArray?
    external override fun restore(type:Int,data:ByteArray):Boolean
    external override fun pads(p2:Int,p3:Int,p4:Int)
    external override fun reset()
    external override fun close()
    external override fun rate():Int
    override fun period()=16639267L // NTSC, 60,0988 Hz
}
internal object MdCore:Engine {
    init { System.loadLibrary("omnideck") }
    external override fun open(rom:ByteArray, colors:Int):Boolean
    external override fun step(screen:Bitmap, audio:ShortArray, mask:Int):Int
    external override fun snapshot(type:Int):ByteArray?
    external override fun restore(type:Int,data:ByteArray):Boolean
    external override fun pads(p2:Int,p3:Int,p4:Int)
    external override fun reset()
    external override fun close()
    external override fun rate():Int
    override fun period()=16688154L // NTSC, 59,9227 Hz
}
internal object Ps1Core:Engine {
    init { System.loadLibrary("omnideck") }
    external override fun open(rom:ByteArray, colors:Int):Boolean
    external override fun step(screen:Bitmap, audio:ShortArray, mask:Int):Int
    external override fun snapshot(type:Int):ByteArray?
    external override fun restore(type:Int,data:ByteArray):Boolean
    external override fun pads(p2:Int,p3:Int,p4:Int)
    external override fun reset()
    external override fun close()
    external override fun rate():Int
    external override fun period():Long
}
internal object SmsCore:Engine {
    init { System.loadLibrary("omnideck") }
    external override fun open(rom:ByteArray, colors:Int):Boolean
    external override fun step(screen:Bitmap, audio:ShortArray, mask:Int):Int
    external override fun snapshot(type:Int):ByteArray?
    external override fun restore(type:Int,data:ByteArray):Boolean
    external override fun pads(p2:Int,p3:Int,p4:Int)
    external override fun reset()
    external override fun close()
    external override fun rate():Int
    external override fun period():Long
}
internal object GgCore:Engine {
    init { System.loadLibrary("omnideck") }
    external override fun open(rom:ByteArray, colors:Int):Boolean
    external override fun step(screen:Bitmap, audio:ShortArray, mask:Int):Int
    external override fun snapshot(type:Int):ByteArray?
    external override fun restore(type:Int,data:ByteArray):Boolean
    external override fun pads(p2:Int,p3:Int,p4:Int)
    external override fun reset()
    external override fun close()
    external override fun rate():Int
    external override fun period():Long
}
internal fun frameFor(system:String?):Bitmap=when(system){
    "SNES"->createBitmap(256,224,Bitmap.Config.RGB_565)
    "MD"->createBitmap(320,224,Bitmap.Config.RGB_565)
    "GBA"->createBitmap(240,160,Bitmap.Config.RGB_565)
    "NES"->createBitmap(256,240,Bitmap.Config.RGB_565)
    "SMS"->createBitmap(256,192,Bitmap.Config.RGB_565)
    "PS1"->createBitmap(640,480,Bitmap.Config.RGB_565)
    else->createBitmap(160,144,Bitmap.Config.RGB_565)
}
/** Proporción en pantalla: la NES usa píxeles no cuadrados (4:3). */
internal fun displayRatio(frame:Bitmap)=if((frame.width==256 && frame.height==240) || (frame.width==256 && frame.height==224) || (frame.width==320 && frame.height==224)) 4f/3f else frame.width.toFloat()/frame.height

class Pixels @JvmOverloads constructor(context:Context,val frame:Bitmap=frameFor(null)):View(context){
    private val paint=Paint().apply { isFilterBitmap=false; isAntiAlias=false }
    private val bounds=Rect()
    var scale=ScaleMode.Original
        set(value){ field=value; invalidate() }
    var smooth=false
        set(value){ field=value; paint.isFilterBitmap=value; invalidate() }
    override fun onDraw(canvas: Canvas) {
        val vw=width-paddingLeft-paddingRight
        val vh=height-paddingTop-paddingBottom
        if(vw<=0 || vh<=0) return
        val ratio=displayRatio(frame)
        val (w,h)=destSize(vw,vh,frame.height,ratio,scale)
        val x=paddingLeft+(vw-w)/2
        val y=paddingTop+(vh-h)/2
        bounds.set(x,y,x+w,y+h)
        synchronized(frame){ canvas.drawBitmap(frame,null,bounds,paint) }
    }
}

class Session(private val screen:Pixels,private val id:String,
              private val ready:(Game)->Unit, private val error:(String)->Unit,
              private val notice:(String)->Unit) {
    companion object {
        // All native calls, even across Activity recreation, must be serialized.
        private val thread=Executors.newSingleThreadScheduledExecutor { r -> Thread(r,"OmniDeck.Core") }
        private const val PERIOD=16742706L
    }
    private val app=screen.context.applicationContext
    private val main=Handler(Looper.getMainLooper())
    private var loaded=false
    private var running=false
    private var generation=0
    private var due=0L
    private var engine:Engine=Core
    private var disc:DiscSet?=null
    private var since=0L
    private var track: AudioTrack?=null
    private var trackRate=0
    private val audio=ShortArray(16384)
    @Volatile var second:Pixels?=null
    private val pad=AtomicInteger()
    private val keys=AtomicInteger()
    private val taps=AtomicInteger() // Preserve taps shorter than one emulation frame.
    @Volatile private var axes=0
    @Volatile private var closed=false
    private fun ui(action:()->Unit) { main.post { if(!closed) action() } }
    private fun store(type:Int)=AtomicFile(File(app.filesDir,"saves/$id."+listOf("sav","rtc","gear3823")[type]))
    private fun write(type:Int):Boolean {
        val bytes=engine.snapshot(type) ?: return type!=2
        val file=store(type)
        val stream=file.startWrite()
        try {stream.write(bytes); file.finishWrite(stream)}
        catch(e:Exception){file.failWrite(stream);throw e}
        return true
    }
    private fun restore(type:Int):Boolean {
        val file=store(type)
        if(!file.baseFile.exists()) return false
        return engine.restore(type,file.readFully())
    }
    private fun saveRam(){
        runCatching { write(0);write(1) }.onFailure { ui { notice("No se pudo guardar la memoria del cartucho.") } }
    }
    private fun audioOutput():AudioTrack {
        val rate=engine.rate()
        trackRate=rate
        val min=AudioTrack.getMinBufferSize(rate,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT)
        return AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(maxOf(min,12288)).setTransferMode(AudioTrack.MODE_STREAM).build()
    }

    fun start(){
        thread.execute {
            try {
                val dao=Catalog.dao(app)
                val g=runBlocking { dao.find(id) } ?: kotlin.error("Juego ausente")
                val prefs=app.getSharedPreferences("deck",Context.MODE_PRIVATE)
                engine=when(g.system){"GBA"->GbaCore;"NES"->NesCore;"SNES"->SnesCore;"MD"->MdCore;"PS1"->Ps1Core;"SMS"->SmsCore;"GG"->GgCore;else->Core}
                val max=if(g.system=="GB" || g.system=="GBC") 8388608 else 33554432
                // El disco de PlayStation no se carga en memoria: el núcleo lo lee por ruta (enlaces a los archivos abiertos).
                val data=if(g.system=="PS1") prepareDisc(app,g).also{disc=it}.path.toByteArray()
                    else if(g.demo>=0) app.assets.open(g.location).use{it.readCart(max)}
                    else romFromZip(requireNotNull(app.contentResolver.openInputStream(g.location.toUri())).use{it.readCart(max)},max)
                require(when(g.system){"GBA"->inspectGba(data);"NES"->inspectNes(data);"SNES"->inspectSnes(data);"MD"->inspectMd(data);"SMS","GG"->data.size in 8192..4194304;"PS1"->true;else->inspect(data)==g.system && sha(data)==id.removePrefix("demo-")})
                if(closed) return@execute
                applyBios(app)
                val profile=app.profile(g.id,g.system)
                check(engine.open(data,profile.palette ?: prefs.getInt("palette",0)))
                loaded=true
                restore(0)
                restore(1)
                if(profile.sound ?: prefs.getBoolean("sound",true)) track=runCatching{audioOutput()}.getOrNull()
                runBlocking { dao.played(g.id,System.currentTimeMillis()) }
                ui { ready(g) }
            } catch(e:Exception){
                android.util.Log.w("OmniDeck","No se pudo cargar el juego",e)
                if(loaded) { engine.close(); loaded=false }
                disc?.close(); disc=null
                ui { error("No se pudo cargar el cartucho. Comprueba la carpeta y vuelve a escanearla.") }
            }
        }
    }
    private fun step(token:Int) {
        if (!running || closed || generation!=token) return
        val samples=synchronized(screen.frame){ engine.pads(extra[0].get() or extraAxes[0].get(),extra[1].get() or extraAxes[1].get(),extra[2].get() or extraAxes[2].get()); engine.step(screen.frame,audio,pad.get() or keys.get() or axes or taps.getAndSet(0)) }
        screen.postInvalidateOnAnimation()
        second?.postInvalidateOnAnimation()
        if(track!=null && engine.rate()!=trackRate){
            // El núcleo cambió su frecuencia de audio: se recrea la pista para no tocar más grave o más rápido.
            track?.release()
            track=runCatching{audioOutput()}.getOrNull()
            track?.play()
        }
        if(samples>0) track?.write(audio,0,samples,AudioTrack.WRITE_NON_BLOCKING)
        val now=System.nanoTime()
        val period=engine.period()
        due=maxOf(due+period,now-2*period)
        thread.schedule({step(token)},maxOf(0L,due-now),TimeUnit.NANOSECONDS)
    }
    fun play(){
        thread.execute {
            if(!loaded || running || closed) return@execute
            running=true
            since=android.os.SystemClock.elapsedRealtime()
            due=System.nanoTime()
            track?.play()
            step(++generation)
        }
    }
    fun pause(){
        pad.set(0); keys.set(0); taps.set(0); axes=0
        thread.execute {
            if(loaded && running){
                running=false
                addTime()
                track?.pause()
                track?.flush()
                saveRam()
            }
        }
    }
    fun manual(save:Boolean,complete:()->Unit) {
        thread.execute {
            if(!loaded || closed) return@execute
            val ok=runCatching { if(save) write(2) else restore(2) }.getOrDefault(false)
            ui {
                notice(if(!ok) "No se pudo acceder al guardado rápido." else if(save) "Partida guardada" else "Partida cargada")
                if(ok) complete()
            }
        }
    }
    /** Suma al juego el tiempo que ha estado corriendo desde el último play(). */
    private fun addTime(){
        if(since==0L) return
        app.addPlaytime(id,android.os.SystemClock.elapsedRealtime()-since)
        since=0L
    }
    fun reset() { thread.execute { if(loaded) engine.reset() } }
    fun saved()=store(2).baseFile.exists()
    fun close(){
        closed=true
        thread.execute {
            if(loaded){
                if(running) addTime()
                saveRam()
                engine.close()
                loaded=false
            }
            disc?.close(); disc=null
            track?.release()
        }
    }
    fun direction(mask:Int){ pad.updateAndGet { (it and 240.inv()) or mask } }
    private val extra=Array(3){AtomicInteger()}
    private val extraAxes=Array(3){AtomicInteger()}
    fun key(mask:Int,down:Boolean,touch:Boolean=false,player:Int=0){
        if(player>0){extra[player-1].updateAndGet{if(down)it or mask else it and mask.inv()};return}
        if(down) taps.updateAndGet { it or mask }
        (if(touch) pad else keys).updateAndGet { if(down) it or mask else it and mask.inv() }
    }
    fun stick(mask:Int,player:Int=0){ if(player>0)extraAxes[player-1].set(mask) else axes=mask }
}

private fun Context.playtimes()=getSharedPreferences("playtime",Context.MODE_PRIVATE)
/** Milisegundos jugados en un juego con núcleo integrado (los emuladores externos no informan su tiempo). */
internal fun Context.playtime(id:String)=playtimes().getLong(id,0L)
internal fun Context.addPlaytime(id:String,ms:Long){ if(ms>0) playtimes().edit().putLong(id,playtime(id)+ms).apply() }
/** «1 h 20 min», «35 min» o «menos de 1 min». */
internal fun playtimeText(ms:Long):String{
    val min=ms/60000
    return if(min<1) "menos de 1 min" else if(min<60) "$min min" else "${min/60} h ${min%60} min"
}

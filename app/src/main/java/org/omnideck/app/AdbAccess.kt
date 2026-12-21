package org.omnideck.app

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbPairingRequiredException
import io.github.muntashirakon.adb.android.AdbMdns
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import java.util.Random
import java.util.concurrent.TimeUnit
import android.sun.security.x509.*

/**
 * Modo avanzado: conexión de OmniDeck con el ADB del propio dispositivo (depuración inalámbrica).
 * El usuario la empareja una vez; después queda siempre activa. La clave queda en el almacenamiento privado de la app.
 */
object AdbAccess {
    private var manager:Manager? = null

    private class Manager(private val dir:File):AbsAdbConnectionManager(){
        private val key:PrivateKey
        private val cert:Certificate
        init{
            setApi(Build.VERSION.SDK_INT)
            setTimeout(15,TimeUnit.SECONDS)
            val keyFile=File(dir,"adb_key.pk8")
            val certFile=File(dir,"adb_cert.der")
            if(keyFile.isFile && certFile.isFile){
                key=KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
                cert=certFile.inputStream().use{CertificateFactory.getInstance("X.509").generateCertificate(it)}
            }else{
                val pair:KeyPair=KeyPairGenerator.getInstance("RSA").apply{initialize(2048,SecureRandom())}.generateKeyPair()
                key=pair.private
                cert=selfSigned(pair)
                keyFile.writeBytes(key.encoded)
                certFile.writeBytes(cert.encoded)
            }
        }
        override fun getPrivateKey():PrivateKey=key
        override fun getCertificate():Certificate=cert
        override fun getDeviceName():String="OmniDeck"

        private fun selfSigned(pair:KeyPair):Certificate{
            val algorithm="SHA512withRSA"
            val name=X500Name("CN=OmniDeck")
            val from=Date()
            val to=Date(System.currentTimeMillis()+10L*365*86400000)
            val extensions=CertificateExtensions().apply{
                set("SubjectKeyIdentifier",SubjectKeyIdentifierExtension(KeyIdentifier(pair.public).identifier))
                set("PrivateKeyUsage",PrivateKeyUsageExtension(from,to))
            }
            val info=X509CertInfo().apply{
                set("version",CertificateVersion(2))
                set("serialNumber",CertificateSerialNumber(Random().nextInt() and Int.MAX_VALUE))
                set("algorithmID",CertificateAlgorithmId(AlgorithmId.get(algorithm)))
                set("subject",CertificateSubjectName(name))
                set("key",CertificateX509Key(pair.public))
                set("validity",CertificateValidity(from,to))
                set("issuer",CertificateIssuerName(name))
                set("extensions",extensions)
            }
            return X509CertImpl(info).apply{sign(pair.private,algorithm)}
        }
    }

    @Synchronized private fun manager(ctx:Context):Manager=manager ?: Manager(File(ctx.filesDir,"adb").apply{mkdirs()}).also{manager=it}

    val connected:Boolean get()=manager?.isConnected==true

    /** La depuración inalámbrica existe desde Android 11; en versiones anteriores no se pide nada. */
    @get:ChecksSdkIntAtLeast(api=Build.VERSION_CODES.R)
    val supported:Boolean get()=Build.VERSION.SDK_INT>=Build.VERSION_CODES.R

    /** Cambia al emparejar o al perder el emparejamiento, para que la pantalla se entere. */
    var changes by mutableIntStateOf(0)
        private set

    private fun marker(ctx:Context)=File(ctx.filesDir,"adb/paired")
    fun needsPairing(ctx:Context):Boolean=supported && !marker(ctx).isFile
    /** Ya emparejado: OmniDeck puede instalar y configurar sin preguntar. */
    fun linked(ctx:Context):Boolean=supported && !needsPairing(ctx)

    private fun remember(ctx:Context,paired:Boolean){
        if(paired==marker(ctx).isFile)return
        if(paired){marker(ctx).parentFile?.mkdirs();marker(ctx).createNewFile()} else marker(ctx).delete()
        changes++
    }

    /** Puerto que Android anuncia para un servicio de la depuración inalámbrica de este equipo (el de emparejar, solo con su ventana abierta). */
    @RequiresApi(Build.VERSION_CODES.R)
    private suspend fun servicePort(ctx:Context,type:String,timeoutMs:Long=10000):Int?{
        val found=CompletableDeferred<Int>()
        val mdns=AdbMdns(ctx.applicationContext,type){_,port->if(port>0)found.complete(port)}
        mdns.start()
        return try{withTimeoutOrNull(timeoutMs){found.await()}}finally{mdns.stop()}
    }

    /** Empareja con el código de seis dígitos que muestra Android. Sin puerto, se busca solo. */
    suspend fun pair(ctx:Context,code:String,port:Int?=null):Result<Unit> = withContext(Dispatchers.IO){
        runCatching{
            require(code.matches(Regex("[0-9]{6}"))){"El código tiene seis dígitos"}
            require(port==null || port in 1024..65535){"Puerto no válido"}
            if(Build.VERSION.SDK_INT<Build.VERSION_CODES.R)error("Hace falta Android 11 o posterior")
            val target=checkNotNull(port ?: servicePort(ctx,AdbMdns.SERVICE_TYPE_TLS_PAIRING)){"Abre «Vincular dispositivo con código» y vuelve a escribirlo"}
            check(manager(ctx).pair("127.0.0.1",target,code)){"No se pudo emparejar"}
        }
    }

    private val connecting=Mutex()

    /** Puertos abiertos en este equipo dentro del rango donde Android pone la depuración inalámbrica. */
    private fun openPorts():Sequence<Int> =(30000..65535).asSequence().filter{port->
        runCatching{Socket().use{it.connect(InetSocketAddress("127.0.0.1",port),50)}}.isSuccess
    }

    /** Enciende la depuración inalámbrica si ya puede, se conecta y se asegura el permiso para la próxima vez. */
    suspend fun connect(ctx:Context,justPaired:Boolean=false):Result<Unit> = withContext(Dispatchers.IO){
        connecting.withLock{
            runCatching{
                val m=manager(ctx)
                if(!m.isConnected){
                    // Android la apaga al reiniciar o cambiar de red. Sin el permiso todavía, esto no hace nada.
                    if(!justPaired)runCatching{Settings.Global.putInt(ctx.contentResolver,"adb_wifi_enabled",1)}
                    if(Build.VERSION.SDK_INT<Build.VERSION_CODES.R)error("Hace falta Android 11 o posterior")
                    // Probar los puertos abiertos permite continuar si falla el descubrimiento por red.
                    val advertised=if(justPaired)servicePort(ctx,AdbMdns.SERVICE_TYPE_TLS_CONNECT,1200) else null
                    var linked=advertised!=null && runCatching{m.connect("127.0.0.1",advertised)}.getOrDefault(false)
                    var round=0
                    while(!linked && round++<3){
                        if(round>1)delay(2000) // recién encendida tarda un momento en escuchar
                        linked=openPorts().any{port->
                            runCatching{m.connect("127.0.0.1",port)}.onFailure{if(it is AdbPairingRequiredException)throw it}.getOrDefault(false)
                        }
                    }
                    check(linked){"No se encontró la depuración inalámbrica. Conéctate a Wi‑Fi y vuelve a intentarlo."}
                }
                if(ctx.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                    shell("pm grant ${ctx.packageName} android.permission.WRITE_SECURE_SETTINGS")
                remember(ctx,true)
            }.onSuccess{Log.i("OmniDeck","conectado")}
             .onFailure{Log.w("OmniDeck","conectar",it);if(it is AdbPairingRequiredException)remember(ctx,false)}
        }
    }

    /** Instala por la conexión, sin el diálogo de Android. Solo para APK que OmniDeck ya verificó. */
    suspend fun install(file:File):Result<Unit> = withContext(Dispatchers.IO){
        runCatching{
            val m=checkNotNull(manager?.takeIf{it.isConnected}){"No hay conexión"}
            m.openStream("exec:cmd package install -r -S "+file.length()).use{stream->
                val out=stream.openOutputStream()
                file.inputStream().use{it.copyTo(out)}
                out.flush()
                val said=stream.openInputStream().bufferedReader().readLine().orEmpty()
                check(said.startsWith("Success")){said.ifBlank{"Android no respondió"}}
            }
        }
    }

    /** Ejecuta un comando con permisos de shell. Solo se invoca con comandos construidos por OmniDeck. */
    suspend fun shellReply(command:String):Result<String> = withContext(Dispatchers.IO){
        runCatching{
            val m=checkNotNull(manager?.takeIf{it.isConnected}){"No hay conexión"}
            m.openStream("exec:"+command).use{stream->
                stream.openInputStream().bufferedReader().readLine().orEmpty().trim()
            }
        }
    }

    /** Devuelve la salida completa de un comando del modo avanzado. */
    suspend fun shell(command:String):Result<String> = withContext(Dispatchers.IO){
        runCatching{
            val m=checkNotNull(manager){"No hay conexión"}
            check(m.isConnected){"No hay conexión"}
            m.openStream("shell:"+command).use{stream->
                stream.openInputStream().bufferedReader().readText().trim()
            }
        }
    }
}

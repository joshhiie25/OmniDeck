package org.omnideck.app

import android.content.Context
import androidx.core.net.toUri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * Identifica el juego por el MD5 del archivo en hasheous.org (sin cuenta) y, si lo enlaza con Wikipedia,
 * trae el resumen (en español si existe). Solo se envía el hash, nunca el archivo ni el nombre de la carpeta.
 */
object Hasheous {
    fun enabled(c:Context)=c.getSharedPreferences("deck",0).getBoolean("hasheous",true)
    fun enable(c:Context,on:Boolean)=c.getSharedPreferences("deck",0).edit().putBoolean("hasheous",on).apply()

    /** Enlace de Wikipedia que Hasheous asocia a la ROM, si lo hay. */
    fun wikiLink(json:String):String?=runCatching{
        val meta=JSONObject(json).optJSONArray("metadata") ?: JSONArray()
        (0 until meta.length()).map{meta.getJSONObject(it)}
            .firstOrNull{it.optString("source")=="Wikipedia" && it.optString("status")=="Mapped"}
            ?.optString("link")?.takeIf{"/wiki/" in it}
    }.getOrNull()

    /** Recorta en el último punto para no dejar frases a medias. */
    fun trim(text:String,max:Int=700):String{
        if(text.length<=max)return text
        val cut=text.take(max)
        return cut.substringBeforeLast(". ",cut).let{ if(it.length<max/3) cut else it.trimEnd('.')+"." }
    }

    private fun get(c:Context,url:String):String?{
        val conn=URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout=6500;conn.readTimeout=12000
        conn.setRequestProperty("User-Agent","OmniDeck/"+appVersion(c)+" (launcher libre)")
        return try{ if(conn.responseCode==404) null else conn.inputStream.bufferedReader().use{it.readText()} } finally{conn.disconnect()}
    }

    private fun enc(s:String)=URLEncoder.encode(s,"UTF-8").replace("+","%20")

    private fun summary(c:Context,lang:String,title:String):String?{
        val d=JSONObject(get(c,"https://$lang.wikipedia.org/api/rest_v1/page/summary/"+enc(title.replace(' ','_'))) ?: return null)
        if(d.optString("type")=="disambiguation")return null
        return d.optString("extract").ifBlank{null}
    }

    internal data class WikiGame(val title:String,val description:String,val image:String?,val article:String)

    /** Busca juegos de disco y Switch sin leer archivos de varios GB. */
    internal fun byTitle(c:Context,game:Game,title:String):WikiGame?{
        val platform=when(game.system){
            "NSW"->"Nintendo Switch"
            "PS2"->"PlayStation 2"
            "PSP"->"PlayStation Portable"
            "GC"->"GameCube"
            "WII"->"Wii"
            "3DS"->"Nintendo 3DS"
            "DC"->"Dreamcast"
            "SAT"->"Sega Saturn"
            "VITA"->"PlayStation Vita"
            "SCD"->"Sega CD"
            "PCECD"->"PC Engine CD"
            else->return null
        }
        val clean=searchTitle(title).replace(Regex("""\s+[A-Z]{2,5}[-_ ]?\d{5}$"""),"").trim()
        if(clean.length<3)return null
        for(lang in listOf("es","en")){
            val api="https://$lang.wikipedia.org/w/api.php?action=query&format=json&formatversion=2"
            val query=enc(""" "$clean" "$platform" """.trim())
            val data=JSONObject(get(c,"$api&generator=search&gsrlimit=6&gsrsearch=$query"+
                "&prop=extracts%7Cpageimages%7Cinfo&exintro=1&explaintext=1&piprop=thumbnail&pithumbsize=500&pilicense=free&inprop=url")
                ?: continue)
            val pages=data.optJSONObject("query")?.optJSONArray("pages") ?: continue
            for(i in 0 until pages.length()){
                val page=pages.optJSONObject(i) ?: continue
                val name=page.optString("title")
                if(!searchTitle(name).normalized().equals(clean.normalized()))continue
                val description=page.optString("extract")
                val lower=description.lowercase()
                if(platform.lowercase() !in lower || ("videojuego" !in lower && "video game" !in lower))continue
                val article=page.optString("fullurl")
                if(!article.startsWith("https://$lang.wikipedia.org/wiki/"))continue
                val image=page.optJSONObject("thumbnail")?.optString("source")?.takeIf{
                    it.startsWith("https://upload.wikimedia.org/")
                }
                return WikiGame(name,trim(description),image,article)
            }
        }
        return null
    }

    /** MD5 del contenido de la ROM: sin cabecera iNES/copiador, y del primer archivo si va en .zip (como los catálogos No-Intro). */
    fun md5(c:Context,g:Game):String{
        val raw=c.contentResolver.openInputStream(g.location.toUri())!!.buffered()
        var input:InputStream=raw
        var size=g.size
        raw.mark(8)
        val sig=ByteArray(4); val n=raw.read(sig); raw.reset()
        if(n==4 && sig[0]=='P'.code.toByte() && sig[1]=='K'.code.toByte()){
            val zip=java.util.zip.ZipInputStream(raw)
            val e=generateSequence{zip.nextEntry}.firstOrNull{!it.isDirectory} ?: error("zip vacío")
            size=e.size
            input=zip.buffered()
        }
        return input.use{ s->
            s.mark(32)
            val head=ByteArray(16); val k=s.read(head); s.reset()
            val ines=g.system=="NES" && k==16 && head[0]=='N'.code.toByte() && head[1]=='E'.code.toByte() && head[2]=='S'.code.toByte() && head[3]==0x1A.toByte()
            if(ines) s.skip(16) else if(g.system=="SNES" && size>0 && size%1024==512L) s.skip(512)
            val md=MessageDigest.getInstance("MD5"); val buf=ByteArray(65536); var total=0L
            while(true){ val r=s.read(buf); if(r<0)break; total+=r; require(total<=536870912L); md.update(buf,0,r) }
            md.digest().joinToString(""){"%02x".format(it)}
        }
    }

    /** Resumen guardado en [dir]; devuelve null si no hay. Un fallo de red no deja marca, para reintentar. */
    fun describe(c:Context,g:Game,dir:File):String?{
        val saved=File(dir,g.id+".about"); val none=File(dir,g.id+".about.none")
        if(saved.isFile)return saved.readText()
        if(none.isFile || !enabled(c))return null
        val hit=get(c,"https://hasheous.org/api/v1/Lookup/ByHash/md5/"+md5(c,g))
        val link=hit?.let(::wikiLink)
        if(link==null){ none.createNewFile(); return null }
        val title=java.net.URLDecoder.decode(link.substringAfter("/wiki/").substringBefore('#'),"UTF-8").replace('_',' ')
        val es=runCatching{
            JSONObject(get(c,"https://en.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&redirects=1&prop=langlinks&lllang=es&titles="+enc(title)) ?: "")
                .getJSONObject("query").getJSONArray("pages").getJSONObject(0).getJSONArray("langlinks").getJSONObject(0).getString("title")
        }.getOrNull()
        val text=(es?.let{runCatching{summary(c,"es",it)}.getOrNull()} ?: summary(c,"en",title))?.let{trim(it)}
        if(text==null){ none.createNewFile(); return null }
        saved.writeText(text); return text
    }
}

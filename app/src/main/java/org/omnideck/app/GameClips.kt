package org.omnideck.app

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

internal data class GameClip(val gameId:Int,val systemId:Int,val kind:String)

internal object GameClips {
    private const val devId="screenscraper.devId"
    private const val devPassword="screenscraper.devPassword"
    private val supported=mapOf("MD" to 1,"NES" to 3,"SNES" to 4,"GB" to 9,"GBC" to 10,
        "GBA" to 12,"N64" to 14,"NDS" to 15,"PS1" to 57)
    fun configured(context:Context)=Secrets.has(context,devId) && Secrets.has(context,devPassword)
    fun save(context:Context,id:String,password:String){
        Secrets.put(context,devId,id.trim())
        Secrets.put(context,devPassword,password)
    }
    fun supports(game:Game)=game.system in supported

    private fun request(context:Context,endpoint:String,params:Map<String,String>):HttpURLConnection{
        val uri=Uri.parse("https://api.screenscraper.fr/api2/$endpoint").buildUpon()
            .appendQueryParameter("devid",checkNotNull(Secrets.get(context,devId)))
            .appendQueryParameter("devpassword",checkNotNull(Secrets.get(context,devPassword)))
            .appendQueryParameter("softname","OmniDeck")
        params.forEach{(key,value)->uri.appendQueryParameter(key,value)}
        return (URL(uri.build().toString()).openConnection() as HttpURLConnection).apply{
            instanceFollowRedirects=false
            connectTimeout=8000
            readTimeout=15000
        }
    }

    fun find(context:Context,game:Game,title:String):List<GameClip>{
        val system=supported[game.system] ?: return emptyList()
        val connection=request(context,"jeuRecherche.php",mapOf(
            "output" to "json","systemeid" to system.toString(),"recherche" to prettyTitle(title)))
        try{
            if(connection.responseCode==404)return emptyList()
            check(connection.responseCode==200)
            val payload=connection.inputStream.use{input->
                val bytes=ByteArray(2_000_001)
                var count=0
                while(count<bytes.size){
                    val n=input.read(bytes,count,bytes.size-count)
                    if(n<0)break
                    count+=n
                }
                require(count<bytes.size)
                String(bytes,0,count,Charsets.UTF_8)
            }
            val games=JSONObject(payload).optJSONObject("response")?.optJSONArray("jeux") ?: return emptyList()
            val wanted=prettyTitle(title).normalized()
            for(i in 0 until games.length()){
                val result=games.optJSONObject(i) ?: continue
                val id=result.optInt("id")
                if(id<=0)continue
                val names=result.optJSONArray("noms") ?: continue
                if((0 until names.length()).none{index->
                    prettyTitle(names.optJSONObject(index)?.optString("text").orEmpty()).normalized()==wanted
                })continue
                val media=result.optJSONArray("medias") ?: continue
                return (0 until media.length()).mapNotNull{index->
                    val kind=media.optJSONObject(index)?.optString("type")
                    if(kind=="video" || kind=="video-normalized")GameClip(id,system,kind) else null
                }.distinct()
            }
            return emptyList()
        }finally{connection.disconnect()}
    }

    fun download(context:Context,clip:GameClip,file:File,progress:(Int?)->Unit){
        val connection=request(context,"mediaVideoJeu.php",mapOf(
            "systemeid" to clip.systemId.toString(),"jeuid" to clip.gameId.toString(),"media" to clip.kind))
        try{
            check(connection.responseCode==200)
            connection.inputStream.use{input->
                val length=connection.contentLengthLong
                file.outputStream().use{output->transfer(input,output,64L*1024*1024){bytes->
                    progress(if(length>0)(bytes*100/length).toInt().coerceIn(0,99) else null)
                }}
            }
            val retriever=android.media.MediaMetadataRetriever()
            try{
                retriever.setDataSource(file.path)
                require(retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)=="yes")
            }finally{retriever.release()}
        }finally{connection.disconnect()}
    }
}

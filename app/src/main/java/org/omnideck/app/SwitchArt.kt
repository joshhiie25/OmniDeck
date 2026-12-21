package org.omnideck.app

import android.util.JsonReader
import android.util.JsonToken
import java.net.URL

/** Índice de la eShop. Solo usa metadatos y direcciones públicas de imágenes. */
internal object SwitchArt {
    data class Entry(val title:String,val description:String?,val cover:String?,val banner:String?)
    private var byName:Map<String,Entry?>?=null

    @Synchronized fun find(rawTitle:String):Entry?{
        val index=byName ?: load().also{byName=it}
        return index[key(rawTitle)]
    }

    private fun key(title:String)=searchTitle(title).replace(Regex("""[™®©]"""),"").normalized().trim()

    private fun load():Map<String,Entry?>{
        val url=URL("https://raw.githubusercontent.com/blawar/titledb/master/US.en.json")
        val connection=(url.openConnection() as java.net.HttpURLConnection).apply{
            connectTimeout=8000
            readTimeout=15000
        }
        try{
            check(connection.responseCode==200)
            return connection.inputStream.bufferedReader().use{input->
                val index=mutableMapOf<String,Entry?>()
                JsonReader(input).use{reader->
                    reader.beginObject()
                    var count=0
                    while(reader.hasNext()){
                        check(++count<=150_000)
                        reader.nextName()
                        reader.beginObject()
                        var title:String?=null
                        var id:String?=null
                        var description:String?=null
                        var cover:String?=null
                        var banner:String?=null
                        while(reader.hasNext()){
                            val field=reader.nextName()
                            if(field !in setOf("name","id","description","iconUrl","bannerUrl") ||
                                reader.peek()!=JsonToken.STRING){
                                reader.skipValue()
                                continue
                            }
                            val value=reader.nextString()
                            when(field){
                                "name"->title=value
                                "id"->id=value
                                "description"->description=value.trim().take(1100).ifBlank{null}
                                "iconUrl"->cover=nintendoImage(value)
                                "bannerUrl"->banner=nintendoImage(value)
                            }
                        }
                        reader.endObject()
                        if(title!=null && id?.endsWith("000")==true){
                            val normalized=key(title)
                            val entry=Entry(title,description,cover,banner)
                            if(!index.containsKey(normalized))index[normalized]=entry
                            else if(index[normalized]?.title!=title)index[normalized]=null
                        }
                    }
                    reader.endObject()
                }
                index
            }
        }finally{connection.disconnect()}
    }

    private fun nintendoImage(url:String)=url.takeIf{it.startsWith("https://img-eshop.cdn.nintendo.net/i/")}
}

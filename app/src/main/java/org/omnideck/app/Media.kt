package org.omnideck.app

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.net.toUri
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.util.zip.CRC32

val platforms=mapOf("GB" to "Nintendo - Game Boy","GBC" to "Nintendo - Game Boy Color",
    "GBA" to "Nintendo - Game Boy Advance","NES" to "Nintendo - Nintendo Entertainment System",
    "SNES" to "Nintendo - Super Nintendo Entertainment System","NDS" to "Nintendo - Nintendo DS",
    "N64" to "Nintendo - Nintendo 64","MD" to "Sega - Mega Drive - Genesis","PS1" to "Sony - PlayStation",
    "PCE" to "NEC - PC Engine - TurboGrafx 16","LNX" to "Atari - Lynx",
    "NGP" to "SNK - Neo Geo Pocket","NGC" to "SNK - Neo Geo Pocket Color",
    "WS" to "Bandai - WonderSwan","WSC" to "Bandai - WonderSwan Color",
    "SMS" to "Sega - Master System - Mark III","GG" to "Sega - Game Gear",
    "32X" to "Sega - 32X","A26" to "Atari - 2600","A78" to "Atari - 7800",
    "MSX" to "Microsoft - MSX","COL" to "Coleco - ColecoVision")

/** Nombre sin etiquetas de ROM: «Super Mario Bros 3 (U) (PRG 1) [h2]» → «Super Mario Bros 3». */
fun prettyTitle(raw:String)=raw.replace(Regex("""\s*(\([^)]*\)|\[[^\]]*])"""),"").replace(Regex("\\s+")," ").trim().ifBlank{raw}

internal fun pspSearchTitle(title:String)=searchTitle(title)
    .replace(Regex("""(?i)\s+(?:español|espanol|spanish|castellano)$"""),"").trim()

data class Info(val title:String,val details:String,val image:String?,val logo:String?=null,val about:String?=null,val aboutSource:String?=null,val aboutLink:String?=null)
private val crcField=Regex("""\bcrc\s+([0-9a-fA-F]{8})\b""")
private val tagField=Regex("""^\s*(comment|name|genre|developer|releaseyear|publisher|region)\s+"([^"]+)"""")
fun readCatalog(lines:Sequence<String>, ids:Set<String>,rows:MutableMap<String,MutableMap<String,String>>) {
    val fields=mutableMapOf<String,String>()
    for(line in lines) {
        if(line.startsWith("game (")) fields.clear()
        val tag=tagField.find(line)
        if(tag!=null) fields[tag.groupValues[1]]=tag.groupValues[2]
        val crc=crcField.find(line)?.groupValues?.get(1)?.uppercase() ?: continue
        if(crc in ids) rows.getOrPut(crc){mutableMapOf()}.putAll(fields)
    }
}

private fun words(name:String):List<String> = name.normalized()
    .replace(Regex("""\[[^\]]*]|\([^)]*\)|\bv\d+(\.\d+)*\b|\b(espanol|spanish|english|es|usa|eur)\b""")," ")
    .split(Regex("[^a-z0-9]+")).filter{it.isNotBlank()}

class TitleIndex(lines:Sequence<String>) {
    private val titles=lines.mapNotNull { line ->
        if(line.trimStart().startsWith("name \"")) tagField.find(line)?.groupValues?.get(2) else null
    }.filter{" (" in it}.groupBy{it.substringBefore(" (")}
    private val compact=titles.keys.groupBy{words(it).joinToString("")}
    private val tokens=titles.keys.associateWith{words(it)}

    fun find(filename:String):String? {
        val input=words(filename)
        val key=input.joinToString("")
        if(key.length<5)return null
        val base=compact[key]?.singleOrNull()
            ?: (if(input.lastOrNull()=="1")compact[key.dropLast(1)]?.singleOrNull() else null)
            ?: (if(input.size>=4) tokens.filterValues { candidate ->
                candidate.size in input.size..input.size+2 && candidate.firstOrNull()==input.first() &&
                    candidate.lastOrNull()==input.last() && candidate.filter{it in input}==input &&
                    candidate.filter{it.first().isDigit()}==input.filter{it.first().isDigit()}
            }.keys.singleOrNull() else null)
            ?: return null
        return titles.getValue(base).minByOrNull {
            val region=when {
                "(Spain)" in it -> 0
                "(Europe)" in it -> 1
                "(USA" in it -> 2
                else -> 3
            }
            region*1000+it.length
        }
    }
}

class Media(private val context:Context) {
    private val dir=File(context.filesDir,"media").apply{mkdirs()}
    private val server="https://raw.githubusercontent.com"
    private fun download(url:String,out:File,limit:Int,png:Boolean=false) {
        if(out.isFile)return
        val tmp=File.createTempFile("omni", ".part",dir)
        try {
            val conn=URL(url).openConnection().apply {connectTimeout=6500;readTimeout=12000}
            conn.getInputStream().use { input ->
                tmp.outputStream().use { output ->
                    val buf=ByteArray(32768)
                    var total=0
                    while(true){
                        val n=input.read(buf)
                        if(n<0) break
                        total+=n
                        require(total<=limit)
                        output.write(buf,0,n)
                    }
                    require(total>32)
                }
            }
            if(png){
                val opts=BitmapFactory.Options().apply { inJustDecodeBounds=true }
                BitmapFactory.decodeFile(tmp.path,opts)
                require(opts.outWidth in 1..8192 && opts.outHeight in 1..8192)
            }
            check(tmp.renameTo(out))
        } finally { tmp.delete() }
    }

    fun cached(g:Game):Info?=runCatching {
        val json=JSONObject(File(dir,g.id+".json").readText())
        val art=File(dir,g.id+".png")
        val logo=File(dir,g.id+"-logo.png")
        Info(json.getString("title"),json.getString("details"),if(art.isFile) art.toUri().toString() else null,if(logo.isFile) logo.toUri().toString() else null,
            json.optString("providerSummary").ifBlank{null} ?: File(dir,g.id+".about").takeIf{it.isFile}?.readText(),
            if(json.optString("providerSummary").isNotBlank())json.optString("providerSource","IGDB") else null,
            json.optString("wikiArticle").ifBlank{null})
    }.getOrNull()

    /** Logotipo con las letras del título (Named_Logos de Libretro); si no existe se anota para no reintentar. */
    private fun logo(g:Game,urls:List<String>){
        val out=File(dir,g.id+"-logo.png"); val none=File(dir,g.id+"-logo.none")
        if(out.isFile)return
        val canSearchExtra=connected(context,ArtSource.SteamGridDB)
        val marker=if(canSearchExtra)File(dir,g.id+"-logo-sgdb.none") else none
        if(marker.isFile && System.currentTimeMillis()-marker.lastModified()<7L*24*60*60*1000)return
        if(urls.any{runCatching{download(it,out,3000000,true)}.isSuccess})return
        // shortcut: solo si el usuario conectó SteamGridDB; el marcador .none evita reintentar al añadir la clave después
        val extra=runCatching{sgdbLogos(context,prettyTitle(g.title))}.getOrDefault(emptyList())
        if(extra.none{runCatching{downloadImage(it,out)}.isSuccess}){marker.createNewFile();marker.setLastModified(System.currentTimeMillis())}
    }

    /** Nombre exacto del catálogo de Libretro para el juego, si ya se identificó. */
    fun catalogName(g:Game):String?=runCatching{JSONObject(File(dir,g.id+".json").readText()).optString("lr").ifBlank{null}}.getOrNull()

    private fun checksum(g:Game):String {
        val c=CRC32()
        context.contentResolver.openInputStream(g.location.toUri())!!.buffered().use { input ->
            // Los catálogos No-Intro calculan el CRC sin la cabecera iNES (NES) ni la de copiador (SNES).
            if(g.system=="NES" || g.system=="SNES"){
                input.mark(32)
                val head=ByteArray(16)
                val n=input.read(head)
                input.reset()
                val ines=g.system=="NES" && n==16 && head[0]=='N'.code.toByte() && head[1]=='E'.code.toByte() && head[2]=='S'.code.toByte() && head[3]==0x1A.toByte()
                if(ines) input.skip(16)
                else if(g.system=="SNES" && g.size%1024==512L) input.skip(512)
            }
            val buf=ByteArray(65536)
            var total=0L
            while(true) {
                val n=input.read(buf)
                if(n<0) break
                total+=n
                require(total<=536870912L)
                c.update(buf,0,n)
            }
        }
        return "%08X".format(c.value)
    }

    private val pspIndex by lazy{
        val file=File(dir,"PSP-redump.dat")
        download("$server/libretro/libretro-database/master/metadat/redump/Sony%20-%20PlayStation%20Portable.dat",file,16000000)
        file.useLines{TitleIndex(it)}
    }

    internal fun findCatalogName(g:Game,original:String):String? {
        catalogName(g)?.let{return it}
        if(g.system=="PSP")return runCatching{pspIndex.find(pspSearchTitle(original))}.getOrNull() ?: original
        val platform=platforms[g.system] ?: return original
        val file=File(dir,"${g.system}-no-intro.dat")
        return runCatching{
            download("$server/libretro/libretro-database/master/metadat/no-intro/"+Uri.encode(platform)+".dat",file,16000000)
            file.useLines{TitleIndex(it).find(original)}
        }.getOrNull() ?: original
    }

    internal fun findDescription(g:Game,title:String):Info?{
        val existing=cached(g)
        if(existing?.about!=null)return existing
        val facts=runCatching{igdbFacts(context,g,title)}.getOrNull()
        val nintendo=if(g.system=="NSW" && facts?.summary.isNullOrBlank())
            runCatching{SwitchArt.find(g.title) ?: SwitchArt.find(title)}.getOrNull() else null
        val summary=facts?.summary?.takeIf{it.isNotBlank()} ?: nintendo?.description
        val json=File(dir,g.id+".json")
        val wiki=if(summary==null && Hasheous.enabled(context) && (g.system in setOf("NSW","PS2","PSP") || g.system in titleLookupSystems))
            runCatching{Hasheous.byTitle(context,g,title)}.getOrNull() else null
        if(wiki!=null){
            val data=runCatching{JSONObject(json.readText())}.getOrElse{JSONObject()}
            json.writeText(data.put("title",existing?.title ?: wiki.title)
                .put("details",existing?.details.orEmpty()).put("wikiArticle",wiki.article).toString())
            File(dir,g.id+".about").writeText(wiki.description)
            val art=File(dir,g.id+".png")
            if(g.cover==null && !art.isFile && wiki.image!=null)runCatching{download(wiki.image,art,6000000,true)}
        }else if(summary!=null){
            val data=runCatching{JSONObject(json.readText())}.getOrElse{JSONObject()}
            json.writeText(data.put("title",existing?.title ?: prettyTitle(title))
                .put("details",existing?.details?.takeIf{it.isNotBlank()} ?: facts?.line.orEmpty())
                .put("providerSummary",summary.take(1400)).put("providerSource",if(nintendo!=null)"Nintendo eShop" else "IGDB").toString())
        }else{
            if(g.system in setOf("NSW","PS2","PSP") || g.system in arcadeSystems || g.system in titleLookupSystems || !Hasheous.enabled(context) ||
                runCatching{Hasheous.describe(context,g,dir)}.getOrNull()==null)return existing
            if(!json.isFile)json.writeText(JSONObject().put("title",prettyTitle(title)).put("details","").toString())
        }
        return cached(g)
    }

    internal suspend fun retrieve(games:List<Game>,progress:suspend (Int)->Unit,
        stage:suspend (Game?,String,String)->Boolean,
        background:suspend (Game,String?)->Boolean,emit:(String,Info)->Unit={_,_->}):Map<String,Info> {
        val result=mutableMapOf<String,Info>()
        var count=0
        val artSources=ArtSource.entries.filter{it!=ArtSource.Libretro && connected(context,it)}.sortedBy{it!=ArtSource.Nintendo}
        suspend fun fallback(g:Game,title:String){
            val art=File(dir,g.id+".png")
            val json=File(dir,g.id+".json")
            val catalog=if(g.system=="PSP"){
                if(!stage(g,"Buscando coincidencia","Redump"))return
                findCatalogName(g,g.title)
            }else catalogName(g)
            if(g.cover==null && !art.isFile){
                if(g.system in setOf("PS2","PSP") || g.system in titleLookupSystems){
                    if(!stage(g,"Portada","Libretro"))return
                    for(url in libretroUrls(g.system,catalog ?: g.title,ArtKind.Cover)){
                        if(runCatching{download(url,art,6000000,true)}.isSuccess)break
                    }
                }
                for(source in artSources){
                    if(art.isFile)break
                    if(source==ArtSource.Nintendo && g.system!="NSW")continue
                    if(!stage(g,"Portada",source.label))return
                    val options=runCatching{candidates(context,g,title,null,ArtKind.Cover,source)}
                        .getOrDefault(emptyList())
                    currentCoroutineContext().ensureActive()
                    if(options.take(2).any{runCatching{downloadImage(it.url,art)}.isSuccess})break
                }
                if(art.isFile && !json.isFile){
                    json.writeText(JSONObject().put("title",prettyTitle(title)).put("details","").toString())
                }
            }
            val logoFile=File(dir,g.id+"-logo.png")
            if(!logoFile.isFile){
                if(!stage(g,"Logo","Libretro y fuentes conectadas"))return
                val logoUrls=if(g.system in arcadeSystems)Arcade.urls(context,g.title,ArtKind.Cover,listOf("Named_Logos"),g.system=="NAOMI")
                    else if(g.system=="PSP")emptyList()
                    else libretroUrls(g.system,catalog ?: g.title,ArtKind.Cover)
                        .map{it.replace("/Named_Boxarts/","/Named_Logos/")}
                logo(g,logoUrls)
            }
            if(!background(g,null)){
                val target=File(dir,g.id+"-background.png")
                for(source in listOf(ArtSource.Libretro)+artSources){
                    if(target.isFile)break
                    if(source==ArtSource.Nintendo && g.system!="NSW")continue
                    if(!stage(g,"Fondo",source.label))return
                    val candidates=runCatching{candidates(context,g,title,catalog,ArtKind.Background,source)}
                        .getOrDefault(emptyList())
                    currentCoroutineContext().ensureActive()
                    if(candidates.take(2).any{runCatching{downloadImage(it.url,target)}.isSuccess})break
                }
                if(target.isFile)background(g,target.toUri().toString())
            }
            if(g.system=="NSW" || (g.system !in arcadeSystems && Hasheous.enabled(context)) || ArtSource.IGDB in artSources){
                if(!stage(g,"Descripción","Fuentes conectadas"))return
                findDescription(g,if(g.system=="PSP")pspSearchTitle(title) else title)
            }
            cached(g)?.let{result[g.id]=it;emit(g.id,it)}
        }
        for((system,group) in games.groupBy{it.system}.toList().sortedBy{it.first in arcadeSystems}) {
            if(system in arcadeSystems){
                val naomi=system=="NAOMI"
                // los sets de MAME/FBNeo se traducen a su título con el catálogo de Libretro (ver Arcade.kt)
                stage(null,"Catálogo de Arcade","Libretro")
                val arcadeCatalog=runCatching{Arcade.catalog(context,Arcade.sources[0])}.isSuccess
                for(g in group){
                    currentCoroutineContext().ensureActive()
                    progress(++count)
                    val json=File(dir,g.id+".json"); val art=File(dir,g.id+".png")
                    val logoDone=File(dir,g.id+"-logo.png").isFile || File(dir,g.id+"-logo.none").isFile
                    if(json.isFile && (art.isFile || g.cover!=null) && logoDone){fallback(g,cached(g)?.title ?: g.title);continue}
                    if(!stage(g,"Identificando el juego","Libretro"))continue
                    val title=if(arcadeCatalog)Arcade.title(context,g.title) else null
                    if(title==null){fallback(g,g.title);continue}
                    if(g.cover==null && !art.isFile){
                        if(!stage(g,"Portada","Libretro"))continue
                        for(u in Arcade.urls(context,g.title,ArtKind.Cover,naomi=naomi)){ if(runCatching{download(u,art,6000000,true)}.isSuccess)break }
                    }
                    if(!logoDone && !stage(g,"Logo","Libretro"))continue
                    logo(g,Arcade.urls(context,g.title,ArtKind.Cover,listOf("Named_Logos"),naomi))
                    json.writeText(JSONObject().put("title",title).put("details",listOfNotNull(Arcade.meta(context,g.title),systems.getValue(system)).joinToString("  ·  ")).toString())
                    cached(g)?.let{result[g.id]=it;emit(g.id,it)}
                    fallback(g,title)
                }
                continue
            }
            val platform=platforms[system]
            if(platform==null){
                for(g in group){progress(++count);fallback(g,g.title)}
                continue
            }
            val index=group.mapNotNull { g ->
                currentCoroutineContext().ensureActive()
                if(!stage(g,"Identificando el juego","Biblioteca local")){progress(++count);return@mapNotNull null}
                val item=runCatching {checksum(g) to g}.getOrNull()
                if(item==null){progress(++count);fallback(g,g.title)}
                item
            }
            val ids=index.map{it.first}.toSet()
            val rows=mutableMapOf<String,MutableMap<String,String>>()
            for(field in listOf("no-intro","genre","developer","releaseyear","publisher")){
                currentCoroutineContext().ensureActive()
                stage(null,"Catálogo de ${systems[system] ?: system} · "+when(field){
                    "no-intro" -> "títulos"
                    "genre" -> "géneros"
                    "developer" -> "desarrolladores"
                    "releaseyear" -> "años de lanzamiento"
                    else -> "editoras"
                },"Libretro")
                runCatching {
                    val file=File(dir,"$system-$field.dat")
                    download("$server/libretro/libretro-database/master/metadat/$field/"+Uri.encode(platform)+".dat",file,16000000)
                    file.useLines { readCatalog(it,ids,rows) }
                }
            }
            val guesses by lazy {
                runCatching { File(dir,"$system-no-intro.dat").useLines{ TitleIndex(it) } }.getOrNull()
            }
            for((crc,g) in index){
                currentCoroutineContext().ensureActive()
                progress(++count)
                if(!stage(g,"Buscando coincidencia","Libretro"))continue
                val row=rows[crc].orEmpty()
                val exact=row["name"] ?: row["comment"]
                val name=exact ?: guesses?.find(g.title) ?: run{fallback(g,g.title);null} ?: continue
                val title=if(exact==null)g.title else name.substringBefore(" (")
                val summary=if(exact==null) "Posible coincidencia · "+name.substringBefore(" (") else listOfNotNull(row["releaseyear"],row["genre"],row["developer"] ?: row["publisher"],row["region"]).joinToString("  ·  ")
                val art=File(dir,g.id+".png")
                if(g.cover==null && !art.isFile) {
                    if(!stage(g,"Portada","Libretro"))continue
                    val repo=platform.replace(' ','_')
                    val clean=name.map{if(it in "&*/:<>?\\|") '_' else it}.joinToString("")
                    runCatching {
                        download("$server/libretro-thumbnails/$repo/master/Named_Boxarts/"+Uri.encode(clean)+".png",art,6000000,true)
                    }
                }
                val repo=platform.replace(' ','_')
                val logoPending=!File(dir,g.id+"-logo.png").isFile && !File(dir,g.id+"-logo.none").isFile
                if(logoPending && !stage(g,"Logo","Libretro y fuentes conectadas"))continue
                logo(g,listOf("$server/libretro-thumbnails/$repo/master/Named_Logos/"+Uri.encode(name.map{if(it in "&*/:<>?\\|") '_' else it}.joinToString(""))+".png"))
                val json=File(dir,g.id+".json")
                val data=runCatching{JSONObject(json.readText())}.getOrElse{JSONObject()}
                json.writeText(data.put("title",title).put("details",summary).put("lr",name).toString())
                fallback(g,title)
            }
        }
        return result
    }
}

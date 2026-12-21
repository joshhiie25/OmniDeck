package org.omnideck.app

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Arcade: los archivos se llaman como el set de MAME/FBNeo («1941.zip») pero las imágenes de Libretro llevan el título
 * completo («1941 - Counter Attack (World).png»). Este catálogo traduce uno en otro con los DAT públicos de Libretro,
 * que se descargan una sola vez y se guardan en el dispositivo.
 */
internal object Arcade {
    class Source(val label: String, val dat: String, val repo: String)
    val sources = listOf(
        Source("mame", "metadat/mame/MAME.dat", "MAME"),
        Source("fbneo", "metadat/fbneo-split/FBNeo%20-%20Arcade%20Games.dat", "FBNeo_-_Arcade_Games"),
    )
    private const val RAW = "https://raw.githubusercontent.com/libretro"
    private val loaded = HashMap<String, Map<String, String>>()

    /** «set corto» (minúsculas) → título del catálogo, a partir del texto de un DAT clrmamepro. */
    fun parseDat(lines: Sequence<String>): Map<String, String> {
        val out = HashMap<String, String>()
        var name: String? = null
        val rom = Regex("""rom \( name (\S+?)\.zip""")
        for (raw in lines) {
            val line = raw.trim()
            if (line.startsWith("name \"") && line.endsWith("\"")) name = line.substring(6, line.length - 1)
            else if (line.startsWith("game (")) name = null
            else if (line.startsWith("rom (")) {
                val n = name
                val m = rom.find(line)
                if (n != null && m != null) out.putIfAbsent(m.groupValues[1].lowercase(), n)
            }
        }
        return out
    }

    /** «set corto» → «1990  ·  Capcom» (año y fabricante del DAT, cuando existen). */
    fun parseMeta(lines: Sequence<String>): Map<String, String> {
        val out = HashMap<String, String>()
        var year: String? = null; var maker: String? = null
        val rom = Regex("""rom \( name (\S+?)\.zip""")
        fun field(line: String, key: String) = if (line.startsWith("$key \"") && line.endsWith("\"")) line.substring(key.length + 2, line.length - 1) else null
        for (raw in lines) {
            val line = raw.trim()
            if (line.startsWith("game (")) { year = null; maker = null }
            field(line, "year")?.let { year = it }
            field(line, "manufacturer")?.let { maker = it }
            if (line.startsWith("rom (")) {
                val m = rom.find(line) ?: continue
                val text = listOfNotNull(year, maker).joinToString("  ·  ")
                if (text.isNotEmpty()) out.putIfAbsent(m.groupValues[1].lowercase(), text)
            }
        }
        return out
    }
    private val metas = HashMap<String, Map<String, String>>()
    /** Año y fabricante del set, si se conocen (usa los catálogos ya descargados). */
    @Synchronized fun meta(ctx: Context, stem: String): String? = sources.firstNotNullOfOrNull { s ->
        val file = File(ctx.filesDir, "arcade/${s.label}.dat")
        if (!file.isFile) null else metas.getOrPut(s.label) { file.useLines { parseMeta(it) } }[stem.lowercase()]
    }

    /** Nombres de archivo posibles en las miniaturas de Libretro para un título de catálogo. */
    fun thumbNames(title: String): List<String> = listOf(title.replace(": ", " - "), title)
        .map { t -> t.map { if (it in "&*/:<>?\\|\"") '_' else it }.joinToString("") }.distinct()

    private fun fetch(url: String, out: File) {
        out.parentFile?.mkdirs()
        val tmp = File.createTempFile("arc", ".part", out.parentFile)
        try {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 20000
            if (c.responseCode !in 200..299) throw HttpFailure(c.responseCode)
            c.inputStream.use { i -> tmp.outputStream().use { o ->
                val buf = ByteArray(65536); var total = 0
                while (true) { val n = i.read(buf); if (n < 0) break; total += n; require(total <= 16_000_000); o.write(buf, 0, n) }
            } }
            check(tmp.renameTo(out))
        } finally { tmp.delete() }
    }

    /** Catálogo (set → título) de [s]; lo descarga la primera vez. Lanza error si no hay conexión y no hay copia. */
    @Synchronized fun catalog(ctx: Context, s: Source): Map<String, String> {
        loaded[s.label]?.let { return it }
        val file = File(ctx.filesDir, "arcade/${s.label}.dat")
        if (!file.isFile) fetch("$RAW/libretro-database/master/${s.dat}", file)
        val map = file.useLines { parseDat(it) }
        if (map.isEmpty()) { file.delete(); error("Catálogo vacío") }
        loaded[s.label] = map
        return map
    }

    /** Direcciones de imagen candidatas (sin comprobar que existan) para el set [stem] de un juego arcade. */
    fun urls(ctx: Context, stem: String, kind: ArtKind, only: List<String>? = null, naomi:Boolean=false): List<String> {
        val dirs = only ?: if (kind == ArtKind.Cover) listOf("Named_Boxarts") else listOf("Named_Titles", "Named_Snaps")
        val out = LinkedHashSet<String>()
        for (s in sources) {
            val title = runCatching { catalog(ctx, s)[stem.lowercase()] }.getOrNull() ?: continue
            val repos=if(naomi)listOf("Sega_-_Naomi",s.repo) else listOf(s.repo)
            for (repo in repos) for (n in thumbNames(title)) for (d in dirs)
                out += "https://raw.githubusercontent.com/libretro-thumbnails/$repo/master/$d/" + URLEncoder.encode(n, "UTF-8").replace("+", "%20") + ".png"
        }
        return out.toList()
    }

    /** Título legible del catálogo para el set [stem] («1941: Counter Attack»), si se conoce. */
    fun title(ctx: Context, stem: String): String? = sources.firstNotNullOfOrNull { s ->
        runCatching { catalog(ctx, s)[stem.lowercase()] }.getOrNull()
    }?.substringBefore(" (")

    /** Tamaño de la imagen si existe, o null. */
    private fun probe(url: String): Long? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "HEAD"; c.connectTimeout = 6000; c.readTimeout = 8000
        try { if (c.responseCode == 200) c.contentLengthLong else null } finally { c.disconnect() }
    }.getOrNull()

    /** Imágenes que existen de verdad, sin repetir: una variante por carpeta y catálogo, y se descartan las de igual tamaño. */
    fun existing(ctx: Context, stem: String, kind: ArtKind, naomi:Boolean=false): List<String> {
        if(naomi)return urls(ctx,stem,kind,naomi=true).mapNotNull{url->probe(url)?.let{it to url}}
            .distinctBy{it.first}.map{it.second}
        val dirs = if (kind == ArtKind.Cover) listOf("Named_Boxarts") else listOf("Named_Titles", "Named_Snaps")
        val found = LinkedHashMap<Long, String>()
        for (s in sources) {
            val title = runCatching { catalog(ctx, s)[stem.lowercase()] }.getOrNull() ?: continue
            for (d in dirs) for (n in thumbNames(title)) {
                val u = "https://raw.githubusercontent.com/libretro-thumbnails/${s.repo}/master/$d/" + URLEncoder.encode(n, "UTF-8").replace("+", "%20") + ".png"
                val size = probe(u) ?: continue
                found.putIfAbsent(size, u); break
            }
        }
        return found.values.toList()
    }
}

package org.omnideck.app

import android.content.Context
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Qué imagen se busca para un juego. */
enum class ArtKind(val label: String) { Cover("Portada"), Background("Fondo") }

/** Servicios de imágenes e información. Libretro no necesita cuenta y es el último recurso en «Automática». */
enum class ArtSource(val id: String, val label: String) {
    SteamGridDB("sgdb", "SteamGridDB"), IGDB("igdb", "IGDB"), TheGamesDB("tgdb", "TheGamesDB"), Libretro("lr", "Libretro"), Nintendo("nintendo","Nintendo eShop")
}

class Candidate(val url: String, val source: ArtSource)
class KeyCheck(val ok: Boolean, val message: String)

private fun enc(v: String) = URLEncoder.encode(v, "UTF-8").replace("+", "%20")
class HttpFailure(val code: Int) : java.io.IOException("HTTP $code")

private fun call(url: String, method: String, body: String?, headers: Map<String, String>, limit: Int = 2_000_000): String {
    require(url.startsWith("https://")) { "Solo HTTPS" }
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.requestMethod = method; c.connectTimeout = 8000; c.readTimeout = 15000
        c.setRequestProperty("Accept", "application/json")
        for ((k, v) in headers) c.setRequestProperty(k, v)
        if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toByteArray()) } }
        if (c.responseCode !in 200..299) throw HttpFailure(c.responseCode)
        return c.inputStream.use { s ->
            val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(16384); var total = 0
            while (true) { val n = s.read(buf); if (n < 0) break; total += n; require(total <= limit); out.write(buf, 0, n) }
            out.toString("UTF-8")
        }
    } finally { c.disconnect() }
}
private fun get(url: String, headers: Map<String, String> = emptyMap()) = call(url, "GET", null, headers)

fun failText(e: Throwable) = when {
    e is HttpFailure && (e.code == 401 || e.code == 403) -> "El servicio rechazó la clave."
    e is HttpFailure && e.code == 429 -> "Límite de consultas alcanzado; prueba más tarde."
    e is HttpFailure -> "El servicio respondió ${e.code}."
    else -> "Sin conexión o respuesta no válida."
}

// ---------- analizadores de respuestas (puros, con pruebas) ----------

fun sgdbGameId(json: String): Int? = JSONObject(json).optJSONArray("data")?.optJSONObject(0)?.optInt("id")?.takeIf { it > 0 }
fun sgdbUrls(json: String, max: Int = 8): List<String> = JSONObject(json).optJSONArray("data").urls { it.optString("url") }.take(max)

fun tgdbIds(json: String): List<Int> = JSONObject(json).optJSONObject("data")?.optJSONArray("games")
    .let { a -> (0 until (a?.length() ?: 0)).mapNotNull { a!!.optJSONObject(it)?.optInt("id")?.takeIf { id -> id > 0 } } }

fun tgdbImages(json: String, kind: ArtKind, max: Int = 8): List<String> {
    val data = JSONObject(json).optJSONObject("data") ?: return emptyList()
    val base = data.optJSONObject("base_url")?.optString("original").orEmpty()
    if (base.isEmpty()) return emptyList()
    val images = data.optJSONObject("images") ?: return emptyList()
    val out = mutableListOf<String>()
    for (gameId in images.keys()) {
        val list = images.optJSONArray(gameId) ?: continue
        for (i in 0 until list.length()) {
            val img = list.optJSONObject(i) ?: continue
            val type = img.optString("type"); val side = img.optString("side")
            val wanted = if (kind == ArtKind.Cover) type == "boxart" && side != "back" else type == "fanart" || type == "screenshot"
            if (wanted && img.optString("filename").isNotEmpty()) out += base + img.optString("filename")
        }
    }
    return out.sortedBy { if ("front" in it) 0 else 1 }.take(max)
}

class IgdbGame(val name: String, val summary: String?, val year: String?, val genres: List<String>,
               val cover: String?, val artworks: List<String>, val screenshots: List<String>)

fun igdbParse(json: String): List<IgdbGame> {
    val a = JSONArray(json)
    return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { g ->
        fun ids(key: String) = g.optJSONArray(key).urls { it.optString("image_id") }
        IgdbGame(g.optString("name"), g.optString("summary").ifBlank { null },
            g.optLong("first_release_date", 0).takeIf { it > 0 }?.let { java.time.Instant.ofEpochSecond(it).atZone(java.time.ZoneOffset.UTC).year.toString() },
            g.optJSONArray("genres").urls { it.optString("name") },
            g.optJSONObject("cover")?.optString("image_id")?.ifBlank { null },
            ids("artworks"), ids("screenshots"))
    }
}
private const val IGDB_IMG = "https://images.igdb.com/igdb/image/upload/"
fun igdbCoverUrl(id: String) = IGDB_IMG + "t_cover_big/$id.jpg"
fun igdbBackgroundUrl(id: String) = IGDB_IMG + "t_1080p/$id.jpg"

private fun JSONArray?.urls(pick: (JSONObject) -> String): List<String> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it)?.let(pick)?.takeIf { s -> s.isNotBlank() } }

/** «Nombre del juego (USA) [!]» → «Nombre del juego», para buscar en los servicios. */
fun searchTitle(raw: String) = raw.replace(Regex("""\[[^]]*]|\([^)]*\)"""), " ").replace('_', ' ').replace(Regex("\\s+"), " ").trim()

// ---------- consultas ----------

private val tgdbPlatform = mapOf("GB" to 4, "GBC" to 41, "GBA" to 5, "NES" to 7, "SNES" to 6, "NDS" to 8, "N64" to 3, "MD" to 36, "PS1" to 10, "PS2" to 11, "PSP" to 13,
    "PCE" to 34, "LNX" to 4924, "NGP" to 4922, "NGC" to 4923, "WS" to 4925, "WSC" to 4926, "NSW" to 4971, "WIIU" to 38, "ARC" to 23)
private val igdbPlatform = mapOf("GB" to 33, "GBC" to 22, "GBA" to 24, "NES" to 18, "SNES" to 19, "NDS" to 20, "N64" to 4, "MD" to 29, "PS1" to 7, "PS2" to 8, "PSP" to 38,
    "PCE" to 86, "LNX" to 61, "NGP" to 119, "NGC" to 120, "WS" to 57, "WSC" to 123, "NSW" to 130, "WIIU" to 41, "ARC" to 52,
    "GC" to 21, "WII" to 5, "3DS" to 37, "DC" to 23, "SAT" to 32, "VITA" to 46,
    "SMS" to 64, "GG" to 35)

private fun secret(c: Context, k: String) = Secrets.get(c, k)
fun connected(c: Context, s: ArtSource) = when (s) {
    ArtSource.SteamGridDB -> secret(c, Secrets.SGDB) != null
    ArtSource.TheGamesDB -> secret(c, Secrets.TGDB) != null
    ArtSource.IGDB -> secret(c, Secrets.IGDB_ID) != null && secret(c, Secrets.IGDB_SECRET) != null
    ArtSource.Nintendo -> true
    ArtSource.Libretro -> true // sin cuenta; el interruptor de Ajustes solo controla la descarga automática
}

private var igdbToken: Pair<String, Long>? = null
private fun igdbAuth(c: Context): String {
    igdbToken?.let { if (System.currentTimeMillis() < it.second) return it.first }
    val id = secret(c, Secrets.IGDB_ID) ?: error("IGDB sin configurar")
    val sec = secret(c, Secrets.IGDB_SECRET) ?: error("IGDB sin configurar")
    val r = JSONObject(call("https://id.twitch.tv/oauth2/token", "POST", "client_id=${enc(id)}&client_secret=${enc(sec)}&grant_type=client_credentials",
        mapOf("Content-Type" to "application/x-www-form-urlencoded")))
    val t = r.getString("access_token")
    igdbToken = t to System.currentTimeMillis() + (r.optLong("expires_in", 3600) - 120) * 1000
    return t
}
private fun igdbSearch(c: Context, title: String, system: String): List<IgdbGame> {
    val q = "search \"${title.replace("\"", " ")}\"; fields name,summary,first_release_date,genres.name,cover.image_id,artworks.image_id,screenshots.image_id;" +
        (igdbPlatform[system]?.let { " where platforms = ($it);" } ?: "") + " limit 5;"
    val id = secret(c, Secrets.IGDB_ID)!!
    return igdbParse(call("https://api.igdb.com/v4/games", "POST", q,
        mapOf("Client-ID" to id, "Authorization" to "Bearer " + igdbAuth(c), "Content-Type" to "text/plain")))
}

private const val LR = "https://raw.githubusercontent.com/libretro-thumbnails/"
private val lrFolder = mapOf("GB" to "Nintendo_-_Game_Boy", "GBC" to "Nintendo_-_Game_Boy_Color", "GBA" to "Nintendo_-_Game_Boy_Advance",
    "NES" to "Nintendo_-_Nintendo_Entertainment_System", "SNES" to "Nintendo_-_Super_Nintendo_Entertainment_System",
    "NDS" to "Nintendo_-_Nintendo_DS", "N64" to "Nintendo_-_Nintendo_64", "MD" to "Sega_-_Mega_Drive_-_Genesis", "PS1" to "Sony_-_PlayStation", "PS2" to "Sony_-_PlayStation_2", "PSP" to "Sony_-_PlayStation_Portable",
    "PCE" to "NEC_-_PC_Engine_-_TurboGrafx_16", "LNX" to "Atari_-_Lynx", "NGP" to "SNK_-_Neo_Geo_Pocket", "NGC" to "SNK_-_Neo_Geo_Pocket_Color",
    "WS" to "Bandai_-_WonderSwan", "WSC" to "Bandai_-_WonderSwan_Color",
    "GC" to "Nintendo_-_GameCube", "WII" to "Nintendo_-_Wii",
    "3DS" to "Nintendo_-_Nintendo_3DS", "DC" to "Sega_-_Dreamcast",
    "SAT" to "Sega_-_Saturn", "VITA" to "Sony_-_PlayStation_Vita",
    "SMS" to "Sega_-_Master_System_-_Mark_III", "GG" to "Sega_-_Game_Gear",
    "SCD" to "Sega_-_Mega-CD_-_Sega_CD", "PCECD" to "NEC_-_PC_Engine_CD_-_TurboGrafx-CD",
    "32X" to "Sega_-_32X", "A26" to "Atari_-_2600", "A78" to "Atari_-_7800",
    "MSX" to "Microsoft_-_MSX", "COL" to "Coleco_-_ColecoVision")

internal val titleLookupSystems=setOf("GC","WII","3DS","DC","SAT","VITA","SCD","PCECD")

/** Miniaturas de Libretro para el nombre de catálogo exacto del juego (se conoce tras «Portadas e información»). */
fun libretroUrls(system: String, catalogName: String?, kind: ArtKind): List<String> {
    val folder = lrFolder[system] ?: return emptyList()
    val name = catalogName?.map { if (it in "&*/:<>?\\|") '_' else it }?.joinToString("") ?: return emptyList()
    val dirs = if (kind == ArtKind.Cover) listOf("Named_Boxarts") else listOf("Named_Titles", "Named_Snaps")
    val names=when {
        system=="PSP" && kind==ArtKind.Cover -> {
            val base=name.substringBefore(" (")
            val alternate=name.replace("(USA)","(Europe)").replace("(Europe, Australia)","(Europe)")
            listOf(name,alternate,"$base (USA)","$base (Europe)").distinct()
        }
        system=="PS2" && '(' !in name -> listOf(name,"$name (USA)","$name (Europe)")
        system in titleLookupSystems -> {
            val base=name.substringBefore(" (").substringBefore(" [").trim()
            listOf(name,"$base (USA)","$base (Europe)","$base (Japan)","$base (World)",base).distinct()
        }
        else -> listOf(name)
    }
    return names.flatMap{candidate->dirs.map{"$LR$folder/master/$it/${enc(candidate)}.png"}}
}

/** Logotipos (letras del título) de SteamGridDB; vacío sin clave o sin coincidencia. */
fun sgdbLogos(c: Context, title: String): List<String> {
    val h = mapOf("Authorization" to "Bearer " + (secret(c, Secrets.SGDB) ?: return emptyList()))
    val id = sgdbGameId(get("https://www.steamgriddb.com/api/v2/search/autocomplete/" + enc(searchTitle(title)), h)) ?: return emptyList()
    return sgdbUrls(get("https://www.steamgriddb.com/api/v2/logos/game/$id?types=static", h), 3)
}

/** Candidatos de [source] para un juego. Vacío si no hay clave o el servicio no lo encuentra; los errores de red se propagan. */
fun candidates(c: Context, game: Game, title: String, catalog: String?, kind: ArtKind, source: ArtSource): List<Candidate> {
    val term = if(game.system=="PSP")pspSearchTitle(title) else searchTitle(title)
    val urls: List<String> = when (source) {
        ArtSource.Nintendo -> if(game.system!="NSW")emptyList() else {
            val entry=SwitchArt.find(game.title) ?: SwitchArt.find(title)
            listOfNotNull(if(kind==ArtKind.Cover)entry?.cover else entry?.banner)
        }
        ArtSource.Libretro -> if (game.system in arcadeSystems)
            Arcade.run { catalog(c, sources[0]); existing(c, game.title, kind, game.system=="NAOMI") } // sin catálogo ni red: propaga el error
        else libretroUrls(game.system, catalog ?: game.title, kind)
        ArtSource.SteamGridDB -> {
            val h = mapOf("Authorization" to "Bearer " + (secret(c, Secrets.SGDB) ?: return emptyList()))
            val id = sgdbGameId(get("https://www.steamgriddb.com/api/v2/search/autocomplete/" + enc(term), h)) ?: return emptyList()
            if (kind == ArtKind.Cover) sgdbUrls(get("https://www.steamgriddb.com/api/v2/grids/game/$id?dimensions=600x900,342x482&types=static", h))
            else sgdbUrls(get("https://www.steamgriddb.com/api/v2/heroes/game/$id?types=static", h))
        }
        ArtSource.TheGamesDB -> {
            val key = secret(c, Secrets.TGDB) ?: return emptyList()
            val plat = tgdbPlatform[game.system]?.let { "&filter%5Bplatform%5D=$it" }.orEmpty()
            val ids = tgdbIds(get("https://api.thegamesdb.net/v1/Games/ByGameName?apikey=${enc(key)}&name=${enc(term)}$plat")).take(2)
            if (ids.isEmpty()) emptyList()
            else tgdbImages(get("https://api.thegamesdb.net/v1/Games/Images?apikey=${enc(key)}&games_id=${ids.joinToString(",")}"), kind)
        }
        ArtSource.IGDB -> {
            if (!connected(c, source)) return emptyList()
            val g = igdbSearch(c, term, game.system).firstOrNull() ?: return emptyList()
            if (kind == ArtKind.Cover) listOfNotNull(g.cover?.let(::igdbCoverUrl))
            else (g.artworks + g.screenshots).take(6).map(::igdbBackgroundUrl)
        }
    }
    return urls.map { Candidate(it, source) }
}

class GameFacts(val summary: String?, val line: String)
/** Resumen e información de IGDB para el título. */
fun igdbFacts(c: Context, game: Game, title: String): GameFacts? {
    if (!connected(c, ArtSource.IGDB)) return null
    val g = igdbSearch(c, searchTitle(title), game.system).firstOrNull() ?: return null
    return GameFacts(g.summary, listOfNotNull(g.year, g.genres.takeIf { it.isNotEmpty() }?.joinToString(", ")).joinToString(" · "))
}

fun checkTgdb(key: String) = runCatching {
    val r = JSONObject(get("https://api.thegamesdb.net/v1/Platforms?apikey=${enc(key)}"))
    val left = r.optInt("remaining_monthly_allowance", -1)
    KeyCheck(true, "Clave válida" + if (left >= 0) " · consultas restantes este mes: $left" else "")
}.getOrElse { KeyCheck(false, failText(it)) }

fun checkSgdb(key: String) = runCatching {
    get("https://www.steamgriddb.com/api/v2/search/autocomplete/mario", mapOf("Authorization" to "Bearer $key"))
    KeyCheck(true, "Clave válida")
}.getOrElse { KeyCheck(false, failText(it)) }

fun checkIgdb(id: String, secret: String) = runCatching {
    val r = JSONObject(call("https://id.twitch.tv/oauth2/token", "POST", "client_id=${enc(id)}&client_secret=${enc(secret)}&grant_type=client_credentials",
        mapOf("Content-Type" to "application/x-www-form-urlencoded")))
    require(r.optString("access_token").isNotEmpty())
    KeyCheck(true, "Credenciales válidas")
}.getOrElse { KeyCheck(false, if (it is HttpFailure && it.code in 400..403) "Client ID o Client Secret incorrectos." else failText(it)) }

/** Inicia sesión en RetroAchievements. La contraseña solo viaja en el cuerpo de la petición; se guarda el token, no la contraseña. */
class RaLogin(val ok: Boolean, val message: String, val user: String? = null, val token: String? = null)
fun raLogin(user: String, password: String) = runCatching {
    val r = JSONObject(call("https://retroachievements.org/dorequest.php", "POST", "r=login2&u=${enc(user)}&p=${enc(password)}",
        mapOf("Content-Type" to "application/x-www-form-urlencoded", "User-Agent" to "OmniDeck")))
    if (r.optBoolean("Success") && r.optString("Token").isNotEmpty())
        RaLogin(true, "Sesión iniciada como ${r.optString("User", user)}", r.optString("User", user), r.getString("Token"))
    else RaLogin(false, "Usuario o contraseña incorrectos.")
}.getOrElse { RaLogin(false, failText(it)) }

// ---------- descarga de imágenes ----------

private val imageHosts = listOf("raw.githubusercontent.com", "steamgriddb.com", "thegamesdb.net", "images.igdb.com", "img-eshop.cdn.nintendo.net")
fun allowedImageUrl(u: String) = runCatching {
    val url = URL(u); url.protocol == "https" && imageHosts.any { url.host == it || url.host.endsWith(".$it") }
}.getOrDefault(false)

/** Descarga una imagen de un servicio conocido (HTTPS, máx. 8 MB, dimensiones razonables) a [out]. */
fun downloadImage(url: String, out: File) {
    require(allowedImageUrl(url)) { "Origen no permitido" }
    out.parentFile?.mkdirs()
    val tmp = File.createTempFile("art", ".part", out.parentFile)
    try {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000; conn.readTimeout = 15000
        if (conn.responseCode !in 200..299) throw HttpFailure(conn.responseCode)
        conn.inputStream.use { i -> tmp.outputStream().use { o ->
            val buf = ByteArray(32768); var total = 0
            while (true) { val n = i.read(buf); if (n < 0) break; total += n; require(total <= 8_388_608); o.write(buf, 0, n) }
        } }
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(tmp.path, b)
        require(b.outWidth in 16..8192 && b.outHeight in 16..8192) { "Imagen no válida" }
        check(tmp.renameTo(out) || run { out.delete(); tmp.renameTo(out) })
    } finally { tmp.delete() }
}

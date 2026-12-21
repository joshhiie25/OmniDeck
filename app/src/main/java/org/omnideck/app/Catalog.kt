package org.omnideck.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.text.Normalizer

val systems = linkedMapOf("GB" to "Game Boy", "GBC" to "Game Boy Color", "GBA" to "Game Boy Advance",
    "NES" to "NES", "SNES" to "Super Nintendo", "NDS" to "Nintendo DS", "N64" to "Nintendo 64",
    "MD" to "Mega Drive","PS1" to "PlayStation","PS2" to "PlayStation 2","PSP" to "PlayStation Portable","PCE" to "PC Engine","LNX" to "Atari Lynx",
    "NGP" to "Neo Geo Pocket","NGC" to "Neo Geo Pocket Color","WS" to "WonderSwan","WSC" to "WonderSwan Color",
    "NSW" to "Nintendo Switch","WIIU" to "Nintendo Wii U","ARC" to "Arcade",
    "GC" to "Nintendo GameCube","WII" to "Nintendo Wii","3DS" to "Nintendo 3DS","DC" to "Sega Dreamcast",
    "SAT" to "Sega Saturn","VITA" to "PlayStation Vita",
    "SMS" to "Sega Master System","GG" to "Sega Game Gear","NAOMI" to "Sega Naomi",
    "SCD" to "Sega CD","PCECD" to "PC Engine CD","AW" to "Sammy Atomiswave",
    "32X" to "Sega 32X","A26" to "Atari 2600","RPG" to "EasyRPG",
    "A78" to "Atari 7800","MSX" to "MSX","COL" to "ColecoVision")

internal val arcadeSystems=setOf("ARC","NAOMI","AW")

fun systemFor(name: String) = when (name.substringAfterLast('.', "").lowercase()) {
    "gb" -> "GB"
    "gbc" -> "GBC"
    "gba" -> "GBA"
    "nes" -> "NES"
    "sfc", "smc" -> "SNES"
    "nds" -> "NDS"
    "n64", "z64", "v64" -> "N64"
    "pce" -> "PCE"
    "lnx" -> "LNX"
    "ngp" -> "NGP"
    "ngc" -> "NGC"
    "ws" -> "WS"
    "wsc" -> "WSC"
    "md", "gen" -> "MD"
    "nsp", "xci", "nro" -> "NSW"
    "wua", "wud", "wux", "wuhb", "rpx" -> "WIIU"
    "gcm" -> "GC"
    "wbfs", "wad" -> "WII"
    "3ds", "cci", "cxi", "3dsx" -> "3DS"
    "cdi", "gdi" -> "DC"
    "psvita", "vpk" -> "VITA"
    "sms" -> "SMS"
    "gg" -> "GG"
    "32x" -> "32X"
    "a26" -> "A26"
    "a78" -> "A78"
    "mx1", "mx2" -> "MSX"
    "col" -> "COL"
    "ldb" -> "RPG".takeIf{name.equals("RPG_RT.ldb",ignoreCase=true)}
    else -> null
}

/** Sistema que sugiere el nombre de una carpeta (nes, snes, megadrive, genesis...); null si no lo reconoce. */
fun systemForFolder(name: String): String? = when (name.lowercase().trim()) {
    "nes", "famicom", "fc" -> "NES"
    "snes", "sfc", "superfamicom", "supernintendo" -> "SNES"
    "megadrive", "genesis", "md", "mega drive" -> "MD"
    "psx", "ps1", "playstation", "psone", "sonyplaystation" -> "PS1"
    "psp", "playstation portable", "playstationportable", "sony psp", "sony - playstation portable" -> "PSP"
    "ps2", "playstation2", "playstation 2", "sony playstation 2", "sony - playstation 2" -> "PS2"
    "gba", "gameboyadvance" -> "GBA"
    "n64", "nintendo64" -> "N64"
    "gc", "gamecube", "nintendo gamecube", "nintendo - gamecube" -> "GC"
    "wii", "nintendo wii", "nintendo - wii" -> "WII"
    "3ds", "n3ds", "nintendo 3ds", "nintendo - nintendo 3ds" -> "3DS"
    "dc", "dreamcast", "sega dreamcast", "sega - dreamcast" -> "DC"
    "sat", "saturn", "segasaturn", "sega saturn", "sega - saturn" -> "SAT"
    "vita", "psvita", "playstation vita", "sony - playstation vita" -> "VITA"
    "sms", "mastersystem", "master system", "sega master system", "sega - master system - mark iii" -> "SMS"
    "gg", "gamegear", "game gear", "sega game gear", "sega - game gear" -> "GG"
    "naomi", "sega naomi", "sega - naomi" -> "NAOMI"
    "segacd", "sega cd", "scd", "megacd", "mega cd", "mega-cd", "sega - mega-cd - sega cd" -> "SCD"
    "pcecd", "pcenginecd", "pc engine cd", "pc engine cd-rom2", "tgcd", "turbografxcd", "turbografx-cd",
    "nec - pc engine cd - turbografx-cd" -> "PCECD"
    "aw", "atomiswave", "sammy atomiswave", "sammy - atomiswave" -> "AW"
    "32x", "sega32x", "sega 32x", "sega - 32x" -> "32X"
    "a26", "atari2600", "atari 2600", "atari - 2600" -> "A26"
    "a78", "atari7800", "atari 7800", "atari - 7800" -> "A78"
    "msx", "msx1", "msx2", "microsoft - msx", "microsoft - msx2" -> "MSX"
    "col", "coleco", "colecovision", "coleco - colecovision" -> "COL"
    "easyrpg", "rpgmaker", "rpg maker 2000", "rpg maker 2003" -> "RPG"
    "pce", "pcengine", "tg16", "turbografx16" -> "PCE"
    "mame", "mame2003", "mame2010", "fbneo", "fba", "neogeo", "arcade" -> "ARC"
    else -> null
}

/** Sistema de un archivo: por extensión y, para ZIP (y .bin de Mega Drive), por la carpeta que lo contiene. */
fun systemFor(name: String, folderHint: String?): String? = systemFor(name) ?: when (name.substringAfterLast('.', "").lowercase()) {
    "zip", "7z" -> folderHint.takeIf {
        val stem=name.substringBeforeLast('.').lowercase()
        val bootArchive=stem=="neogeo" || it in arcadeSystems && stem=="awbios" ||
            it=="NAOMI" && stem in setOf("naomi","naomi2","naomigd","hod2bios","f355bios","f355dlx","airlbios")
        !bootArchive && if(name.endsWith(".7z",true))it in arcadeSystems
        else it !in setOf("PS1","PS2","GC","WII","3DS","DC","SAT","VITA","SCD","PCECD")
    }
    // Los discos de PlayStation solo se reconocen dentro de una carpeta psx/ps1; el .bin suelto no (se juega desde su .cue).
    "cue" -> folderHint.takeIf { it in setOf("PS1","PS2","DC","SAT","SCD","PCECD") }
    "img" -> folderHint.takeIf { it in setOf("PS1","PS2") }
    "iso" -> folderHint.takeIf { it in setOf("PS1","PS2","PSP","GC","WII","SCD") }
    "chd" -> folderHint.takeIf { it in setOf("PS1","PS2","PSP","DC","SAT","SCD","PCECD") }
    "rvz", "wia", "gcz" -> folderHint.takeIf { it=="GC" || it=="WII" }
    "pbp" -> folderHint.takeIf { it in setOf("PS1","PSP") }
    "cso" -> folderHint.takeIf { it in setOf("PS2","PSP") }
    "zso" -> folderHint.takeIf { it=="PSP" }
    "gz" -> folderHint.takeIf { it=="PS2" }
    "bin" -> folderHint.takeIf { it in setOf("MD","32X","A26","A78") }
    "rom" -> folderHint.takeIf { it in setOf("MSX","A78","COL") }
    "dsk" -> folderHint.takeIf { it=="MSX" }
    "smd" -> folderHint.takeIf { it=="MD" }
    else -> null
}

/** Si los bytes son un ZIP devuelve su primera ROM; si no, los mismos bytes. */
fun romFromZip(bytes: ByteArray, max: Int = 33554432): ByteArray {
    val zip = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() && bytes[2].toInt() == 3 && bytes[3].toInt() == 4
    if (!zip) return bytes
    java.util.zip.ZipInputStream(bytes.inputStream()).use { z ->
        while (true) {
            val e = z.nextEntry ?: break
            if (e.isDirectory || e.name.substringAfterLast('.', "").lowercase() in setOf("txt", "nfo", "png", "jpg", "xml", "ini")) continue
            return z.readCart(max)
        }
    }
    error("El ZIP no contiene una ROM")
}

val demoTitles = listOf("Neon Drift", "Sol de Ámbar", "Marea", "Órbita", "Brote", "Nimbo")
val genres = listOf("Carreras", "Plataformas", "Exploración", "Supervivencia", "Recolección", "Vuelo")
val guides = listOf(
    "Mueve el coche a izquierda y derecha para esquivar 12 obstáculos. El ritmo sube a mitad de carrera.",
    "Pulsa A para saltar las rocas. Calcula bien el momento y supera 12 saltos para alcanzar la cima.",
    "Sube y baja por el arrecife. Recoge 12 estrellas de mar. Puedes dejar pasar las que estén lejos.",
    "Flota en las cuatro direcciones y evita 12 meteoritos. Acércate al lado izquierdo para ganar tiempo.",
    "Muévete de lado a lado y atrapa 12 semillas luminosas antes de que toquen el suelo.",
    "Pilota con arriba y abajo. Esquiva 12 tormentas para completar el vuelo."
)

/** Sistemas con núcleo Libretro integrado en OmniDeck. */
val internalSystems = setOf("GB", "GBC", "GBA", "NES", "SNES", "MD", "PS1", "SMS", "GG")
fun coreName(system: String) = when (system) { "GBA" -> "mGBA"; "NES" -> "FCEUmm"; "SNES" -> "bsnes"; "MD" -> "ClownMDEmu"; "PS1" -> "PCSX ReARMed"; "SMS","GG" -> "SMS Plus GX"; else -> "Gearboy" }

@Entity(tableName = "games")
data class Game(
    @PrimaryKey val id: String, val title: String, val system: String, val location: String,
    val demo: Int = -1, val cover: String? = null, val size: Long = 0,
    val favorite: Boolean = false, val played: Long = 0, val available: Boolean = true
) {
    val internal get() = system in internalSystems
    val kind get() = if (demo >= 0) genres[demo] else systems.getValue(system)
}

@Dao
abstract class Games {
    @Query("SELECT * FROM games WHERE available = 1 ORDER BY demo, title COLLATE NOCASE")
    abstract fun all(): Flow<List<Game>>
    @Query("SELECT * FROM games WHERE id=:id") abstract suspend fun find(id: String): Game?
    @Query("UPDATE games SET favorite = NOT favorite WHERE id=:id") abstract suspend fun star(id: String)
    @Query("UPDATE games SET played=:time WHERE id=:id") abstract suspend fun played(id: String, time: Long)
    @Query("UPDATE games SET available=0 WHERE demo < 0") abstract suspend fun deactivate()
    @Query("UPDATE games SET available=0 WHERE demo >= 0") abstract suspend fun deactivateDemos()
    @Upsert abstract suspend fun put(g: Game)
    @Transaction
    open suspend fun refresh(entries: List<Game>, demos: Boolean) {
        if (demos) deactivateDemos() else deactivate()
        for (g in entries) {
            val old = find(g.id)
            put(g.copy(favorite=old?.favorite ?: false, played=old?.played ?: 0))
        }
    }
}

@Database(entities=[Game::class], version=1)
abstract class Catalog : RoomDatabase() {
    abstract fun games(): Games
    companion object {
        const val FILE_NAME="library.db"
        private var db: Catalog? = null
        @Synchronized fun dao(context: Context) =
            (db ?: Room.databaseBuilder(context.applicationContext, Catalog::class.java, FILE_NAME)
                .build().also { db=it }).games()
    }
}

class SearchIndex(games:List<Game>){
    private val titles=games.associate{it.id to it.title.normalized()}
    private val names=systems.mapValues{it.value.normalized()}
    fun title(game:Game)=titles[game.id] ?: game.title.normalized()
    fun matches(game:Game,query:String)=query in title(game) || query in names.getValue(game.system) || query in game.system.lowercase()
}
fun String.normalized(): String = Normalizer.normalize(lowercase(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "")

fun sha(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
    .joinToString("") { "%02x".format(it) }

fun InputStream.readCart(max: Int = 8388608): ByteArray {
    val out=ByteArrayOutputStream()
    val buffer=ByteArray(32768)
    while (true) {
        val n=read(buffer)
        if (n<0) break
        require(out.size()+n<=max) { "El cartucho supera los ${max shr 20} MiB." }
        out.write(buffer,0,n)
    }
    return out.toByteArray()
}

/** GBA: tamaño dentro de 32 MiB y byte fijo 0x96 de la cabecera. */
fun inspectGba(bytes: ByteArray) = bytes.size in 192..33554432 && bytes[0xB2].toInt() and 255 == 0x96

/** NES: cabecera iNES («NES» 1A) o UNIF. Los discos FDS necesitan BIOS y quedan fuera. */
fun inspectNes(bytes: ByteArray) = bytes.size in 16..33554432 &&
    (bytes[0].toInt()==0x4E && bytes[1].toInt()==0x45 && bytes[2].toInt()==0x53 && bytes[3].toInt()==0x1A ||
     bytes[0].toInt()==0x55 && bytes[1].toInt()==0x4E && bytes[2].toInt()==0x49 && bytes[3].toInt()==0x46)

/** SNES: tamaño de 32 KiB a 8 MiB más una posible cabecera de 512 bytes (copiadores). Sin cabecera propia que validar. */
fun inspectSnes(bytes: ByteArray) = bytes.size in 32768..(8 * 1024 * 1024 + 512)

/** Mega Drive: de 512 bytes a 32 MiB. Los volcados con cabecera SMD o sin «SEGA» en 0x100 los valida el propio núcleo. */
fun inspectMd(bytes: ByteArray) = bytes.size in 512..33554432

fun inspect(bytes: ByteArray): String {
    require(bytes.size in 32768..8388608 && bytes.size%16384==0) { "Tamaño de ROM no válido" }
    var check=0
    for(i in 0x134..0x14c) check=(check-bytes[i]-1) and 255
    require(check == (bytes[0x14d].toInt() and 255)) { "Cabecera no válida" }
    return if ((bytes[0x143].toInt() and 128)!=0) "GBC" else "GB"
}

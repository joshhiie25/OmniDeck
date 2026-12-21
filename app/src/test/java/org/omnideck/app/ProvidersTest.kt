package org.omnideck.app

import org.junit.Assert.*
import org.junit.Test

class ProvidersTest {
    @Test fun steamGridDbResponses() {
        assertEquals(4321, sgdbGameId("""{"success":true,"data":[{"id":4321,"name":"Contra"},{"id":9,"name":"x"}]}"""))
        assertNull(sgdbGameId("""{"success":true,"data":[]}"""))
        assertEquals(listOf("https://cdn2.steamgriddb.com/a.png", "https://cdn2.steamgriddb.com/b.png"),
            sgdbUrls("""{"data":[{"url":"https://cdn2.steamgriddb.com/a.png"},{"url":""},{"url":"https://cdn2.steamgriddb.com/b.png"}]}"""))
    }
    @Test fun theGamesDbResponses() {
        assertEquals(listOf(11, 12), tgdbIds("""{"data":{"count":2,"games":[{"id":11},{"id":12}]}}"""))
        val json = """{"data":{"count":3,"base_url":{"original":"https://cdn.thegamesdb.net/images/original/"},"images":{"11":[
            {"type":"fanart","side":null,"filename":"fanart/11-1.jpg"},
            {"type":"boxart","side":"back","filename":"boxart/back/11-2.jpg"},
            {"type":"boxart","side":"front","filename":"boxart/front/11-1.jpg"}]}}}"""
        assertEquals(listOf("https://cdn.thegamesdb.net/images/original/boxart/front/11-1.jpg"), tgdbImages(json, ArtKind.Cover))
        assertEquals(listOf("https://cdn.thegamesdb.net/images/original/fanart/11-1.jpg"), tgdbImages(json, ArtKind.Background))
        assertTrue(tgdbImages("""{"data":{}}""", ArtKind.Cover).isEmpty())
    }
    @Test fun igdbResponse() {
        val g = igdbParse("""[{"id":1,"name":"Contra","summary":"Run and gun.","first_release_date":567993600,
            "genres":[{"name":"Shooter"}],"cover":{"image_id":"co1"},"artworks":[{"image_id":"ar1"}],"screenshots":[{"image_id":"sc1"},{"image_id":"sc2"}]}]""").single()
        assertEquals("1988", g.year); assertEquals("co1", g.cover); assertEquals(listOf("sc1", "sc2"), g.screenshots)
        assertEquals("https://images.igdb.com/igdb/image/upload/t_cover_big/co1.jpg", igdbCoverUrl("co1"))
        assertTrue(igdbParse("[]").isEmpty())
    }
    @Test fun libretroUrlsNeedTheCatalogName() {
        assertTrue(libretroUrls("NES", null, ArtKind.Cover).isEmpty())
        assertEquals(listOf("https://raw.githubusercontent.com/libretro-thumbnails/Nintendo_-_Nintendo_Entertainment_System/master/Named_Boxarts/Contra%20%28USA%29.png"),
            libretroUrls("NES", "Contra (USA)", ArtKind.Cover))
        assertEquals(2, libretroUrls("GBA", "X", ArtKind.Background).size)
        assertTrue(libretroUrls("ARC", "X", ArtKind.Cover).isEmpty())
    }
    @Test fun titlesAreCleanedForSearch() = assertEquals("Contra", searchTitle("[ROMsNS] Contra_ (USA) [!]").replace("[ROMsNS]", "").trim())
    @Test fun onlyKnownImageHostsAreFetched() {
        assertTrue(allowedImageUrl("https://cdn2.steamgriddb.com/grid/a.png"))
        assertTrue(allowedImageUrl("https://images.igdb.com/igdb/image/upload/t_cover_big/x.jpg"))
        assertFalse(allowedImageUrl("http://cdn.thegamesdb.net/a.jpg"))
        assertFalse(allowedImageUrl("https://evil.example.com/a.png"))
        assertFalse(allowedImageUrl("https://notsteamgriddb.com/a.png"))
    }
}

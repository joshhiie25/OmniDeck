package org.omnideck.app

import org.junit.Test
import org.junit.Assert.*

class ProfileTest {
    @Test fun roundTripsEveryField() {
        val p=GameProfile(ScaleMode.Integer,true,2,false)
        assertEquals(p,GameProfile.decode(p.encode()))
        assertEquals(GameProfile(),GameProfile.decode(GameProfile().encode()))
    }
    @Test fun damagedDataFallsBackToDefault() {
        for(bad in listOf(null,"","a,b","Nada,1,0,1","Stretch,1,9,1,extra")) assertEquals(GameProfile(),GameProfile.decode(bad))
        assertEquals(GameProfile(ScaleMode.Stretch,true,null,null),GameProfile.decode("Stretch,1,7,5"))
    }
    @Test fun defaultProfileIsNotStored() = assertTrue(GameProfile().isDefault && !GameProfile(smooth=true).isDefault)
    @Test fun originalKeepsRatioAndStretchFills() {
        assertEquals(1440 to 1080,destSize(1920,1080,224,4f/3f,ScaleMode.Original))
        assertEquals(1920 to 1080,destSize(1920,1080,224,4f/3f,ScaleMode.Stretch))
    }
    @Test fun integerScalingUsesWholeMultiples() {
        // 224 de alto cabe 4 veces en 1080 (896); con 4:3 el ancho es 1194.
        assertEquals(1194 to 896,destSize(1920,1080,224,4f/3f,ScaleMode.Integer))
        // Si no cabe ni una vez, vuelve a la proporción original.
        assertEquals(destSize(300,100,224,4f/3f,ScaleMode.Original),destSize(300,100,224,4f/3f,ScaleMode.Integer))
    }
}

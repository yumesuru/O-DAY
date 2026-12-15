package app.oday.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CropTest {
    @Test fun frameFitsThePhotoAndShrinksWithZoom() {
        // 3:1 사진: 높이를 꽉 채우고 폭은 2/3
        assertEquals(Pair(2f / 3f, 1f), Crop.frame(3f, 1f))
        // 1:1 사진: 폭을 꽉 채우고 높이는 절반
        assertEquals(Pair(1f, 0.5f), Crop.frame(1f, 1f))
        // 2배 확대하면 틀이 절반
        assertEquals(Pair(0.5f, 0.25f), Crop.frame(1f, 2f))
        // 너무 크게 확대해도 상한에서 멈춘다
        assertEquals(Crop.frame(1f, Crop.MAX_ZOOM), Crop.frame(1f, 99f))
    }

    @Test fun positionAndCenterRoundTrip() {
        val frac = 0.4f
        assertEquals(0.5f, Crop.center(0.5f, frac), 1e-5f)
        assertEquals(0.2f, Crop.center(0f, frac), 1e-5f)
        assertEquals(0.8f, Crop.center(1f, frac), 1e-5f)
        for (p in listOf(0f, 0.3f, 1f)) assertEquals(p, Crop.posFor(Crop.center(p, frac), frac), 1e-5f)
        // 틀이 사진을 꽉 채우면 움직일 수 없다
        assertEquals(0.5f, Crop.posFor(0.5f, 1f), 1e-5f)
        // 사진 밖으로 나가지 않는다
        assertEquals(1f, Crop.posFor(0.99f, frac), 1e-5f)
    }
}

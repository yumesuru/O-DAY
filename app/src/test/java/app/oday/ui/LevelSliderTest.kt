package app.oday.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class LevelSliderTest {
    /** 묶음 간격(-5~+5)에서 -2나 +4가 건너뛰어지던 버그: 슬라이더가 주는 값이 정수에서 조금 벗어나도 가까운 단계로 읽는다. */
    @Test fun nearIntegerValuesSnapToTheClosestStep() {
        val min = -5f; val max = 5f; val steps = 9
        // 슬라이더가 단계 위치(0~1)를 값으로 바꾸는 식(lerp)과 같은 계산
        for (i in 0..steps + 1) {
            val fraction = i / (steps + 1).toFloat()
            val raw = min + (max - min) * fraction
            assertEquals("단계 ${-5 + i}", -5 + i, stepOf(raw))
        }
        assertEquals(4, stepOf(3.9999998f)); assertEquals(-2, stepOf(-1.9999999f)); assertEquals(0, stepOf(-0.0000001f))
    }
}

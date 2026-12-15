package app.oday.core

import app.oday.data.Ev
import org.junit.Assert.*
import org.junit.Test

class ShadowTest {
    @Test fun oldEventsFollowShadowSizeForBlur() {
        val ev = Ev("x", "t", Mode.COUNTDOWN, "2030-01-01", shadow = 3)
        assertEquals(3, ev.blurLevel)
    }

    @Test fun blurCanBeSetApartFromSize() {
        val ev = Ev("x", "t", Mode.COUNTDOWN, "2030-01-01", shadow = 3, shadowBlur = 0)
        assertEquals(0, ev.blurLevel); assertEquals(3, ev.shadow)
    }

    @Test fun savedEventKeepsBlurAndOldJsonStillLoads() {
        val ev = Ev("x", "t", Mode.COUNTDOWN, "2030-01-01", shadow = 2, shadowBlur = 5)
        val back = app.oday.data.AppJson.decodeFromString(Ev.serializer(), app.oday.data.AppJson.encodeToString(Ev.serializer(), ev))
        assertEquals(5, back.blurLevel)
        val old = app.oday.data.AppJson.decodeFromString(Ev.serializer(), """{"id":"y","title":"t","mode":"COUNTDOWN","date":"2030-01-01","shadow":4}""")
        assertEquals(4, old.blurLevel)
    }
}

package app.oday

import app.oday.update.Updater
import org.junit.Assert.*
import org.junit.Test

class UpdaterTest {
    @Test fun newer() {
        assertTrue(Updater.isNewer("1.7.0", "1.0.0"))
        assertTrue(Updater.isNewer("v1.10.0", "1.9.9"))
        assertFalse(Updater.isNewer("1.0.0", "1.0.0"))
        assertFalse(Updater.isNewer("1.0", "1.0.0"))
        assertFalse(Updater.isNewer("0.9.9", "1.0.0"))
    }

    @Test fun parseReleases() {
        val json = """[
          {"tag_name":"v1.0.0","published_at":"2026-10-20T01:02:03Z","body":"## 변경\n- O-DAY 출시\n\n* 둘째 줄","draft":false,"prerelease":false,
           "assets":[{"name":"O-DAY-1.0.0.apk","size":1234,"browser_download_url":"https://example.com/a.apk"}]},
          {"tag_name":"v1.1.0","published_at":"2026-10-27T00:00:00Z","body":null,"draft":false,"prerelease":false,"assets":[]},
          {"tag_name":"v2.0.0-beta","published_at":"2026-11-01T00:00:00Z","body":"x","draft":false,"prerelease":true,"assets":[]}
        ]"""
        val r = Updater.parseReleases(json)
        assertEquals(listOf("1.1.0", "1.0.0"), r.map { it.version })
        assertEquals("2026.10.20", r[1].date)
        assertEquals(listOf("O-DAY 출시", "둘째 줄"), r[1].notes)
        assertEquals("https://example.com/a.apk", r[1].apkUrl)
        assertNull(r[0].apkUrl)
    }
}

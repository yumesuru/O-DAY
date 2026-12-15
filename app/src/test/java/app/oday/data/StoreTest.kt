package app.oday.data

import app.oday.core.Mode
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class StoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun sample() = Ev(id = "a", title = "하루 × 시아", mode = Mode.REPEAT, date = "2020-03-30",
        category = "자캐", fonts = mapOf("ko" to "pretendard"), fontStep = -2, textColor = 0xFFE8A0BFL, outline = 2, createdAt = 5)

    @Test fun eventsAndSettingsRoundTrip() {
        val s = Store(tmp.newFolder())
        s.saveEvents(listOf(sample()))
        s.saveSettings(Settings(categories = listOf("자캐", "2차"), notiHour = 9, notiMinute = 30))
        val s2 = Store(s.root)
        assertEquals(listOf(sample()), s2.loadEvents())
        assertEquals(9, s2.loadSettings().notiHour)
        assertEquals(listOf("자캐", "2차"), s2.loadSettings().categories)
    }

    @Test fun defaultsAreTheSpecDefaults() {
        val st = Settings()
        assertEquals(0, st.notiHour); assertEquals(0, st.notiMinute)
        assertTrue(st.allNoti); assertFalse(st.perFont); assertFalse(st.perLayout)
        val e = Ev(id = "x", date = "2026-12-14")
        assertFalse(e.notiDay); assertFalse(e.pin); assertEquals(0, e.fontStep)
    }

    @Test fun backupRoundTripRestoresEverything() {
        val a = Store(tmp.newFolder())
        a.imageFile("p1.jpg").writeBytes(byteArrayOf(1, 2, 3))
        a.fontFile("f1.ttf").writeBytes(byteArrayOf(9, 8))
        a.saveEvents(listOf(sample().copy(image = "p1.jpg")))
        a.saveSettings(Settings(fonts = listOf(FontEntry("f1", "내 글꼴", "ko", "f1.ttf")), categories = listOf("자캐")))
        val text = Backup.export(a, "2026-12-15T10:00:00Z")

        val b = Store(tmp.newFolder())
        b.saveEvents(listOf(Ev(id = "old", date = "2000-01-01")))
        val parsed = Backup.parse(text)
        assertNotNull(parsed)
        Backup.restore(b, parsed!!)
        assertEquals(listOf("a"), b.loadEvents().map { it.id })
        assertArrayEquals(byteArrayOf(1, 2, 3), b.imageFile("p1.jpg").readBytes())
        assertArrayEquals(byteArrayOf(9, 8), b.fontFile("f1.ttf").readBytes())
        assertEquals("내 글꼴", b.loadSettings().fonts.single().name)
    }

    @Test fun wrongOrBrokenFilesAreRejected() {
        assertNull(Backup.parse("not json at all"))
        assertNull(Backup.parse("""{"hello":"world"}"""))
        assertNull(Backup.parse("""{"app":"Other","format":1}"""))
        assertNull(Backup.parse("""{"app":"O-DAY","format":99}"""))
        assertNull(Backup.parse(""))
    }

    @Test fun restoreIgnoresPathTricks() {
        val s = Store(tmp.newFolder())
        val evil = BackupFile(app = "O-DAY", format = 1, images = mapOf("../../evil.jpg" to java.util.Base64.getEncoder().encodeToString(byteArrayOf(1))))
        Backup.restore(s, evil)
        assertTrue(s.imageFile("evil.jpg").exists())
        assertFalse(java.io.File(s.root.parentFile.parentFile, "evil.jpg").exists())
    }

    @Test fun wipeClearsEverything() {
        val s = Store(tmp.newFolder())
        s.saveEvents(listOf(sample())); s.imageFile("x.jpg").writeBytes(byteArrayOf(1))
        s.wipe()
        assertTrue(s.loadEvents().isEmpty()); assertEquals(0, s.images.listFiles()!!.size)
    }

    @Test fun titleSizeFollowsOldFontStepUntilSetSeparately() {
        val old = sample().copy(fontStep = 2, titleStep = null)
        assertEquals(2, old.titleSize)
        val split = old.copy(titleStep = -1)
        assertEquals(2, split.fontStep); assertEquals(-1, split.titleSize)
    }

    @Test fun fontMagicBytes() {
        assertTrue(looksLikeFont(byteArrayOf(0, 1, 0, 0, 9)))
        assertTrue(looksLikeFont("OTTO....".toByteArray())); assertTrue(looksLikeFont("true".toByteArray())); assertTrue(looksLikeFont("ttcf".toByteArray()))
        assertFalse(looksLikeFont("garbage".toByteArray())); assertFalse(looksLikeFont(byteArrayOf(0, 1))); assertFalse(looksLikeFont(ByteArray(300)))
        assertFalse(looksLikeFont("wOFF".toByteArray())); assertFalse(looksLikeFont("wOF2".toByteArray()))
    }

    @Test fun fontRegistrationChecksInOrder() {
        assertNotNull(fontRegisterError("a.zip", 10, 0))
        assertEquals("10MB 이하 글꼴만 등록할 수 있습니다.", fontRegisterError("a.ttf", FONT_MAX_BYTES + 1, 0))
        assertNotNull(fontRegisterError("a.otf", 10, 20))
        assertNull(fontRegisterError("A.OTF", 10, 19))
        assertEquals("글꼴 파일(ttf, otf)만 등록할 수 있습니다.", fontRegisterError("a.woff", 10, 0))
        assertEquals("글꼴 파일(ttf, otf)만 등록할 수 있습니다.", fontRegisterError("a.woff2", 10, 0))
        assertEquals("글꼴을 등록하지 못했습니다.", FONT_FAIL)
    }
}

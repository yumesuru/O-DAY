package app.oday

import app.oday.data.Builtin
import app.oday.ui.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class BuiltinFontsTest {
    private val dir = File("src/main/assets")

    @Test fun manifestMatchesFiles() {
        val list = Builtin.parse(File(dir, "fonts.json").readText())
        assertEquals(50, list.size)
        assertEquals(list.size, list.map { it.id }.toSet().size)
        list.forEach { assertTrue("파일 없음: ${it.file}", File(dir, "fonts/${it.file}").length() > 1000) }
        // 슬롯별 개수: 한글 19(프리텐다드 포함), 영문 13(프리텐다드 포함), 가나 11, 한자 8
        assertEquals(19, list.count { "ko" in it.slots }); assertEquals(13, list.count { "en" in it.slots })
        assertEquals(11, list.count { "ja" in it.slots }); assertEquals(8, list.count { "han" in it.slots })
    }

    @Test fun everyBuiltinHasLicenseLine() {
        val lic = File(dir, "licenses.txt").readText()
        Builtin.parse(File(dir, "fonts.json").readText()).forEach {
            assertTrue("라이선스 목록에 없음: ${it.family}", lic.contains(it.family) || lic.contains(it.family.replace("RIDIBatang", "RIDIBatang")))
        }
    }

    @Test fun scriptClassification() {
        assertEquals(Script.HANGUL, scriptOf('레'.code)); assertEquals(Script.LATIN, scriptOf('R'.code)); assertEquals(Script.LATIN, scriptOf('7'.code))
        assertEquals(Script.KANA, scriptOf('の'.code)); assertEquals(Script.KANA, scriptOf('レ'.code)); assertEquals(Script.HAN, scriptOf('零'.code))
        assertEquals(Script.OTHER, scriptOf(' '.code)); assertEquals(Script.OTHER, scriptOf('!'.code))
    }
}

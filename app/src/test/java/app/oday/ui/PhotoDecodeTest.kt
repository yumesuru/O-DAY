package app.oday.ui

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PhotoDecodeTest {
    private fun jpeg(w: Int, h: Int): File {
        val f = File.createTempFile("photo", ".jpg")
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        return f
    }

    @Test fun bigPhoneShotIsShrunkToCardWidth() {
        val b = decodeForCard(jpeg(4000, 3000), CARD_PHOTO_WIDTH)!!
        assertEquals(CARD_PHOTO_WIDTH, b.width)
        assertEquals(1080, b.height)
        assertTrue("한 장이 8MB를 넘지 않아야 함", b.allocationByteCount < 8_000_000)
    }

    @Test fun smallPhotoIsLeftAlone() {
        val b = decodeForCard(jpeg(1000, 800), CARD_PHOTO_WIDTH)!!
        assertEquals(1000, b.width)
    }
}

class DateRangeTest {
    @org.junit.Test fun oldAndFarDatesCanBePicked() {
        assertTrue(1887 in DATE_YEARS)
        assertTrue(1583 in DATE_YEARS && 1582 !in DATE_YEARS && 9999 in DATE_YEARS)
        // 아주 오래된 날짜도 D+N 계산이 된다
        val d = app.oday.core.DDay.label(app.oday.core.Mode.ELAPSED, java.time.LocalDate.of(1887, 3, 5), true, java.time.LocalDate.of(2026, 12, 16))
        assertTrue(d, d.startsWith("D+"))
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class DatePickerRangeTest {
    @get:org.junit.Rule val rule = androidx.compose.ui.test.junit4.createComposeRule()

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @org.junit.Test fun pickerOpensOnAnOldDateWithTheWholeRange() {
        val ms = java.time.LocalDate.of(1887, 3, 5).atStartOfDay().toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
        lateinit var st: androidx.compose.material3.DatePickerState
        rule.setContent {
            st = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = ms, yearRange = DATE_YEARS)
            androidx.compose.material3.DatePicker(st)
        }
        rule.waitForIdle()
        assertEquals(ms, st.selectedDateMillis)
        rule.onAllNodesWithText("1887", substring = true).fetchSemanticsNodes().let { assertTrue(it.isNotEmpty()) }
    }
}

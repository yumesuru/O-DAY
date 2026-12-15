package app.oday

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import app.oday.core.Mode
import app.oday.data.Ev
import app.oday.export.CardExport
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class ExportTest {
    /** 테스트끼리 파일이 섞이지 않도록 앱 데이터를 비운다. */
    @org.junit.Before fun cleanAppData() {
        val c = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        java.io.File(c.filesDir, "oday").deleteRecursively()
    }

    @Test fun outWidthFollowsPhotoCrop() {
        assertEquals(2000, CardExport.outWidth(null, null))
        assertEquals(2000, CardExport.outWidth(4000, 3000))   // 큰 사진: 상한 2000
        assertEquals(1000, CardExport.outWidth(1000, 1200))   // 세로 사진: 폭 그대로
        assertEquals(800, CardExport.outWidth(3000, 400))     // 아주 납작한 사진: 높이의 두 배
        assertEquals(1600, CardExport.outWidth(1600, 800))
        assertEquals(800, CardExport.outWidth(1600, 800, 2f)) // 2배 확대하면 쓰는 부분의 폭이 절반
        assertEquals(400, CardExport.outWidth(200, 100))      // 너무 작으면 400에서 멈춘다
    }

    @Test fun stitchUsesSmallestWidth() {
        val a = Bitmap.createBitmap(2000, 1000, Bitmap.Config.ARGB_8888); val b = Bitmap.createBitmap(1000, 500, Bitmap.Config.ARGB_8888)
        val pages = CardExport.stitch(listOf(a, b))
        assertEquals(1, pages.size); assertEquals(1000, pages[0].width); assertEquals(1000, pages[0].height)
    }

    @Test fun stitchCounts() {
        assertEquals(0, CardExport.imageCount(0)); assertEquals(1, CardExport.imageCount(4)); assertEquals(2, CardExport.imageCount(5)); assertEquals(3, CardExport.imageCount(9))
        val c = Bitmap.createBitmap(2000, 1000, Bitmap.Config.ARGB_8888)
        val pages = CardExport.stitch(List(5) { c })
        assertEquals(listOf(4000, 1000), pages.map { it.height }); assertTrue(pages.all { it.width == 2000 })
    }

    @Test fun renderCardToPng() {
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val vm = ViewModelProvider(act)[AppVM::class.java]
        val b = Bitmap.createBitmap(1600, 800, Bitmap.Config.ARGB_8888)
        Canvas(b).drawRect(0f, 0f, 1600f, 800f, Paint().apply { shader = LinearGradient(0f, 0f, 1600f, 800f, 0xFF3060C0.toInt(), 0xFFF0B0C8.toInt(), Shader.TileMode.CLAMP) })
        vm.store.imageFile("p.jpg").outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val ev = Ev("x", "레이한테 입덕한 날", Mode.ELAPSED, "2022-10-15", image = "p.jpg", textColor = 0xFFFFFFFF, shadow = 3)
        var out: Bitmap? = null; var err: Throwable? = null
        act.lifecycleScope.launch { try { out = CardExport.renderCard(act, vm, ev) } catch (e: Throwable) { err = e } }
        var n = 0
        while (out == null && err == null && n++ < 200) shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)).also { Thread.sleep(10) }
        err?.let { throw it }
        val bmp = out!!
        assertEquals(1600, bmp.width); assertEquals(800, bmp.height) // 사진(1600x800)을 자른 크기
        File("/tmp/shots").mkdirs()
        File("/tmp/shots/export_card.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // 사진 그라데이션이 실제로 그려졌는지: 왼쪽 위와 오른쪽 아래 색이 달라야 한다
        assertNotEquals(bmp.getPixel(20, 20), bmp.getPixel(bmp.width - 20, bmp.height - 20))
        // 글자가 그려졌는지: 가운데 근처에 사진 색이 아닌 흰 픽셀이 있어야 한다
        var white = 0
        for (x in (bmp.width * 0.4).toInt()..(bmp.width * 0.6).toInt() step 2) for (y in (bmp.height * 0.35).toInt()..(bmp.height * 0.65).toInt() step 2) if (bmp.getPixel(x, y) == -1) white++
        assertTrue("흰 글자 픽셀 $white", white > 200)
    }

    @Test fun renderWithBuiltinFonts() {
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val vm = ViewModelProvider(act)[AppVM::class.java]
        vm.update { it.copy(perFont = true) }
        val ev = Ev("y", "레이 Rei 零のレイ 綾波", Mode.ELAPSED, "2022-10-15", textColor = 0xFF1F1D26,
            fonts = mapOf("ko" to "songmyung", "en" to "pacifico", "ja" to "zenmaru", "han" to "mashan"))
        var out: Bitmap? = null; var err: Throwable? = null
        act.lifecycleScope.launch { try { out = CardExport.renderCard(act, vm, ev) } catch (e: Throwable) { err = e } }
        var n = 0
        while (out == null && err == null && n++ < 300) shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)).also { Thread.sleep(10) }
        err?.let { throw it }
        File("/tmp/shots/export_fonts.png").outputStream().use { out!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertNotNull(vm.fontFamily("songmyung")); assertNotNull(vm.fontFamily("pretendard")); assertNotNull(vm.fontFamily("mashan"))
        assertEquals(50, vm.builtins.size)
    }

    @Test fun brokenFontIsRejected() {
        val act = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val vm = ViewModelProvider(act)[AppVM::class.java]
        val bad = File.createTempFile("broken", ".ttf").apply { writeBytes(ByteArray(300) { 7 }) }
        assertEquals(app.oday.data.FONT_FAIL, vm.registerFont(android.net.Uri.fromFile(bad), "broken.ttf", 300, "ko"))
        assertEquals(0, vm.settings.fonts.size)
        assertEquals(0, vm.store.fonts.listFiles()?.size ?: 0)
        val good = File("src/main/assets/fonts/Jua-Regular.ttf").takeIf { it.exists() } ?: File("src/main/assets/fonts").listFiles()!!.first { it.name.endsWith(".ttf") }
        assertNull(vm.registerFont(android.net.Uri.fromFile(good), "my.ttf", good.length(), "ko"))
        assertEquals(1, vm.settings.fonts.size)
    }
}

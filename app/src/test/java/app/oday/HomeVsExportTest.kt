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
class HomeVsExportTest {
    /** 홈 카드와 저장 이미지에서 글자가 카드에서 차지하는 비율이 같은지 잰다. */
    @Test fun exportMatchesHomeProportions() {
        val ctrl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val act = ctrl.get()
        val vm = ViewModelProvider(act)[AppVM::class.java]
        val ev0 = Ev("h", "레이한테 입덕한 날", Mode.ELAPSED, "2022-10-15", textColor = 0xFF000000)
        // 사진 없는 카드는 배경색이 페이지와 같으므로, 파란 단색 사진을 넣어 카드 영역을 찾는다.
        val blue = Bitmap.createBitmap(1600, 800, Bitmap.Config.ARGB_8888).also { it.eraseColor(0xFF84C2FF.toInt()) }
        vm.store.imageFile("h.png").outputStream().use { blue.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val ev = ev0.copy(image = "h.png")
        vm.save(ev)
        val v = act.window.decorView
        var home = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        var tries = 0
        do {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300)); Thread.sleep(20)
            home = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(home))
        } while ((0 until home.height).none { y -> home.getPixel(5, y).let { p -> (p shr 16 and 255) in 120..145 && (p and 255) in 245..255 } } && tries++ < 40)
        File("/tmp/shots/cmp_home.png").outputStream().use { home.compress(Bitmap.CompressFormat.PNG, 100, it) }
        var out: Bitmap? = null; var err: Throwable? = null
        act.lifecycleScope.launch { try { out = CardExport.renderCard(act, vm, ev) } catch (e: Throwable) { err = e } }
        var n = 0
        while (out == null && err == null && n++ < 300) shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)).also { Thread.sleep(10) }
        err?.let { throw it }
        val exp = out!!
        File("/tmp/shots/cmp_export.png").outputStream().use { exp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // 카드 영역: 홈에서는 파란 배경(C.blue) 덩어리, 저장본은 전체
        fun isBlue(p: Int) = (p shr 16 and 255) in 120..145 && (p shr 8 and 255) in 185..200 && (p and 255) in 245..255
        var top = -1; var bottom = -1
        for (y in 0 until home.height) { if (isBlue(home.getPixel(5, y))) { if (top < 0) top = y; bottom = y } }
        val cardH = bottom - top + 1
        fun darkBox(b: Bitmap, y0: Int, y1: Int): IntArray {
            var minX = b.width; var maxX = 0; var minY = b.height; var maxY = 0
            for (y in y0 until y1) for (x in 0 until b.width) { val p = b.getPixel(x, y); if ((p shr 16 and 255) < 60 && (p shr 8 and 255) < 60 && (p and 255) < 60) { minX = minOf(minX, x); maxX = maxOf(maxX, x); minY = minOf(minY, y); maxY = maxOf(maxY, y) } }
            return intArrayOf(minX, maxX, minY, maxY)
        }
        val h = darkBox(home, top, bottom + 1); val e = darkBox(exp, 0, exp.height)
        val hw = (h[1] - h[0]).toFloat() / home.width; val ew = (e[1] - e[0]).toFloat() / exp.width
        val hh = (h[3] - h[2]).toFloat() / cardH; val eh = (e[3] - e[2]).toFloat() / exp.height
        File("/tmp/shots/cmp.txt").writeText("home w=$hw h=$hh card=${home.width}x$cardH  export w=$ew h=$eh")
        assertEquals(hw, ew, 0.01f); assertEquals(hh, eh, 0.01f)
    }
}

package app.oday.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.provider.MediaStore
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import app.oday.AppVM
import app.oday.data.Ev
import app.oday.ui.CardView
import app.oday.ui.ODayTheme
import app.oday.ui.decodeSampled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

const val CARD_W = 2000
const val CARD_H = 1000
const val MIN_W = 400
const val PER_IMAGE = 4

object CardExport {
    /** 카드 n장을 4장씩 끊으면 이미지가 몇 개인가. */
    fun imageCount(n: Int) = if (n <= 0) 0 else (n + PER_IMAGE - 1) / PER_IMAGE

    /**
     * 사진을 2:1로 잘랐을 때의 폭. 사진이 작으면 늘리지 않고 그 크기로 저장한다. 2000을 넘지 않는다.
     * 사진이 없으면 2000.
     */
    fun outWidth(photoW: Int?, photoH: Int?, zoom: Float = 1f): Int {
        if (photoW == null || photoH == null || photoW <= 0 || photoH <= 0) return CARD_W
        val crop = ((if (photoW >= photoH * 2) photoH * 2 else photoW) / zoom.coerceAtLeast(1f)).toInt() // 확대하면 사진에서 쓰는 부분이 작아진다
        return crop.coerceIn(MIN_W, CARD_W) and 1.inv() // 짝수로
    }

    /** 카드를 세로로 이어 붙인다. 한 이미지 안에서는 가장 작은 카드의 폭에 맞춰 늘리지 않는다. */
    fun stitch(cards: List<Bitmap>): List<Bitmap> = cards.chunked(PER_IMAGE).map { group ->
        val w = group.minOf { it.width }
        val h = w / 2
        val out = Bitmap.createBitmap(w, h * group.size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        group.forEachIndexed { i, b ->
            val src = if (b.width == w) b else Bitmap.createScaledBitmap(b, w, h, true)
            c.drawBitmap(src, 0f, (i * h).toFloat(), null)
        }
        out
    }

    /** 화면 밖에 컴포즈 카드를 붙여 놓고, 사진을 자른 크기(최대 2000x1000)의 비트맵으로 그린다. */
    suspend fun renderCard(activity: ComponentActivity, vm: AppVM, ev: Ev): Bitmap {
        val photoFile = ev.image?.let { vm.store.imageFile(it) }?.takeIf { it.exists() }
        val photo = photoFile?.let { f -> withContext(Dispatchers.IO) { decodeSampled(f, 2400) } }
        val bounds = photoFile?.let { f -> android.graphics.BitmapFactory.Options().also { o -> o.inJustDecodeBounds = true; android.graphics.BitmapFactory.decodeFile(f.path, o) } }
        val outW = outWidth(bounds?.outWidth, bounds?.outHeight, ev.photoZoom); val outH = outW / 2
        val cv = ComposeView(activity)
        cv.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        cv.setContent {
            ODayTheme { CardView(ev, vm.today, vm.settings, vm.layoutOf(ev), vm.lookupFor(ev), photo, rounded = false) }
        }
        // 홈 카드와 똑같이 보이도록, 홈과 같은 폭(화면 폭)으로 배치한 뒤 2000폭으로 키워서 그린다.
        val laidW = activity.resources.displayMetrics.widthPixels.coerceIn(600, CARD_W).let { it and 1.inv() }
        val laidH = laidW / 2
        val root = activity.window.decorView as ViewGroup
        cv.translationX = -(laidW + 100).toFloat()
        root.addView(cv, FrameLayout.LayoutParams(laidW, laidH))
        try {
            var waited = 0
            while ((cv.width != laidW || cv.height != laidH) && waited < 3000) { delay(50); waited += 50 }
            delay(200) // 첫 구성이 끝나길 기다린다
            val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.scale(outW.toFloat() / laidW, outH.toFloat() / laidH)
            cv.draw(c)
            return bmp
        } finally { root.removeView(cv) }
    }

    fun fileName(i: Int) = "O-DAY_${System.currentTimeMillis()}_${i + 1}.png"

    /** 사진 보관함(사진 > O-DAY)에 PNG로 저장. 안드로이드 10 아래는 저장 권한이 있어야 한다. */
    fun saveToGallery(ctx: Context, bmp: Bitmap, name: String): Boolean = try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= 29) { put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/O-DAY"); put(MediaStore.Images.Media.IS_PENDING, 1) }
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        ctx.contentResolver.openOutputStream(uri)!!.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        if (Build.VERSION.SDK_INT >= 29) {
            ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        }
        true
    } catch (e: Exception) { false }

    /** 공유용 PNG를 캐시에 쓰고 파일을 돌려준다. */
    fun writeShareFile(ctx: Context, bmp: Bitmap): File {
        val dir = File(ctx.cacheDir, "share").also { it.mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, "O-DAY.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return f
    }
}

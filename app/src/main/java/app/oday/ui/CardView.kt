package app.oday.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import app.oday.core.DDay
import app.oday.data.Ev
import app.oday.data.Settings
import java.io.File
import java.time.LocalDate

/** 글자 배치. "KIND|h|v" 로 저장한다(h, v는 좌우, 상하 반전). */
enum class LayoutKind(val label: String, val canFlipH: Boolean, val canFlipV: Boolean) {
    DATE("날짜 강조", false, false),
    TITLE("제목 강조", false, false),
    SPLIT_TD("양쪽 정렬: 제목, 날짜", true, false),
    SPLIT_DT("양쪽 정렬: 날짜, 제목", true, false),
    CORN_NT("숫자와 제목 묶음", true, true),
    CORN_TN("제목과 숫자 묶음", true, true),
    CORN_TD("제목과 날짜 묶음", true, true),
    CORN_DT("날짜와 제목 묶음", true, true);
}

data class CardLayout(val kind: LayoutKind = LayoutKind.DATE, val flipH: Boolean = false, val flipV: Boolean = false) {
    fun encode() = "${kind.name}|${if (flipH) 1 else 0}|${if (flipV) 1 else 0}"

    companion object {
        fun decode(s: String?): CardLayout {
            val p = (s ?: "").split("|")
            val k = LayoutKind.values().firstOrNull { it.name == p.getOrNull(0) } ?: LayoutKind.DATE
            return CardLayout(k, k.canFlipH && p.getOrNull(1) == "1", k.canFlipV && p.getOrNull(2) == "1")
        }
    }
}

/** 카드 글자의 기본 크기 배율. 1.0이 처음 시안 크기. 글자 크기 단계(-4~+4)는 이 위에 더해진다. */
const val TEXT_BASE = 1.0f

/** 글자 간격 조정 한 단계의 크기(390 폭 카드 기준 dp). */
const val GAP_STEP_DP = 2f

/** 아래로 [px]만큼 간격을 늘린다(음수면 줄인다). 높이가 바뀌고 글자는 그만큼 옮겨 그려진다. */
fun Modifier.nudgeDown(px: Int): Modifier = if (px == 0) this else layout { m, c ->
    val p = m.measure(c)
    layout(p.width, (p.height + px).coerceAtLeast(0)) { p.placeRelative(0, px) }
}

/** 글자 효과. 단계는 0~5. */
object Fx {
    val outlineRadius = floatArrayOf(0f, 0.6f, 1.2f, 1.8f, 2.4f, 3.2f)
    /** 그림자 블러 반지름. 0단계는 블러 없음. */
    val shadowBlur = floatArrayOf(0f, 2f, 4f, 6f, 9f, 12f)
    val shadowOffsetY = floatArrayOf(0f, 1f, 1f, 2f, 3f, 4f)
    val shadowAlpha = floatArrayOf(0f, 0.35f, 0.5f, 0.6f, 0.7f, 0.8f)
    val dimAlpha = floatArrayOf(0f, 0.12f, 0.24f, 0.36f, 0.48f, 0.6f)
}

class FontLookup(private val resolve: (slot: String, id: String?) -> FontFamily?) {
    fun ko(id: String?) = resolve("ko", id)
    fun en(id: String?) = resolve("en", id)
    fun ja(id: String?) = resolve("ja", id)
    fun han(id: String?) = resolve("han", id)
    companion object { val None = FontLookup { _, _ -> null } }
}

fun luminance(c: Color) = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue

/** 한 번 읽은 사진은 메모리에 두고, 목록을 오르내려도 다시 읽지 않는다. */
object PhotoCache {
    private val cache = object : android.util.LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 4).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    private fun key(file: File, maxSide: Int) = "${file.path}|${file.lastModified()}|$maxSide"

    fun peek(file: File?, maxSide: Int = 1600): Bitmap? = file?.let { cache.get(key(it, maxSide)) }

    /** 읽지 못한 사진의 파일 이름. 이 사진은 "읽는 중"으로 두지 않고 사진 없는 카드로 보인다. */
    var failed: Set<String> by androidx.compose.runtime.mutableStateOf(emptySet())
        private set

    /** 백그라운드에서 호출한다. 이미 있으면 그대로 돌려준다. 같은 사진을 두 번 읽지 않게 한 번에 하나씩 읽는다. */
    @Synchronized
    fun load(file: File, maxSide: Int = 1600): Bitmap? {
        val k = key(file, maxSide)
        cache.get(k)?.let { return it }
        val b = if (file.exists()) runCatching { decodeForCard(file, CARD_PHOTO_WIDTH) }.getOrNull() else null
        if (b == null) { failed = failed + file.name; return null }
        if (file.name in failed) failed = failed - file.name
        cache.put(k, b)
        return b
    }
}

@Composable
fun rememberBitmap(file: File?): Bitmap? {
    val k1 = file?.path
    val k2 = file?.lastModified()
    // 캐시에 있으면 첫 그림부터 바로 사진이 보이게 한다.
    var bmp by remember(k1, k2) { mutableStateOf(PhotoCache.peek(file)) }
    LaunchedEffect(k1, k2) {
        if (bmp == null) bmp = if (file != null && file.exists()) withContextIo { PhotoCache.load(file) } else null
    }
    return bmp
}

suspend fun <T> withContextIo(block: () -> T): T = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { block() }

/** 홈 카드와 상세에 쓰는 사진의 가로 픽셀. 화면 폭보다 조금 넉넉하게 잡는다. */
const val CARD_PHOTO_WIDTH = 1440

/** 카드에 쓸 크기로 줄여 읽는다. 폰 사진(4000x3000 쯤)을 그대로 읽으면 한 장이 48MB라 캐시에 못 들어가 탭을 바꿀 때마다 다시 읽게 된다. */
fun decodeForCard(file: File, width: Int): Bitmap? {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, o)
    if (o.outWidth <= 0) return null
    var s = 1
    while (o.outWidth / (s * 2) >= width) s *= 2
    val raw = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = s }) ?: return null
    if (raw.width <= width) return raw
    val scaled = Bitmap.createScaledBitmap(raw, width, (raw.height * width.toFloat() / raw.width).toInt().coerceAtLeast(1), true)
    if (scaled !== raw) raw.recycle()
    return scaled
}

fun decodeSampled(file: File, maxSide: Int): Bitmap? {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, o)
    var s = 1
    while (o.outWidth / s > maxSide * 2 || o.outHeight / s > maxSide * 2) s *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = s })
}

/**
 * 홈 카드, 편집 미리보기, 내보내는 이미지가 모두 이 컴포저블을 쓴다.
 * 2:1 비율이고 글자는 배경판 없이 사진 위에 바로 놓는다.
 */
@Composable
fun CardView(
    ev: Ev,
    today: LocalDate,
    settings: Settings,
    layout: CardLayout,
    fonts: FontLookup,
    photo: Bitmap?,
    modifier: Modifier = Modifier,
    rounded: Boolean = false,
    bg: Color = C.bg,
) {
    val shape = if (rounded) RoundedCornerShape(16.dp) else RoundedCornerShape(0.dp)
    // 사진이 없거나 아직 읽히는 중이면 시안의 배경색(#FAF9F7)과 테두리로 둔다.
    // 읽히는 중에는 글자도 숨겨서 글자색이 바뀌며 깜빡이지 않게 한다.
    val loading = photo == null && ev.image != null && ev.image !in PhotoCache.failed
    val blank = photo == null && bg == C.bg
    BoxWithConstraints(
        modifier.fillMaxWidth().aspectRatio(2f).clip(shape).background(bg)
            .then(if (blank) Modifier.border(1.dp, C.line2, shape) else Modifier)
    ) {
        if (loading) return@BoxWithConstraints
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val k = wPx / with(density) { 390.dp.toPx() } // 390dp 폭을 기준으로 비례한다
        if (photo != null) CroppedPhoto(photo, ev, Modifier.fillMaxSize())

        val color = ev.textColor?.let { Color(it.toInt()) } ?: autoTextColor(photo)
        val ringColor = ev.outlineColor?.let { Color(it.toInt()) } ?: if (luminance(color) > 0.4f) Color(0xFF14121A) else Color.White
        val glow = ev.shadowColor?.let { Color(it.toInt()) } ?: if (luminance(color) > 0.4f) Color.Black else Color.White

        if (ev.dim > 0) {
            val a = Fx.dimAlpha[ev.dim.coerceIn(0, 5)]
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = a)))
        }

        val scale = 1f + 0.1f * ev.fontStep.coerceIn(-4, 4) // D 숫자
        val titleScale = 1f + 0.1f * ev.titleSize.coerceIn(-4, 4) // 제목
        // 아래 값은 390 폭 카드 기준 dp다(시안과 같음). 카드 폭에 비례해 키우고 줄인다.
        val big = 48f * k * scale * TEXT_BASE
        val mid = 18f * k * titleScale * TEXT_BASE
        val small = 13f * k * TEXT_BASE.coerceAtMost(1.15f)
        val gap = big * 0.2083f // 제목과 D 숫자 사이: 숫자 크기의 20.83%
        val pad = 20f * k
        val label = DDay.label(ev.mode, ev.localDate, ev.countFirstDay, today)
        val dateLine = DDay.dateLine(ev.mode, ev.localDate)
        val ko = fonts.ko(ev.fonts["ko"])
        val en = fonts.en(ev.fonts["en"]) ?: ko
        val ja = fonts.ja(ev.fonts["ja"])
        val han = fonts.han(ev.fonts["han"])
        val scripts = ScriptFonts(ko, en, ja, han)

        fun px(v: Float) = with(density) { v.dp.toSp() }
        @Composable fun D(size: Float, align: TextAlign = TextAlign.Center) =
            FxText(label, px(size), FontWeight.Bold, color, ev, ringColor, glow, k, en, align)
        @Composable fun T(size: Float, align: TextAlign = TextAlign.Center, maxLines: Int = 1, modifier: Modifier = Modifier) =
            FxText(ev.title, px(size), FontWeight.Bold, color, ev, ringColor, glow, k, ko, align, maxLines, modifier, scripts)
        @Composable fun Dt(align: TextAlign = TextAlign.Center) =
            FxText(dateLine, px(small), FontWeight.Normal, color, ev, ringColor, glow, k, ko, align)

        val padDp = pad.dp
        val gapDp = gap.dp
        val tdGap = (big * 0.125f).dp // 제목과 날짜 사이(시안과 같은 비율). 제목-날짜가 붙는 배치는 모두 이 간격을 쓴다.
        // 글꼴마다 줄 높이가 달라 글자 사이가 벌어지거나 붙으므로, 단계마다 조금씩 옮길 수 있게 한다.
        val nudgePx = with(density) { (GAP_STEP_DP * ev.gapStep.coerceIn(-5, 5) * k).dp.toPx() }.roundToInt()
        @Composable fun N(content: @Composable () -> Unit) = Box(Modifier.nudgeDown(nudgePx)) { content() }
        val l = layout
        when (l.kind) {
            LayoutKind.DATE -> {
                Column(Modifier.fillMaxSize().padding(padDp), Arrangement.Center, Alignment.CenterHorizontally) {
                    D(big); Spacer(Modifier.height(gapDp)); N { T(mid, maxLines = 2) }
                }
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = (22f * k).dp)) { Dt() }
            }
            LayoutKind.TITLE -> {
                Column(Modifier.fillMaxSize().padding(padDp), Arrangement.Center, Alignment.CenterHorizontally) {
                    T(mid * 1.55f, maxLines = 3); Spacer(Modifier.height(gapDp)); N { D(big * 0.4f) }
                }
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = (22f * k).dp)) { Dt() }
            }
            LayoutKind.SPLIT_TD, LayoutKind.SPLIT_DT -> {
                val textAlign = if (l.flipH) TextAlign.End else TextAlign.Start
                val col: @Composable (Modifier) -> Unit = { m ->
                    Column(m, Arrangement.Center, if (l.flipH) Alignment.End else Alignment.Start) {
                        if (l.kind == LayoutKind.SPLIT_TD) { T(mid, textAlign, maxLines = 2); Spacer(Modifier.height(tdGap)); N { Dt(textAlign) } }
                        else { Dt(textAlign); Spacer(Modifier.height(tdGap)); N { T(mid, textAlign, maxLines = 2) } }
                    }
                }
                Row(Modifier.fillMaxSize().padding(padDp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gapDp)) {
                    if (!l.flipH) { col(Modifier.weight(1f)); D(big, TextAlign.End) }
                    else { D(big, TextAlign.Start); col(Modifier.weight(1f)) }
                }
            }
            else -> { // 모서리 묶음 넷
                val groupAlign = when {
                    !l.flipV && !l.flipH -> Alignment.TopStart
                    !l.flipV && l.flipH -> Alignment.TopEnd
                    l.flipV && !l.flipH -> Alignment.BottomStart
                    else -> Alignment.BottomEnd
                }
                val otherAlign = when (groupAlign) {
                    Alignment.TopStart -> Alignment.BottomEnd
                    Alignment.TopEnd -> Alignment.BottomStart
                    Alignment.BottomStart -> Alignment.TopEnd
                    else -> Alignment.TopStart
                }
                val ta = if (l.flipH) TextAlign.End else TextAlign.Start
                val ha = if (l.flipH) Alignment.End else Alignment.Start
                val oTa = if (l.flipH) TextAlign.Start else TextAlign.End
                Box(Modifier.align(groupAlign).padding(padDp).fillMaxWidth()) { // 반대쪽 모서리 글자는 위아래로 떨어져 있어 폭을 다 써도 겹치지 않는다
                    Column(Modifier.align(if (l.flipH) Alignment.TopEnd else Alignment.TopStart), horizontalAlignment = ha) {
                        when (l.kind) {
                            LayoutKind.CORN_NT -> { D(big * 0.85f, ta); N { T(mid, ta, maxLines = 2) } }
                            LayoutKind.CORN_TN -> { T(mid, ta, maxLines = 2); N { D(big * 0.85f, ta) } }
                            LayoutKind.CORN_TD -> { T(mid, ta, maxLines = 2); Spacer(Modifier.height(tdGap)); N { Dt(ta) } }
                            else -> { Dt(ta); Spacer(Modifier.height(tdGap)); N { T(mid, ta, maxLines = 2) } }
                        }
                    }
                }
                Box(Modifier.align(otherAlign).padding(padDp)) {
                    if (l.kind == LayoutKind.CORN_NT || l.kind == LayoutKind.CORN_TN) Dt(oTa) else D(big, oTa)
                }
            }
        }
    }
}

@Composable
private fun autoTextColor(photo: Bitmap?): Color {
    if (photo == null) return Color.Black
    return remember(photo) {
        val s = Bitmap.createScaledBitmap(photo, 16, 8, true)
        var sum = 0f
        for (x in 0 until 16) for (y in 0 until 8) sum += luminance(Color(s.getPixel(x, y)))
        if (sum / 128f > 0.55f) Color.Black else Color.White
    }
}

@Composable
fun FxText(
    text: String, size: androidx.compose.ui.unit.TextUnit, weight: FontWeight, color: Color, ev: Ev,
    ring: Color, glow: Color, k: Float, family: FontFamily?, align: TextAlign = TextAlign.Center,
    maxLines: Int = 1, modifier: Modifier = Modifier, scripts: ScriptFonts? = null,
) {
    val shown = remember(text, scripts) { if (scripts == null) AnnotatedString(text) else scriptRuns(text, scripts) }
    val base = TextStyle(fontSize = size, fontWeight = weight, fontFamily = family, textAlign = align, lineHeight = size * 1.25f)
    val dens = androidx.compose.ui.platform.LocalDensity.current.density
    val r = Fx.outlineRadius[ev.outline.coerceIn(0, 5)]
    val sh = ev.shadow.coerceIn(0, 5)
    val shadow = if (sh > 0) Shadow(glow.copy(alpha = Fx.shadowAlpha[sh]), Offset(0f, Fx.shadowOffsetY[sh] * k * dens), Fx.shadowBlur[ev.blurLevel.coerceIn(0, 5)] * k * dens) else null
    Box(modifier) {
        // 그림자는 테두리 아래에 깔려야 하므로, 테두리가 있으면 가장 아래 층인 테두리 글자에 그림자를 달고 위 글자에는 달지 않는다.
        if (r > 0f) Text(
            shown, style = base.copy(color = ring, shadow = shadow, drawStyle = Stroke(width = r * 2f * k * dens, join = androidx.compose.ui.graphics.StrokeJoin.Round)),
            maxLines = maxLines, overflow = TextOverflow.Ellipsis, softWrap = maxLines > 1,
        )
        Text(shown, style = base.copy(color = color, shadow = if (r > 0f) null else shadow), maxLines = maxLines, overflow = TextOverflow.Ellipsis, softWrap = maxLines > 1)
    }
}

/** 글자 종류별 글꼴 네 개. 제목처럼 여러 문자가 섞인 글에 쓴다. */
data class ScriptFonts(val ko: FontFamily?, val en: FontFamily?, val ja: FontFamily?, val han: FontFamily?)

enum class Script { HANGUL, LATIN, KANA, HAN, OTHER }

fun scriptOf(c: Int): Script = when (c) {
    in 0xAC00..0xD7A3, in 0x1100..0x11FF, in 0x3130..0x318F -> Script.HANGUL
    in 0x3040..0x30FF, in 0x31F0..0x31FF, in 0xFF66..0xFF9F -> Script.KANA
    in 0x4E00..0x9FFF, in 0x3400..0x4DBF, in 0xF900..0xFAFF -> Script.HAN
    in 0x30..0x39, in 0x41..0x5A, in 0x61..0x7A, in 0xC0..0x24F -> Script.LATIN
    else -> Script.OTHER
}

/** 문자마다 알맞은 글꼴을 입힌 글. 공백과 문장부호는 앞 글자의 글꼴을 따라간다. */
fun scriptRuns(text: String, f: ScriptFonts): AnnotatedString {
    fun famOf(s: Script): FontFamily? = when (s) {
        Script.HANGUL -> f.ko
        Script.LATIN -> f.en ?: f.ko
        Script.KANA -> f.ja ?: f.ko
        Script.HAN -> f.han ?: f.ja ?: f.ko
        Script.OTHER -> null
    }
    return buildAnnotatedString {
        append(text)
        var runStart = 0; var runFam: FontFamily? = f.ko; var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i); val n = Character.charCount(cp)
            val s = scriptOf(cp)
            if (s != Script.OTHER) {
                val fam = famOf(s)
                if (fam != runFam) {
                    if (i > runStart && runFam != null) addStyle(SpanStyle(fontFamily = runFam), runStart, i)
                    runStart = i; runFam = fam
                }
            }
            i += n
        }
        if (text.length > runStart && runFam != null) addStyle(SpanStyle(fontFamily = runFam), runStart, text.length)
    }
}


/** 사진을 카드 크기에 맞춰 그린다. 위치와 확대는 기념일에 저장된 값을 쓴다. */
@Composable
fun CroppedPhoto(photo: Bitmap, ev: app.oday.data.Ev, modifier: Modifier) {
    val image = remember(photo) { photo.asImageBitmap() }
    androidx.compose.foundation.Canvas(modifier.clipToBounds()) {
        val iw = photo.width.toFloat(); val ih = photo.height.toFloat()
        val sc = maxOf(size.width / iw, size.height / ih) * ev.photoZoom.coerceIn(1f, app.oday.core.Crop.MAX_ZOOM)
        val dw = iw * sc; val dh = ih * sc
        val left = -(dw - size.width) * ev.photoX.coerceIn(0f, 1f)
        val top = -(dh - size.height) * ev.photoY.coerceIn(0f, 1f)
        drawImage(
            image,
            srcOffset = androidx.compose.ui.unit.IntOffset.Zero, srcSize = androidx.compose.ui.unit.IntSize(photo.width, photo.height),
            dstOffset = androidx.compose.ui.unit.IntOffset(left.toInt(), top.toInt()), dstSize = androidx.compose.ui.unit.IntSize(dw.toInt() + 1, dh.toInt() + 1),
            filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
        )
    }
}

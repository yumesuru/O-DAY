package app.oday.data

import app.oday.core.Mode
import kotlinx.serialization.Serializable
import java.time.LocalDate

const val FONT_SLOTS = 4
val SLOTS = listOf("ko", "en", "ja", "han")

/** 글자색 선택: null이면 자동. */
@Serializable
data class Ev(
    val id: String,
    val title: String = "",
    val mode: Mode = Mode.ELAPSED,
    val date: String,
    val countFirstDay: Boolean = true,
    val image: String? = null,
    val category: String? = null,
    val pin: Boolean = false,
    val notiHundred: Boolean = false,
    val notiYear: Boolean = false,
    val notiDay: Boolean = false,
    val layout: String? = null,
    val fonts: Map<String, String> = emptyMap(),
    /** D 숫자 크기 단계(-4~+4). 예전에는 제목도 이 값을 같이 썼다. */
    val fontStep: Int = 0,
    /** 제목 크기 단계(-4~+4). 비어 있으면 예전 기념일처럼 fontStep을 따른다. */
    val titleStep: Int? = null,
    /** 제목과 날짜, 제목과 D+N 사이 간격 조정 단계(-5~+5). 글꼴마다 줄 높이가 달라 벌어지는 간격을 맞추는 데 쓴다. 0이 기본. */
    val gapStep: Int = 0,
    val textColor: Long? = null,
    val outline: Int = 0,
    /** 그림자 크기 단계(0~5). 0이면 그림자가 없다. */
    val shadow: Int = 0,
    /** 그림자 블러 단계(0~5). 0은 블러 없음. 비어 있으면 예전 기념일처럼 그림자 크기 단계를 따른다. */
    val shadowBlur: Int? = null,
    val dim: Int = 0,
    val outlineColor: Long? = null,
    val shadowColor: Long? = null,
    /** 사진을 2:1로 잘라 보일 때의 위치. 0은 왼쪽(위), 1은 오른쪽(아래), 기본은 가운데. */
    val photoX: Float = 0.5f,
    val photoY: Float = 0.5f,
    /** 사진 확대. 1이 기본(꽉 채워 자름), 클수록 더 가까이 보인다. */
    val photoZoom: Float = 1f,
    val createdAt: Long = 0,
) {
    val localDate: LocalDate get() = LocalDate.parse(date)
    val titleSize: Int get() = titleStep ?: fontStep
    val blurLevel: Int get() = shadowBlur ?: shadow
}

@Serializable
data class FontEntry(val id: String, val name: String, val slot: String, val file: String)

@Serializable
data class Settings(
    val showHundred: Boolean = true,
    val showYear: Boolean = true,
    val allNoti: Boolean = true,
    val notiHour: Int = 0,
    val notiMinute: Int = 0,
    val perLayout: Boolean = false,
    val perFont: Boolean = false,
    val layout: String = "DATE|0|0",
    val roundCorners: Boolean = false,
    val sidePadding: Boolean = false,
    val gapPadding: Boolean = false,
    val defaultFonts: Map<String, String> = emptyMap(),
    val categories: List<String> = listOf("자캐", "2차", "드림", "덕질"),
    val cardListView: Boolean = false,
    /** 홈의 정렬(Sort 이름)과 카테고리 탭. 앱을 다시 켜도 이어서 쓴다. 탭이 null이면 전체. */
    val homeSort: String = "UPCOMING",
    val homeTab: String? = null,
    /** '직접 정렬'의 순서(기념일 id). 목록에 없는 새 기념일은 맨 위에 온다. */
    val manualOrder: List<String> = emptyList(),
    val fonts: List<FontEntry> = emptyList(),
)

val FONT_LIMIT = 20
val FONT_MAX_BYTES = 10L * 1024 * 1024
val FONT_EXTS = listOf("ttf", "otf")
const val FONT_FAIL = "글꼴을 등록하지 못했습니다."

/** 파일 맨 앞 4바이트가 ttf, otf, ttc 글꼴 파일의 표시인지 본다. 이름만 .ttf인 엉터리 파일을 거른다. */
fun looksLikeFont(head: ByteArray): Boolean {
    if (head.size < 4) return false
    val m = head.copyOfRange(0, 4).toString(Charsets.ISO_8859_1)
    return m == "\u0000\u0001\u0000\u0000" || m == "OTTO" || m == "true" || m == "ttcf"
}

/** 글꼴 등록 안내 창의 검사. 확장자, 크기, 개수 순서. null이면 통과. */
fun fontRegisterError(fileName: String, size: Long, registered: Int): String? {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    if (ext !in FONT_EXTS) return "글꼴 파일(ttf, otf)만 등록할 수 있습니다."
    if (size > FONT_MAX_BYTES) return "10MB 이하 글꼴만 등록할 수 있습니다."
    if (registered >= FONT_LIMIT) return "글꼴은 20개까지 등록할 수 있습니다. 등록한 글꼴을 지운 뒤 다시 시도해 주세요."
    return null
}

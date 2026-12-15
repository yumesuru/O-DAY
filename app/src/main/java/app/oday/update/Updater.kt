package app.oday.update

import kotlinx.serialization.json.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

const val REPO = "yumesuru/O-DAY"
const val REPO_URL = "https://github.com/$REPO"

data class Release(val version: String, val date: String, val notes: List<String>, val apkUrl: String?, val apkSize: Long)

object Updater {
    /** "1.7.0" 같은 문자열을 숫자 목록으로. v 접두어와 -beta 같은 꼬리는 무시한다. */
    fun parts(v: String): List<Int> =
        v.trim().removePrefix("v").removePrefix("V").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }

    fun isNewer(candidate: String, current: String): Boolean {
        val a = parts(candidate); val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** 릴리스 본문의 줄을 내역 문장으로. 글머리표 기호는 떼고 빈 줄과 제목 줄은 버린다. */
    fun notesOf(body: String?): List<String> = (body ?: "").lines()
        .map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        .map { it.removePrefix("- ").removePrefix("* ").trim() }

    fun parseReleases(json: String): List<Release> {
        val arr = Json.parseToJsonElement(json).jsonArray
        return arr.mapNotNull { el ->
            val o = el.jsonObject
            if (o["draft"]?.jsonPrimitive?.booleanOrNull == true || o["prerelease"]?.jsonPrimitive?.booleanOrNull == true) return@mapNotNull null
            val tag = o["tag_name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val apk = o["assets"]?.jsonArray?.map { it.jsonObject }?.firstOrNull { it["name"]?.jsonPrimitive?.contentOrNull?.endsWith(".apk") == true }
            Release(
                version = tag.removePrefix("v").removePrefix("V"),
                date = (o["published_at"]?.jsonPrimitive?.contentOrNull ?: "").take(10).replace('-', '.'),
                notes = notesOf(o["body"]?.jsonPrimitive?.contentOrNull),
                apkUrl = apk?.get("browser_download_url")?.jsonPrimitive?.contentOrNull,
                apkSize = apk?.get("size")?.jsonPrimitive?.longOrNull ?: 0,
            )
        }.sortedWith { a, b -> if (a.version == b.version) 0 else if (isNewer(a.version, b.version)) -1 else 1 }
    }

    /** 최신 릴리스부터 정렬해 돌려준다. 실패하면 예외. */
    fun fetchReleases(): List<Release> {
        val c = URL("https://api.github.com/repos/$REPO/releases?per_page=30").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            if (c.responseCode != 200) error("HTTP ${c.responseCode}")
            return parseReleases(c.inputStream.bufferedReader().readText())
        } finally { c.disconnect() }
    }

    /** APK를 내려받는다. onProgress는 0~100. 취소되면 false. */
    fun download(url: String, dest: File, onProgress: (Int) -> Unit, cancelled: () -> Boolean): Boolean {
        val tmp = File(dest.parentFile, dest.name + ".part")
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 20_000; c.instanceFollowRedirects = true
        try {
            if (c.responseCode != 200) error("HTTP ${c.responseCode}")
            val total = c.contentLengthLong
            var done = 0L; var last = -1
            c.inputStream.use { i -> tmp.outputStream().use { o ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    if (cancelled()) { tmp.delete(); return false }
                    val n = i.read(buf); if (n < 0) break
                    o.write(buf, 0, n); done += n
                    if (total > 0) { val p = (done * 100 / total).toInt(); if (p != last) { last = p; onProgress(p) } }
                }
            } }
            if (!tmp.renameTo(dest)) error("rename")
            onProgress(100)
            return true
        } finally { c.disconnect(); if (tmp.exists() && !dest.exists()) tmp.delete() }
    }
}

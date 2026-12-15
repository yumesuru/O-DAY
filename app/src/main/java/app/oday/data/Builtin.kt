package app.oday.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 앱에 함께 담은 글꼴 한 종. 파일은 assets/fonts 안에 있다. */
@Serializable
data class BuiltinFont(val id: String, val name: String, val family: String, val slots: List<String>, val file: String)

object Builtin {
    private val json = Json { ignoreUnknownKeys = true }
    private var cache: List<BuiltinFont>? = null

    fun parse(text: String): List<BuiltinFont> = json.decodeFromString(text)

    fun all(ctx: Context): List<BuiltinFont> = cache ?: try {
        parse(ctx.assets.open("fonts.json").bufferedReader().use { it.readText() })
    } catch (e: Exception) { emptyList() }.also { cache = it }

    fun forSlot(ctx: Context, slot: String) = all(ctx).filter { slot in it.slots }
}

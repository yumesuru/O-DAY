package app.oday.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

val AppJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

/** 기기 안에만 저장한다. events.json, settings.json, images/, fonts/. */
class Store(val root: File) {
    val images = File(root, "images").apply { mkdirs() }
    val fonts = File(root, "fonts").apply { mkdirs() }
    private val eventsFile = File(root, "events.json")
    private val settingsFile = File(root, "settings.json")

    fun loadEvents(): List<Ev> = try {
        if (eventsFile.exists()) AppJson.decodeFromString<List<Ev>>(eventsFile.readText()) else emptyList()
    } catch (e: Exception) { emptyList() }

    fun saveEvents(list: List<Ev>) = writeAtomic(eventsFile, AppJson.encodeToString(list))

    fun loadSettings(): Settings = try {
        if (settingsFile.exists()) AppJson.decodeFromString<Settings>(settingsFile.readText()) else Settings()
    } catch (e: Exception) { Settings() }

    fun saveSettings(s: Settings) = writeAtomic(settingsFile, AppJson.encodeToString(s))

    fun imageFile(name: String) = File(images, name)
    fun fontFile(name: String) = File(fonts, name)

    /** 초기화: 모든 기념일, 설정, 등록한 글꼴, 사진을 지운다. */
    fun wipe() {
        eventsFile.delete(); settingsFile.delete()
        images.listFiles()?.forEach { it.delete() }
        fonts.listFiles()?.forEach { it.delete() }
    }

    private fun writeAtomic(f: File, text: String) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) { f.writeText(text); tmp.delete() }
    }
}

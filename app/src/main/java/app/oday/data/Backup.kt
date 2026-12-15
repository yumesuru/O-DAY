package app.oday.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.util.Base64

@Serializable
data class BackupFile(
    val app: String,
    val format: Int,
    val savedAt: String = "",
    val events: List<Ev> = emptyList(),
    val settings: Settings = Settings(),
    /** 파일 이름 -> base64 */
    val images: Map<String, String> = emptyMap(),
    val fonts: Map<String, String> = emptyMap(),
)

object Backup {
    fun export(store: Store, now: String): String {
        val events = store.loadEvents()
        val settings = store.loadSettings()
        fun enc(f: java.io.File) = Base64.getEncoder().encodeToString(f.readBytes())
        val imgs = events.mapNotNull { it.image }.distinct().filter { store.imageFile(it).exists() }
            .associateWith { enc(store.imageFile(it)) }
        val fts = settings.fonts.filter { store.fontFile(it.file).exists() }.associate { it.file to enc(store.fontFile(it.file)) }
        return AppJson.encodeToString(BackupFile(app = "O-DAY", format = 1, savedAt = now, events = events, settings = settings, images = imgs, fonts = fts))
    }

    /** O-DAY 백업 파일이 아니거나 깨졌으면 null. */
    fun parse(text: String): BackupFile? = try {
        val b = AppJson.decodeFromString<BackupFile>(text)
        if (b.app == "O-DAY" && b.format == 1) b else null
    } catch (e: Exception) { null }

    /** 현재 데이터를 지우고 백업 내용으로 덮어 쓴다. */
    fun restore(store: Store, b: BackupFile) {
        store.wipe()
        val dec = Base64.getDecoder()
        b.images.forEach { (n, v) -> store.imageFile(safeName(n)).writeBytes(dec.decode(v)) }
        b.fonts.forEach { (n, v) -> store.fontFile(safeName(n)).writeBytes(dec.decode(v)) }
        store.saveEvents(b.events)
        store.saveSettings(b.settings)
    }

    private fun safeName(n: String) = n.substringAfterLast('/').substringAfterLast('\\')
}

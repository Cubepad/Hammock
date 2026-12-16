package app.hammock.data.backup

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/** What reading an import file found. */
sealed interface BackupReadResult {
    data class Ready(val backup: HammockBackup) : BackupReadResult

    /** Not JSON, or JSON that isn't a Hammock export. */
    data object NotABackup : BackupReadResult

    /** A Hammock export from a newer version than this app reads. */
    data object NewerVersion : BackupReadResult

    /** A Hammock export that is incomplete or contradicts itself. */
    data object Damaged : BackupReadResult
}

/** Turns a [HammockBackup] into JSON and back, checking a file fully before anything uses it. */
object BackupCodec {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
    }

    fun encode(backup: HammockBackup): String = json.encodeToString(HammockBackup.serializer(), backup)

    fun decode(text: String): BackupReadResult {
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull() as? JsonObject
            ?: return BackupReadResult.NotABackup
        val format = runCatching { root["format"]?.jsonPrimitive?.contentOrNull }.getOrNull()
        if (format != HammockBackup.FORMAT) return BackupReadResult.NotABackup
        val version = runCatching { root["version"]?.jsonPrimitive?.intOrNull }.getOrNull()
            ?: return BackupReadResult.Damaged
        if (version > HammockBackup.VERSION) return BackupReadResult.NewerVersion
        if (version < 1) return BackupReadResult.Damaged
        val backup = runCatching { json.decodeFromJsonElement(HammockBackup.serializer(), root) }.getOrNull()
            ?: return BackupReadResult.Damaged
        return if (isConsistent(backup)) BackupReadResult.Ready(backup) else BackupReadResult.Damaged
    }

    /**
     * True when the file can go into the database as it is: ids are unique, everything points at
     * an item in the file, ratings are 1 to 5, and at most one list is the default.
     */
    internal fun isConsistent(backup: HammockBackup): Boolean {
        val itemIds = backup.items.map { it.id }.toSet()
        val listIds = backup.lists.map { it.id }
        val entries = backup.lists.flatMap { list -> list.entries.map { list.id to it.itemId } }
        return listOf(
            itemIds.size == backup.items.size,
            backup.items.map { Triple(it.type, it.source, it.externalId) }.toSet().size == backup.items.size,
            backup.items.all { item -> item.title.isNotBlank() && (item.rating == null || item.rating in 1..5) },
            listIds.toSet().size == listIds.size,
            backup.lists.all { it.name.isNotBlank() },
            backup.lists.count { it.isDefault } <= 1,
            entries.all { (_, itemId) -> itemId in itemIds },
            entries.toSet().size == entries.size,
            backup.progress.all { it.itemId in itemIds },
            backup.progress.map { it.itemId }.toSet().size == backup.progress.size,
            backup.episodes.all { it.itemId in itemIds },
            backup.episodes.map { Triple(it.itemId, it.season, it.episode) }.toSet().size == backup.episodes.size
        ).all { it }
    }
}

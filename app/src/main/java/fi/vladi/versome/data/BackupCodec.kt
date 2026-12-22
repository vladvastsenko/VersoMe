package fi.vladi.versome.data

import fi.vladi.versome.game.Catalog
import fi.vladi.versome.avatar.AvatarScene
import fi.vladi.versome.avatar.AvatarScenes
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class BackupResult(
    val id: String, val universeId: String, val characterId: String, val profile: String,
    val createdAt: Long, val catalogVersion: Int, val appearance: AvatarScene? = null
) {
    fun toRow() = ResultRow(id, universeId, characterId, profile, createdAt, catalogVersion, appearance?.let(AvatarScenes::encode))
    companion object {
        fun fromRow(row: ResultRow, includeAppearance: Boolean = false) = BackupResult(row.id, row.universeId, row.characterId, row.profile, row.createdAt, row.catalogVersion, if (includeAppearance) row.avatarScene() else null)
    }
}

@Serializable
data class CollectionBackup(
    val format: String = "VersoMe.collection",
    val schemaVersion: Int = 2,
    val catalogVersion: Int,
    val exportedAt: Long,
    val results: List<BackupResult>
)

object BackupCodec {
    const val MAX_BYTES = 8 * 1024 * 1024
    const val MAX_RESULTS = 20_000
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = false }

    fun encode(backup: CollectionBackup, catalog: Catalog): String {
        validate(backup, catalog)
        return json.encodeToString(CollectionBackup.serializer(), backup).also {
            require(it.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "Backup too large" }
        }
    }

    fun decode(bytes: ByteArray, catalog: Catalog): CollectionBackup {
        require(bytes.size <= MAX_BYTES) { "Backup too large" }
        val payload = json.decodeFromString(CollectionBackup.serializer(), bytes.decodeToString(throwOnInvalidSequence = true))
        validate(payload, catalog)
        return payload
    }

    fun validate(backup: CollectionBackup, catalog: Catalog) {
        require(backup.format == "VersoMe.collection" && backup.schemaVersion in 1..2) { "Unsupported backup format" }
        require(backup.catalogVersion in 1..catalog.version) { "Catalog version not supported" }
        require(backup.results.size <= MAX_RESULTS)
        require(backup.exportedAt in 1..4_102_444_800_000L)
        val seen = hashSetOf<String>()
        val characters = catalog.universes.flatMap { u -> u.characters.map { c -> c.id to u.id } }.toMap()
        for (row in backup.results) {
            require(row.id.length == 36 && UUID.fromString(row.id).toString() == row.id && seen.add(row.id)) { "Invalid or duplicate result ID" }
            require(characters[row.characterId] == row.universeId) { "Unknown character or universe" }
            require(row.catalogVersion in 1..backup.catalogVersion)
            row.appearance?.let { scene ->
                require(backup.schemaVersion >= 2 && AvatarScenes.valid(scene,row.universeId,row.characterId)) { "Invalid appearance snapshot" }
            }
            require(row.createdAt in 1..4_102_444_800_000L)
            val values = row.profile.split(",").map { it.toIntOrNull() }
            require(values.size == 6 && values.all { it != null && it in 0..100 }) { "Invalid statistics" }
        }
    }
}

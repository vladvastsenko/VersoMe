package fi.vladi.versome.data

import fi.vladi.versome.game.Catalog
import fi.vladi.versome.avatar.Appearance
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
    fun toRow(includeAppearance: Boolean = true) = ResultRow(id, universeId, characterId, profile, createdAt, catalogVersion, appearance?.takeIf { includeAppearance }?.let(AvatarScenes::encode))
    companion object {
        fun fromRow(row: ResultRow, includeAppearance: Boolean = false) = BackupResult(row.id, row.universeId, row.characterId, row.profile, row.createdAt, row.catalogVersion, if (includeAppearance) row.avatarScene() else null)
    }
}

@Serializable
data class CollectionBackup(
    val format: String = "VersoMe.collection",
    val schemaVersion: Int = 7,
    val catalogVersion: Int,
    val exportedAt: Long,
    val results: List<BackupResult>,
    val favorites: List<String> = emptyList(),
    val savedAppearance: Appearance? = null,
    val adventures: List<QuestRun> = emptyList(),
    val bookDrafts: List<BookDraft> = emptyList()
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
        val text = bytes.decodeToString(throwOnInvalidSequence = true)
        val payload = json.decodeFromString(CollectionBackup.serializer(), text)
        validate(payload, catalog)
        return payload
    }

    fun validate(backup: CollectionBackup, catalog: Catalog) {
        require(backup.format == "VersoMe.collection" && backup.schemaVersion in 1..7) { "Unsupported backup format" }
        require(backup.catalogVersion in 1..catalog.version) { "Catalog version not supported" }
        require(backup.results.size <= MAX_RESULTS)
        require(backup.exportedAt in 1..4_102_444_800_000L)
        require(backup.schemaVersion >= 3 || (backup.favorites.isEmpty() && backup.savedAppearance == null)) { "New fields require schema 3" }
        require(backup.schemaVersion >= 4 || backup.adventures.isEmpty())
        require(backup.schemaVersion >= 5 || backup.adventures.all { it.completedAt==null && it.completionDay==null })
        require(backup.adventures.size <= MAX_RESULTS)
        require(backup.adventures.map { it.id }.distinct().size == backup.adventures.size)
        val resultsById = backup.results.associateBy { it.id }
        require(backup.adventures.all { it.valid() && resultsById[it.resultId]?.let { row -> row.characterId==it.characterId && fi.vladi.versome.quest.QuestEngine.validForWorld(it.questId,it.path,row.universeId) }==true }) { "Invalid saved adventure" }
        require(backup.schemaVersion >= 6 || backup.bookDrafts.isEmpty())
        require(backup.bookDrafts.size<=MAX_RESULTS && backup.bookDrafts.map{it.bookId}.distinct().size==backup.bookDrafts.size)
        if(backup.schemaVersion<7)require(backup.bookDrafts.size<=backup.results.size &&
            backup.bookDrafts.map{it.resultId}.distinct().size==backup.bookDrafts.size &&
            backup.bookDrafts.all{it.bookId==it.resultId && it.updatedAt==0L})
        val runsByResult=backup.adventures.groupBy{it.resultId}
        require(backup.bookDrafts.all { draft ->
            resultsById[draft.resultId]?.let{draft.validFor(it.toRow(false),runsByResult[draft.resultId].orEmpty())}==true
        }) { "Invalid comic book draft" }
        require(backup.favorites.size <= catalog.universes.sumOf { it.characters.size })
        require(backup.favorites.distinct().size == backup.favorites.size) { "Duplicate favorite" }
        val backedUpCards = backup.results.map { it.characterId }.toSet()
        require(backup.favorites.all { it in backedUpCards }) { "Favorite must belong to backed-up collection" }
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

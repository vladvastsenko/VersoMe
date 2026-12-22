package fi.vladi.versome.data

import androidx.room.*
import fi.vladi.versome.quest.QuestEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import java.util.UUID

/** References a result, never duplicates photo, appearance or exported pixels. */
@Serializable
@Entity(tableName = "quest_runs", indices = [Index("resultId")])
data class QuestRun(
    @PrimaryKey val id: String,
    val resultId: String,
    val characterId: String,
    val questId: String,
    val path: String = "",
    val createdAt: Long,
    val completedAt: Long? = null,
    val completionDay: Long? = null
) {
    fun belongsTo(result: ResultRow): Boolean = resultId==result.id && characterId==result.characterId &&
        valid() && QuestEngine.validForWorld(questId,path,result.universeId)

    fun valid(): Boolean = runCatching {
        UUID.fromString(id).toString() == id && UUID.fromString(resultId).toString() == resultId &&
            createdAt in 1..4_102_444_800_000L && QuestEngine.valid(questId,path) &&
            completionValid()
    }.getOrDefault(false)

    /** Old completed runs have no reliable finish date, but remain valid and readable. */
    private fun completionValid(): Boolean {
        if(completedAt==null && completionDay==null) return true
        val time=completedAt ?: return false
        val day=completionDay ?: return false
        if(time !in createdAt..4_102_444_800_000L) return false
        val utcDay=Math.floorDiv(time,86_400_000L)
        if(day !in (utcDay-1)..(utcDay+1)) return false
        return QuestEngine.definition(questId)?.let { QuestEngine.complete(it,path) }==true
    }
}

@Dao
interface QuestDao {
    @Query("SELECT * FROM quest_runs ORDER BY createdAt DESC, id") fun observe(): Flow<List<QuestRun>>
    @Query("SELECT * FROM quest_runs ORDER BY createdAt DESC, id") suspend fun snapshot(): List<QuestRun>
    @Query("SELECT * FROM quest_runs WHERE id = :id LIMIT 1") suspend fun byId(id: String): QuestRun?
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun insert(run: QuestRun): Long
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun insertAll(runs: List<QuestRun>): List<Long>
    @Query("UPDATE quest_runs SET path = :next, completedAt = :completedAt, completionDay = :completionDay WHERE id = :id AND path = :expected AND completedAt IS NULL")
    suspend fun advance(id: String, expected: String, next: String, completedAt: Long?, completionDay: Long?): Int

    // Only fill missing metadata for an identical completed path. Never overwrite a different playthrough.
    @Query("UPDATE quest_runs SET completedAt = :completedAt, completionDay = :completionDay WHERE id = :id AND resultId = :resultId AND characterId = :characterId AND questId = :questId AND path = :path AND createdAt = :createdAt AND completedAt IS NULL AND completionDay IS NULL")
    suspend fun fillCompletion(id: String,resultId: String,characterId: String,questId: String,path: String,createdAt: Long,completedAt: Long,completionDay: Long): Int
    @Query("DELETE FROM quest_runs WHERE id = :id") suspend fun delete(id: String)
}

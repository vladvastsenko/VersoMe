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
    val createdAt: Long
) {
    fun belongsTo(result: ResultRow): Boolean = resultId==result.id && characterId==result.characterId &&
        valid() && QuestEngine.validForWorld(questId,path,result.universeId)

    fun valid(): Boolean = runCatching {
        UUID.fromString(id).toString() == id && UUID.fromString(resultId).toString() == resultId &&
            createdAt in 1..4_102_444_800_000L && QuestEngine.valid(questId,path)
    }.getOrDefault(false)
}

@Dao
interface QuestDao {
    @Query("SELECT * FROM quest_runs ORDER BY createdAt DESC, id") fun observe(): Flow<List<QuestRun>>
    @Query("SELECT * FROM quest_runs ORDER BY createdAt DESC, id") suspend fun snapshot(): List<QuestRun>
    @Query("SELECT * FROM quest_runs WHERE id = :id LIMIT 1") suspend fun byId(id: String): QuestRun?
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun insert(run: QuestRun): Long
    @Insert(onConflict=OnConflictStrategy.IGNORE) suspend fun insertAll(runs: List<QuestRun>): List<Long>
    @Query("UPDATE quest_runs SET path = :next WHERE id = :id AND path = :expected")
    suspend fun advance(id: String, expected: String, next: String): Int
    @Query("DELETE FROM quest_runs WHERE id = :id") suspend fun delete(id: String)
}

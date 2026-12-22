package fi.vladi.versome.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.Index
import kotlinx.coroutines.flow.Flow
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import fi.vladi.versome.quest.QuestEngine
import fi.vladi.versome.quest.QuestSeries
import fi.vladi.versome.quest.CampaignAdventures
import kotlinx.serialization.Serializable
import java.util.UUID

enum class BookCoverTheme(val id:String) {
    MIDNIGHT("midnight"), AURORA("aurora"), PAPER("paper");
    companion object { fun fromId(id:String)=entries.firstOrNull { it.id==id } }
}

/** Independent editable edition, bound to one exact saved character result. */
@Serializable
@Entity(tableName="book_drafts",indices=[Index("resultId")])
data class BookDraft(
    val resultId:String,
    val title:String = "",
    val chapterIds:String = "",
    val coverRunId:String? = null,
    val coverPanel:Int = 0,
    val theme:String = BookCoverTheme.MIDNIGHT.id,
    val includeAvatar:Boolean = true,
    @PrimaryKey val bookId:String = resultId, // schema 6 archives used resultId as the book key
    val updatedAt:Long = 0L // unknown timestamp for migrated legacy drafts
) {
    fun ids() = if(chapterIds.isEmpty()) emptyList() else chapterIds.split(',')

    fun validFor(result:ResultRow,runs:List<QuestRun>):Boolean {
        val ids=ids()
        if(result.id!=resultId || !validId(bookId) || updatedAt !in 0L..4_102_444_800_000L || !validTitle(title) || BookCoverTheme.fromId(theme)==null ||
            chapterIds.length>MAX_CHAPTERS*37 || ids.size>MAX_CHAPTERS || ids.distinct().size!=ids.size ||
            ids.any{!validId(it)}) return false
        val available=completed(result,runs).associateBy { it.id }
        if(ids.any{it !in available}) return false
        if(ids.isEmpty())return coverRunId==null && coverPanel==0
        val cover=coverRunId?.let{available[it]} ?: return false
        return coverRunId in ids && coverPanel in QuestEngine.trace(checkNotNull(QuestEngine.definition(cover.questId)),cover.path).indices
    }

    /** Removed adventures cannot leave a dangling cover or silently select another hero. */
    fun reconcile(result:ResultRow,runs:List<QuestRun>):BookDraft {
        require(result.id==resultId)
        val available=completed(result,runs).associateBy{it.id}
        val selected=ids().filter{it in available}.distinct().take(MAX_CHAPTERS)
        val retained=coverRunId?.takeIf{it in selected}
        val cover=retained ?: selected.firstOrNull()
        val scene=if(retained==null)0 else coverPanel.coerceIn(0,
            QuestEngine.trace(checkNotNull(QuestEngine.definition(available.getValue(retained).questId)),available.getValue(retained).path).lastIndex)
        return copy(title=title.takeIf { validTitle(it) }.orEmpty(),chapterIds=selected.joinToString(","),
            coverRunId=cover,coverPanel=scene,theme=BookCoverTheme.fromId(theme)?.id ?: BookCoverTheme.MIDNIGHT.id)
    }

    fun withChapters(result:ResultRow,runs:List<QuestRun>,selected:List<String>):BookDraft =
        copy(chapterIds=selected.joinToString(",")).reconcile(result,runs)

    fun asNewEdition(id:String=UUID.randomUUID().toString()):BookDraft {
        require(validId(id) && id!=bookId)
        return copy(bookId=id,updatedAt=0L)
    }

    fun selectedRuns(result:ResultRow,runs:List<QuestRun>):List<QuestRun> {
        require(validFor(result,runs))
        val byId=runs.associateBy { it.id }
        return ids().map { byId.getValue(it) }
    }

    companion object {
        const val MAX_CHAPTERS=6
        const val MAX_TITLE=64
        fun validTitle(title:String)=title.length<=MAX_TITLE && title.none { it.isISOControl() }
        private fun validId(id:String)=runCatching { UUID.fromString(id).toString()==id }.getOrDefault(false)
        fun completed(result:ResultRow,runs:List<QuestRun>):List<QuestRun> =
            runs.filter { it.belongsTo(result) && QuestEngine.complete(checkNotNull(QuestEngine.definition(it.questId)),it.path) }
                .sortedWith(compareByDescending<QuestRun>{it.createdAt}.thenBy{it.id})
        fun campaignInitial(result:ResultRow,runs:List<QuestRun>,title:String):BookDraft {
            require(validTitle(title))
            val selection=CampaignAdventures.quests.mapNotNull{CampaignAdventures.latest(result,runs,it,true)?.id}
            return BookDraft(result.id,title=title,chapterIds=selection.joinToString(","),coverRunId=selection.firstOrNull())
        }
        fun initial(result:ResultRow,runs:List<QuestRun>):BookDraft {
            val main=QuestSeries.chapters(result,runs)
            val local=completed(result,runs).firstOrNull{QuestEngine.definition(it.questId)?.worldId!=null}
            val selection=(main+listOfNotNull(local)).take(MAX_CHAPTERS).map{it.id}
            return BookDraft(result.id,chapterIds=selection.joinToString(","),coverRunId=selection.firstOrNull())
        }
    }
}

@Dao
interface BookDraftDao {
    @Query("SELECT * FROM book_drafts ORDER BY updatedAt DESC, bookId")
    fun observe():Flow<List<BookDraft>>
    @Query("SELECT * FROM book_drafts WHERE bookId = :bookId LIMIT 1")
    suspend fun byId(bookId:String):BookDraft?
    @Query("DELETE FROM book_drafts WHERE bookId = :bookId")
    suspend fun delete(bookId:String):Int
    @Query("SELECT COUNT(*) FROM book_drafts WHERE instr(',' || chapterIds || ',', ',' || :runId || ',') > 0")
    suspend fun references(runId:String):Int
    @Query("SELECT * FROM book_drafts")
    suspend fun snapshot():List<BookDraft>
    @Insert(onConflict=OnConflictStrategy.REPLACE)
    suspend fun save(draft:BookDraft)
    @Insert(onConflict=OnConflictStrategy.IGNORE)
    suspend fun insertMissing(drafts:List<BookDraft>):List<Long>
}

package fi.vladi.versome.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import fi.vladi.versome.game.Catalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class RestoreReport(val added: Int, val duplicates: Int,val booksAdded:Int,val booksSkipped:Int)
data class BackupReport(val results:Int,val books:Int)

class BackupFiles(context: Context, private val catalog: Catalog) {
    private val app = context.applicationContext
    private val db = VersoDatabase.get(app)
    private val dao = db.results()
    private val quests = db.quests()
    private val books = db.bookDrafts()
    private val prefs = Preferences(app)

    suspend fun export(uri: Uri, includeAppearance: Boolean = false): BackupReport = withContext(Dispatchers.IO) {
        val (rows, adventures, drafts) = db.withTransaction { Triple(dao.snapshot(),quests.snapshot(),books.snapshot()) }
        val settings = prefs.settings.first()
        val cards = rows.map { it.characterId }.toSet()
        val byId = rows.associateBy { it.id }
        val validRuns=adventures.filter { run -> byId[run.resultId]?.let { run.belongsTo(it) }==true }
        val grouped=validRuns.groupBy{it.resultId}
        val payload = CollectionBackup(catalogVersion = catalog.version, exportedAt = System.currentTimeMillis(),
            results = rows.map { BackupResult.fromRow(it,includeAppearance) },
            favorites = settings.favorites.filter { it in cards }.sorted(),
            savedAppearance = settings.appearance.takeIf { includeAppearance },
            adventures = validRuns,
            bookDrafts = drafts.mapNotNull { draft -> byId[draft.resultId]?.let { draft.reconcile(it,grouped[draft.resultId].orEmpty()) } })
        val data = BackupCodec.encode(payload, catalog).toByteArray(Charsets.UTF_8)
        checkNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { it.write(data) }
        BackupReport(rows.size,payload.bookDrafts.size)
    }

    suspend fun preview(uri: Uri): CollectionBackup = withContext(Dispatchers.IO) {
        val bytes = checkNotNull(app.contentResolver.openInputStream(uri)).use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= BackupCodec.MAX_BYTES) { "Backup too large" }
                output.write(buffer,0,count)
            }
            output.toByteArray()
        }
        BackupCodec.decode(bytes, catalog)
    }

    // The entire payload is validated first; Room inserts the list transactionally.
    // Existing result IDs are never replaced or deleted, even in case of conflict.
    suspend fun merge(payload: CollectionBackup, includeAppearance: Boolean = false): RestoreReport = withContext(Dispatchers.IO) {
        BackupCodec.validate(payload, catalog)
        val inserted = db.withTransaction {
            val added = dao.insertAll(payload.results.map { it.toRow(includeAppearance) }).count { it != -1L }
            // Never replace an existing adventure or bind one to a conflicting result.
            val actual = dao.snapshot().associateBy { it.id }
            val restorable=payload.adventures.filter { actual[it.resultId]?.let { row -> it.belongsTo(row) }==true }
            quests.insertAll(restorable)
            restorable.forEach { run ->
                if(run.completedAt!=null && run.completionDay!=null) quests.fillCompletion(run.id,run.resultId,run.characterId,run.questId,run.path,run.createdAt,run.completedAt,run.completionDay)
            }
            // The imported draft may only point at the same archived path. A conflicting
            // local run ID must not be used as if it were the imported chapter.
            val imported=restorable.associateBy{it.id}
            val sourceResults=payload.results.associateBy{it.id}
            val compatible=quests.snapshot().filter { local ->
                imported[local.id]?.let { it.resultId==local.resultId && it.characterId==local.characterId &&
                    it.questId==local.questId && it.path==local.path && it.createdAt==local.createdAt }==true
            }.groupBy{it.resultId}
            val booksAdded=books.insertMissing(payload.bookDrafts.mapNotNull { draft ->
                actual[draft.resultId]?.takeIf{ row -> sourceResults[draft.resultId]?.let{
                    it.characterId==row.characterId && it.universeId==row.universeId && it.createdAt==row.createdAt
                }==true }?.takeIf{draft.validFor(it,compatible[draft.resultId].orEmpty())}?.let{draft}
            }).count{it != -1L}
            added to booksAdded
        }
        // A conflicting result ID is not overwritten, so import favorites only for cards actually unlocked.
        val unlocked = dao.unlocked().toSet()
        prefs.mergeCollectionPreferences(payload.favorites.filter { it in unlocked }.toSet(),
            payload.savedAppearance.takeIf { includeAppearance })
        RestoreReport(inserted.first, payload.results.size-inserted.first,inserted.second,payload.bookDrafts.size-inserted.second)
    }
}

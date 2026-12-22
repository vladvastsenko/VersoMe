package fi.vladi.versome.data

import android.content.Context
import android.net.Uri
import fi.vladi.versome.game.Catalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class RestoreReport(val added: Int, val duplicates: Int)

class BackupFiles(context: Context, private val catalog: Catalog) {
    private val app = context.applicationContext
    private val dao = VersoDatabase.get(app).results()

    suspend fun export(uri: Uri, includeAppearance: Boolean = false): Int = withContext(Dispatchers.IO) {
        val rows = dao.snapshot()
        val payload = CollectionBackup(catalogVersion = catalog.version, exportedAt = System.currentTimeMillis(),
            results = rows.map { BackupResult.fromRow(it,includeAppearance) })
        val data = BackupCodec.encode(payload, catalog).toByteArray(Charsets.UTF_8)
        checkNotNull(app.contentResolver.openOutputStream(uri, "wt")).use { it.write(data) }
        rows.size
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
    suspend fun merge(payload: CollectionBackup): RestoreReport = withContext(Dispatchers.IO) {
        BackupCodec.validate(payload, catalog)
        val inserted = dao.insertAll(payload.results.map { it.toRow() }).count { it != -1L }
        RestoreReport(inserted, payload.results.size-inserted)
    }
}

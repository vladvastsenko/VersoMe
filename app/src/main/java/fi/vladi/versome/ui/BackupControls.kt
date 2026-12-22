package fi.vladi.versome.ui

import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fi.vladi.versome.data.BackupFiles
import fi.vladi.versome.data.CollectionBackup
import fi.vladi.versome.game.Catalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
internal fun BackupControls(catalog: Catalog, lang: String) {
    val context = LocalContext.current
    val files = remember(context,catalog) { BackupFiles(context,catalog) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<CollectionBackup?>(null) }
    var includeAppearance by rememberSaveable { mutableStateOf(false) }
    var pendingAppearance by rememberSaveable { mutableStateOf(false) }
    var restoreAppearance by remember { mutableStateOf(false) }
    fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true; status = ""
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                status = tr(lang, TextKey.BACKUP_COULD_NOT_BE_READ_OR_SAVED_CHECK_ITS_FORMAT_AND)
            }
            finally { busy = false }
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) perform {
            val report = files.export(uri,pendingAppearance)
            status = tr(lang, TextKey.BACKUP_SAVED_RESULTS, report.results)+" · "+tr(lang,TextKey.BOOK_LIBRARY_COUNT,report.books)
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) perform { restoreAppearance = false; preview = files.preview(uri) }
    }
    HorizontalDivider()
    Text(tr(lang, TextKey.COLLECTION_BACKUP), fontWeight = FontWeight.Bold)
    Text(tr(lang, TextKey.SAVE_YOUR_COLLECTION_FAVORITES_AND_TEST_HISTORY_TO_A_LO),
        style = MaterialTheme.typography.bodySmall)
    Text(tr(lang, TextKey.QUEST_BACKUP_INFO), style = MaterialTheme.typography.bodySmall)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(tr(lang, TextKey.INCLUDE_SAVED_AVATAR_AND_PERSONAL_PORTRAITS),Modifier.weight(1f))
        Switch(checked = includeAppearance,onCheckedChange = { includeAppearance = it },enabled = !busy)
    }
    Text(tr(lang, TextKey.OFF_BY_DEFAULT_NO_SELFIES_OR_ORIGINAL_PHOTOGRAPHS_ARE_I),style=MaterialTheme.typography.bodySmall)
    OutlinedButton(onClick = { pendingAppearance=includeAppearance; export.launch("VersoMe_collection_${LocalDate.now()}.json") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        Text(tr(lang, TextKey.CREATE_BACKUP))
    }
    OutlinedButton(onClick = { restore.launch(arrayOf("application/json","text/plain","application/octet-stream")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        Text(tr(lang, TextKey.RESTORE_FROM_FILE))
    }
    if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
    preview?.let { payload ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text(tr(lang, TextKey.MERGE_COLLECTION)) },
            text = {
                Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text(tr(lang, TextKey.RESULTS_FAVORITES_EXISTING_CARDS_WILL_NOT_BE_OVERWRITTE, payload.results.size, payload.favorites.size))
                    Text(tr(lang, TextKey.QUEST_BACKUP_COUNT, payload.adventures.size))
                    Text(tr(lang, TextKey.BOOK_LIBRARY_COUNT, payload.bookDrafts.size))
                    val personalCount = payload.results.count { it.appearance != null }
                    if(personalCount>0 || payload.savedAppearance!=null) {
                        Text(tr(lang, TextKey.PERSONAL_PORTRAITS, personalCount))
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Checkbox(checked=restoreAppearance,onCheckedChange={restoreAppearance=it})
                            Text(tr(lang, TextKey.RESTORE_PERSONAL_APPEARANCE))
                        }
                        Text(tr(lang, TextKey.A_SAVED_AVATAR_IS_RESTORED_ONLY_IF_NONE_IS_ALREADY_SAVE),
                            style=MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    preview = null
                    perform {
                        val report = files.merge(payload,restoreAppearance)
                        status = tr(lang, TextKey.ADDED_ALREADY_PRESENT, report.added, report.duplicates)+"\n"+tr(lang,TextKey.BOOK_RESTORE_REPORT,report.booksAdded,report.booksSkipped)
                    }
                }, enabled = !busy) { Text(tr(lang, TextKey.RESTORE)) }
            },
            dismissButton = { TextButton(onClick = { preview = null }) { Text(tr(lang, TextKey.CANCEL)) } }
        )
    }
}

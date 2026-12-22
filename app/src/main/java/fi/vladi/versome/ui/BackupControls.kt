package fi.vladi.versome.ui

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
    fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true; status = ""
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                status = tr(lang, "Backup could not be read or saved. Check its format and available storage.", "Не удалось прочитать или сохранить копию. Проверьте формат файла и свободное место.")
            }
            finally { busy = false }
        }
    }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) perform {
            val count = files.export(uri,pendingAppearance)
            status = tr(lang,"Backup saved: $count results.", "Копия сохранена: $count результатов.")
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) perform { preview = files.preview(uri) }
    }
    HorizontalDivider()
    Text(tr(lang,"Collection backup","Резервная копия коллекции"), fontWeight = FontWeight.Bold)
    Text(tr(lang,"Save your collection and test history to a local JSON file. Restore adds only missing results. Your existing results and settings remain unchanged.",
        "Сохрани коллекцию и историю тестов в локальный файл JSON. При восстановлении добавляются только недостающие результаты. Текущие результаты и настройки сохраняются."),
        style = MaterialTheme.typography.bodySmall)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(tr(lang,"Include personal avatar settings in backup","Включить параметры внешности карточек в копию"),Modifier.weight(1f))
        Switch(checked = includeAppearance,onCheckedChange = { includeAppearance = it },enabled = !busy)
    }
    Text(tr(lang,"Off by default. No selfies or original photographs are included.","По умолчанию выключено. Селфи и исходные фотографии не включаются."),style=MaterialTheme.typography.bodySmall)
    OutlinedButton(onClick = { pendingAppearance=includeAppearance; export.launch("VersoMe_collection_${LocalDate.now()}.json") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        Text(tr(lang,"Create backup","Создать резервную копию"))
    }
    OutlinedButton(onClick = { restore.launch(arrayOf("application/json","text/plain","application/octet-stream")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        Text(tr(lang,"Restore from file","Восстановить из файла"))
    }
    if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
    preview?.let { payload ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text(tr(lang,"Merge collection?","Объединить коллекции?")) },
            text = { Text(tr(lang, "The backup contains ${payload.results.size} results. Existing results will not be overwritten. Personal portraits included: ${payload.results.count { it.appearance != null }}.",
                "В резервной копии ${payload.results.size} результатов. Имеющиеся результаты не будут перезаписаны. Персональных портретов: ${payload.results.count { it.appearance != null }}.")) },
            confirmButton = {
                TextButton(onClick = {
                    preview = null
                    perform {
                        val report = files.merge(payload)
                        status = tr(lang,"Added: ${report.added}. Already present: ${report.duplicates}.",
                            "Добавлено: ${report.added}. Уже существует: ${report.duplicates}.")
                    }
                }, enabled = !busy) { Text(tr(lang,"Restore","Восстановить")) }
            },
            dismissButton = { TextButton(onClick = { preview = null }) { Text(tr(lang,"Cancel","Отмена")) } }
        )
    }
}

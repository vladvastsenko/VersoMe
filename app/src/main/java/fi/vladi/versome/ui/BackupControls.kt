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
    var restoreAppearance by remember { mutableStateOf(false) }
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
        if (uri != null) perform { restoreAppearance = false; preview = files.preview(uri) }
    }
    HorizontalDivider()
    Text(tr(lang,"Collection backup","Резервная копия коллекции"), fontWeight = FontWeight.Bold)
    Text(tr(lang,"Save your collection, favorites and test history to a local JSON file. Restore merges missing results and favorites without replacing existing cards.",
        "Сохрани коллекцию, избранное и историю тестов в локальный файл JSON. При восстановлении добавляются недостающие результаты и избранное без перезаписи карточек."),
        style = MaterialTheme.typography.bodySmall)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(tr(lang,"Include saved avatar and personal portraits","Включить сохранённый аватар и персональные портреты"),Modifier.weight(1f))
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
            text = {
                Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    Text(tr(lang,"Results: ${payload.results.size}. Favorites: ${payload.favorites.size}. Existing cards will not be overwritten.",
                        "Результатов: ${payload.results.size}. Избранных: ${payload.favorites.size}. Имеющиеся карточки не будут перезаписаны."))
                    val personalCount = payload.results.count { it.appearance != null }
                    if(personalCount>0 || payload.savedAppearance!=null) {
                        Text(tr(lang,"Personal portraits: $personalCount","Персональных портретов: $personalCount"))
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Checkbox(checked=restoreAppearance,onCheckedChange={restoreAppearance=it})
                            Text(tr(lang,"Restore personal appearance","Восстановить персональную внешность"))
                        }
                        Text(tr(lang,"A saved avatar is restored only if none is already saved. Previously opened cards are never overwritten.",
                            "Личный аватар восстанавливается, только если его ещё нет. Уже открытые карточки не перезаписываются."),
                            style=MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    preview = null
                    perform {
                        val report = files.merge(payload,restoreAppearance)
                        status = tr(lang,"Added: ${report.added}. Already present: ${report.duplicates}.",
                            "Добавлено: ${report.added}. Уже существует: ${report.duplicates}.")
                    }
                }, enabled = !busy) { Text(tr(lang,"Restore","Восстановить")) }
            },
            dismissButton = { TextButton(onClick = { preview = null }) { Text(tr(lang,"Cancel","Отмена")) } }
        )
    }
}

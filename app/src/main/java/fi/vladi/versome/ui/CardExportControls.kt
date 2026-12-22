package fi.vladi.versome.ui

import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr

import android.content.Intent
import android.os.Build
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
import fi.vladi.versome.export.CardFiles
import fi.vladi.versome.export.CardFormat
import fi.vladi.versome.export.CardRequest
import fi.vladi.versome.game.Character
import fi.vladi.versome.avatar.AvatarScene
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun CardExportControls(character: Character, lang: String, user: String, avatar: AvatarScene? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var formatName by rememberSaveable { mutableStateOf(CardFormat.FULL.name) }
    var includeName by rememberSaveable { mutableStateOf(true) }
    var includeAvatar by rememberSaveable { mutableStateOf(true) }
    var pendingAvatar by rememberSaveable { mutableStateOf(true) }
    var pendingFormat by rememberSaveable { mutableStateOf(CardFormat.FULL.name) }
    var pendingName by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun request() = CardRequest(character, lang, if (includeName) user else "", CardFormat.valueOf(formatName), avatar?.takeIf { includeAvatar })
    fun perform(action: suspend () -> String) {
        if (busy) return
        busy = true; status = ""
        scope.launch {
            try { status = action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { status = tr(lang, TextKey.COULD_NOT_EXPORT_THE_IMAGE_PLEASE_RETRY) }
            finally { busy = false }
        }
    }
    val document = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) {
            val req = CardRequest(character, lang, pendingName, CardFormat.valueOf(pendingFormat),avatar?.takeIf { pendingAvatar })
            perform {
                CardFiles.toDocument(context, req, uri)
                tr(lang, TextKey.IMAGE_SAVED)
            }
        }
    }
    Text(tr(lang, TextKey.EXPORT_CARD), fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(CardFormat.FULL to tr(lang, TextKey.FULL), CardFormat.SOCIAL to tr(lang, TextKey.POST), CardFormat.STORY to tr(lang, TextKey.STORY)).forEach { (format,label) ->
            FilterChip(selected = formatName == format.name, onClick = { formatName = format.name }, label = { Text(label) }, enabled = !busy)
        }
    }
    Text(when (CardFormat.valueOf(formatName)) {
        CardFormat.FULL -> tr(lang, TextKey.FULL_INFORMATION_AND_ALL_GAME_STATISTICS)
        CardFormat.SOCIAL -> tr(lang, TextKey.COMPACT_1080_1350_IMAGE)
        CardFormat.STORY -> tr(lang, TextKey.VERTICAL_1080_1920_IMAGE)
    }, style = MaterialTheme.typography.bodySmall)
    if (avatar != null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(tr(lang, TextKey.INCLUDE_MY_AVATAR),Modifier.weight(1f))
            Switch(checked=includeAvatar,onCheckedChange={includeAvatar=it},enabled=!busy)
        }
    }
    if (user.isNotBlank()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(tr(lang, TextKey.INCLUDE_MY_NAME), Modifier.weight(1f))
            Switch(checked = includeName, onCheckedChange = { includeName = it }, enabled = !busy)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            enabled = !busy,
            modifier = Modifier.weight(1f),
            onClick = {
                val req = request()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    perform {
                        CardFiles.toGallery(context,req)
                        tr(lang, TextKey.SAVED_TO_PICTURES_VERSOME)
                    }
                } else {
                    pendingFormat = req.format.name; pendingName = req.name; pendingAvatar=req.avatar!=null
                    document.launch(CardFiles.filename(req))
                }
            }
        ) { Text(tr(lang, TextKey.SAVE_PNG)) }
        OutlinedButton(
            enabled = !busy,
            modifier = Modifier.weight(1f),
            onClick = {
                val req = request()
                perform {
                    val uri = CardFiles.forSharing(context, req)
                    context.startActivity(Intent.createChooser(CardFiles.shareIntent(uri), tr(lang, TextKey.SHARE_CARD)))
                    tr(lang, TextKey.CHOOSE_WHERE_TO_SHARE_YOUR_IMAGE)
                }
            }
        ) { Text(tr(lang, TextKey.SHARE)) }
    }
    if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
}

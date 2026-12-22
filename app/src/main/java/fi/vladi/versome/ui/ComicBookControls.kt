package fi.vladi.versome.ui

import android.content.Intent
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
import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.export.ComicBookFiles
import fi.vladi.versome.export.ComicBookRequest
import fi.vladi.versome.export.ComicBookEdition
import fi.vladi.versome.export.ComicRequest
import fi.vladi.versome.game.Character
import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr
import fi.vladi.versome.quest.QuestEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ComicBookControls(result:ResultRow,character:Character,chapters:List<QuestRun>,series:Boolean,lang:String,parentBusy:Boolean,edition:ComicBookEdition?=null,avatarOverride:Boolean?=null) {
    if(chapters.isEmpty())return
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val signature=result.id+"|"+lang+"|"+series+"|"+edition+"|"+avatarOverride+"|"+result.avatarScene()+"|"+chapters.joinToString("|"){"${it.id}:${it.path}"}
    // Prevent the Android document picker from exporting a different character/edition on return.
    var pendingSignature by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingAvatar by rememberSaveable { mutableStateOf(false) }
    var avatarChoice by rememberSaveable(result.id,series) { mutableStateOf(true) }
    val includeAvatar=avatarOverride?:avatarChoice
    var busy by remember { mutableStateOf(false) }
    var status by remember(signature) { mutableStateOf("") }

    fun request(personal:Boolean):ComicBookRequest {
        require(chapters.all { it.belongsTo(result) && it.characterId==character.id && it.valid() })
        val avatar=result.avatarScene()?.takeIf{personal}
        return ComicBookRequest(chapters.map{run->
            ComicRequest(result.universeId,character,avatar,checkNotNull(QuestEngine.definition(run.questId)),run.path,lang)
        },series,edition)
    }
    fun perform(action:suspend ()->String) {
        if(busy)return
        busy=true;status=""
        scope.launch {
            try { status=action() }
            catch(e:CancellationException){throw e}
            catch(_:Exception){status=tr(lang,TextKey.BOOK_PDF_ERROR)}
            finally{busy=false}
        }
    }
    val document=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
        val expected=pendingSignature
        pendingSignature=null
        if(uri!=null && expected==signature)perform {
            val book=request(pendingAvatar)
            ComicBookFiles.toDocument(context,book,uri)
            tr(lang,TextKey.BOOK_PDF_SAVED)
        }
        else if(uri!=null)status=tr(lang,TextKey.BOOK_PDF_ERROR)
    }
    if(!series && edition==null)Text(tr(lang,TextKey.BOOK_TITLE),fontWeight=FontWeight.Bold)
    val enabled=!busy && !parentBusy && pendingSignature==null
    if(result.avatarScene()!=null && avatarOverride==null)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text(tr(lang,TextKey.INCLUDE_MY_AVATAR),Modifier.weight(1f))
        Switch(checked=includeAvatar,onCheckedChange={avatarChoice=it},enabled=enabled)
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Button(enabled=enabled,modifier=Modifier.weight(1f),onClick={
            try{
                val book=request(includeAvatar)
                pendingAvatar=includeAvatar
                pendingSignature=signature
                document.launch(ComicBookFiles.filename(book))
            }catch(_:Exception){pendingSignature=null;status=tr(lang,TextKey.BOOK_PDF_ERROR)}
        }){Text(tr(lang,TextKey.BOOK_SAVE_PDF))}
        OutlinedButton(enabled=enabled,modifier=Modifier.weight(1f),onClick={
            perform {
                val book=request(includeAvatar)
                val uri=ComicBookFiles.forSharing(context,book)
                context.startActivity(Intent.createChooser(ComicBookFiles.shareIntent(uri),tr(lang,TextKey.BOOK_TITLE)))
                ""
            }
        }){Text(tr(lang,TextKey.BOOK_SHARE_PDF))}
    }
    if(busy){
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(tr(lang,TextKey.BOOK_PDF_GENERATING),style=MaterialTheme.typography.bodySmall)
    }
    if(status.isNotBlank())Text(status,style=MaterialTheme.typography.bodySmall)
}

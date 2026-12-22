package fi.vladi.versome.ui

import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import fi.vladi.versome.AvatarDraft
import fi.vladi.versome.avatar.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
internal fun AvatarImage(scene: AvatarScene, modifier: Modifier, description:String?, size:Int=600) {
    val context=LocalContext.current.applicationContext
    data class PreviewState(val image:ImageBitmap?=null,val failed:Boolean=false)
    val preview by produceState(PreviewState(),scene,size) {
        try {
            // Coalesce rapid slider edits, then render off the UI thread.
            delay(65)
            value=PreviewState(withContext(Dispatchers.Default){AvatarRenderer.render(context,scene,size).asImageBitmap()})
        }catch(e:CancellationException){throw e}
        catch(_:Exception){value=PreviewState(failed=true)}
    }
    preview.image?.let { Image(it,description,modifier,contentScale=ContentScale.Crop) }
        ?: Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center){
            if(preview.failed) Text("!",style=MaterialTheme.typography.headlineMedium)
            else CircularProgressIndicator(modifier=Modifier.size(28.dp))
        }
}

@Composable
internal fun AvatarStudio(
    draft:AvatarDraft, previewCharacterId:String, previewWorldId:String, remembered:Appearance?,
    lang:String, busy:Boolean, saveError:Boolean, onEdit:(Appearance)->Unit, onContinue:(Boolean,Boolean)->Unit, onCancel:()->Unit
) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val appearance=draft.appearance
    val latestAppearance by rememberUpdatedState(appearance)
    var cameraOpen by rememberSaveable { mutableStateOf(false) }
    var analyzing by remember { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("") }
    var rememberProfile by rememberSaveable { mutableStateOf(false) }
    var geometryOpen by rememberSaveable { mutableStateOf(false) }
    val enabled=!busy && !analyzing && !cameraOpen
    val isTest=draft.worldId!=null
    fun report(result:FaceAnalysis){
        when(result){
            is FaceAnalysis.Ready->{
                onEdit(latestAppearance.copy(geometry=result.geometry));geometryOpen=true
                status=tr(lang, TextKey.FACE_SHAPE_APPLIED_ADJUST_ANY_FEATURE_BELOW)
            }
            FaceAnalysis.Problem.NO_FACE->status=tr(lang, TextKey.NO_FACE_FOUND_TRY_A_CLEAR_FRONTAL_PHOTO)
            FaceAnalysis.Problem.MULTIPLE_FACES->status=tr(lang, TextKey.CHOOSE_A_PHOTO_SHOWING_ONLY_ONE_FACE)
            FaceAnalysis.Problem.TOO_SMALL->status=tr(lang, TextKey.MOVE_CLOSER_OR_SELECT_A_LARGER_FACE)
            FaceAnalysis.Problem.TURNED_FACE->status=tr(lang, TextKey.LOOK_DIRECTLY_AT_THE_CAMERA_WITHOUT_TILTING_YOUR_HEAD)
            FaceAnalysis.Problem.MISSING_FEATURES->status=tr(lang, TextKey.SOME_FEATURES_ARE_UNCLEAR_TRY_ANOTHER_PHOTO_OR_EDIT_MAN)
        }
    }
    fun analyze(action:suspend ()->FaceAnalysis, cleanup:()->Unit={}){
        if(analyzing || busy){cleanup();return}
        analyzing=true;status=""
        // UNDISPATCHED enters try/finally before first suspension; a captured bitmap is
        // released even when navigation cancels the coroutine.
        scope.launch(start=CoroutineStart.UNDISPATCHED){
            try { report(action()) }
            catch(e:CancellationException){throw e}
            catch(_:Exception){status=tr(lang, TextKey.COULD_NOT_ANALYZE_THIS_IMAGE_YOU_CAN_TRY_ANOTHER_OR_EDI)}
            finally { cleanup();analyzing=false }
        }
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){ uri->
        if(uri!=null) analyze({PhotoInput.analyzeSelection(context.applicationContext,uri)})
    }
    val cameraPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        if(granted) cameraOpen=true else status=tr(lang, TextKey.CAMERA_ACCESS_DECLINED_GALLERY_AND_MANUAL_EDITING_STILL)
    }
    BackHandler(cameraOpen){cameraOpen=false}
    val editor: @Composable () -> Unit = {
        Text(if(isTest)tr(lang, TextKey.ANSWERS_ALONE_DETERMINE_CHARACTER_AND_RARITY_PERSONALIZ)
            else tr(lang, TextKey.CREATE_AN_APPEARANCE_TO_REUSE_IN_FUTURE_TESTS),style=MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(enabled=enabled,modifier=Modifier.weight(1f),onClick={
                if(ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) cameraOpen=true
                else cameraPermission.launch(Manifest.permission.CAMERA)
            }){Text(tr(lang, TextKey.TAKE_SELFIE))}
            OutlinedButton(enabled=enabled,modifier=Modifier.weight(1f),onClick={
                try { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                catch(_:Exception){status=tr(lang, TextKey.PHOTO_PICKER_UNAVAILABLE_USE_MANUAL_EDITING)}
            }){Text(tr(lang, TextKey.CHOOSE_PHOTO))}
        }
        Text(tr(lang, TextKey.THE_ORIGINAL_IMAGE_IS_PROCESSED_ON_YOUR_DEVICE_AND_NOT),
            style=MaterialTheme.typography.bodySmall)
        if(analyzing){LinearProgressIndicator(modifier=Modifier.fillMaxWidth());Text(tr(lang, TextKey.ANALYZING_FACE_LOCALLY))}
        if(status.isNotBlank()) Text(status,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.primary)
        if(remembered!=null) OutlinedButton(onClick={onEdit(remembered);status=tr(lang, TextKey.SAVED_APPEARANCE_LOADED)},enabled=enabled,modifier=Modifier.fillMaxWidth()){
            Text(tr(lang, TextKey.USE_MY_SAVED_APPEARANCE))
        }
        Text(tr(lang, TextKey.STYLE),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
        val g=appearance.geometry
        OptionPicker(tr(lang, TextKey.SKIN_PALETTE),appearance.palette,SkinPalette.entries,
            listOf(TextKey.SKIN_PEACH, TextKey.SKIN_TAN, TextKey.SKIN_BROWN, TextKey.SKIN_DEEP_BROWN, TextKey.SKIN_OLIVE, TextKey.SKIN_GREEN, TextKey.SKIN_LAVENDER, TextKey.SKIN_METALLIC),lang,enabled){onEdit(appearance.copy(palette=it))}
        OptionPicker(tr(lang, TextKey.HAIR_STYLE),appearance.hair,Hair.entries,
            listOf(TextKey.HAIR_STYLE_NONE, TextKey.HAIR_STYLE_SHORT, TextKey.HAIR_STYLE_WAVY, TextKey.HAIR_STYLE_CURLY, TextKey.HAIR_STYLE_LONG, TextKey.HAIR_STYLE_BRAIDS, TextKey.HAIR_STYLE_CREST),lang,enabled){onEdit(appearance.copy(hair=it))}
        OptionPicker(tr(lang, TextKey.HAIR_COLOR),appearance.hairColor,HairColor.entries,
            listOf(TextKey.HAIR_COLOR_BLACK, TextKey.HAIR_COLOR_BROWN, TextKey.HAIR_COLOR_BLOND, TextKey.HAIR_COLOR_AUBURN, TextKey.HAIR_COLOR_SILVER, TextKey.HAIR_COLOR_BLUE, TextKey.HAIR_COLOR_PURPLE, TextKey.HAIR_COLOR_GREEN),lang,enabled){onEdit(appearance.copy(hairColor=it))}
        OptionPicker(tr(lang, TextKey.EYE_COLOR),appearance.eyeColor,EyeColor.entries,
            listOf(TextKey.EYE_COLOR_BROWN, TextKey.EYE_COLOR_BLUE, TextKey.EYE_COLOR_GREEN, TextKey.EYE_COLOR_GRAY, TextKey.EYE_COLOR_AMBER, TextKey.EYE_COLOR_VIOLET, TextKey.EYE_COLOR_GLOW),lang,enabled){onEdit(appearance.copy(eyeColor=it))}
        OptionPicker(tr(lang, TextKey.BEARD),appearance.beard,Beard.entries,
            listOf(TextKey.BEARD_NONE, TextKey.BEARD_STUBBLE, TextKey.BEARD_GOATEE, TextKey.BEARD_FULL),lang,enabled){onEdit(appearance.copy(beard=it))}
        OptionPicker(tr(lang, TextKey.MOUSTACHE),appearance.moustache,Moustache.entries,
            listOf(TextKey.MOUSTACHE_NONE, TextKey.MOUSTACHE_SHORT, TextKey.MOUSTACHE_CURLY),lang,enabled){onEdit(appearance.copy(moustache=it))}
        OptionPicker(tr(lang, TextKey.GLASSES),appearance.glasses,Glasses.entries,
            listOf(TextKey.GLASSES_NONE, TextKey.GLASSES_ROUND, TextKey.GLASSES_SQUARE, TextKey.GLASSES_VISOR),lang,enabled){onEdit(appearance.copy(glasses=it))}
        OptionPicker(tr(lang, TextKey.EXTRA),appearance.extra,Extra.entries,
            listOf(TextKey.EXTRA_NONE, TextKey.EXTRA_FRECKLES, TextKey.EXTRA_STAR_MARK, TextKey.EXTRA_GLOWING_MARKS),lang,enabled){onEdit(appearance.copy(extra=it))}
        OutlinedButton(onClick={geometryOpen=!geometryOpen},enabled=enabled,modifier=Modifier.fillMaxWidth()){
            Text(if(geometryOpen)tr(lang, TextKey.HIDE_FACE_SHAPE) else tr(lang, TextKey.ADJUST_FACE_SHAPE_11_CONTROLS))
        }
        if(geometryOpen){
            Text(tr(lang, TextKey.FACE_SHAPE_CONTROLS_ARE_ARTISTIC_NOT_BIOMETRIC_MEASUREM),style=MaterialTheme.typography.bodySmall)
            ShapeSlider(tr(lang, TextKey.FACE_WIDTH),g.faceWidth,enabled){onEdit(appearance.copy(geometry=g.copy(faceWidth=it)))}
            ShapeSlider(tr(lang, TextKey.JAW_WIDTH),g.jawWidth,enabled){onEdit(appearance.copy(geometry=g.copy(jawWidth=it)))}
            ShapeSlider(tr(lang, TextKey.EYE_SPACING),g.eyeSpacing,enabled){onEdit(appearance.copy(geometry=g.copy(eyeSpacing=it)))}
            ShapeSlider(tr(lang, TextKey.EYE_WIDTH),g.eyeWidth,enabled){onEdit(appearance.copy(geometry=g.copy(eyeWidth=it)))}
            ShapeSlider(tr(lang, TextKey.EYE_OPENING),g.eyeOpening,enabled){onEdit(appearance.copy(geometry=g.copy(eyeOpening=it)))}
            ShapeSlider(tr(lang, TextKey.NOSE_WIDTH),g.noseWidth,enabled){onEdit(appearance.copy(geometry=g.copy(noseWidth=it)))}
            ShapeSlider(tr(lang, TextKey.NOSE_LENGTH),g.noseLength,enabled){onEdit(appearance.copy(geometry=g.copy(noseLength=it)))}
            ShapeSlider(tr(lang, TextKey.MOUTH_WIDTH),g.mouthWidth,enabled){onEdit(appearance.copy(geometry=g.copy(mouthWidth=it)))}
            ShapeSlider(tr(lang, TextKey.LIP_FULLNESS),g.lipFullness,enabled){onEdit(appearance.copy(geometry=g.copy(lipFullness=it)))}
            ShapeSlider(tr(lang, TextKey.BROW_HEIGHT),g.browHeight,enabled){onEdit(appearance.copy(geometry=g.copy(browHeight=it)))}
            ShapeSlider(tr(lang, TextKey.BROW_TILT),g.browTilt,enabled){onEdit(appearance.copy(geometry=g.copy(browTilt=it)))}
        }
        TextButton(onClick={onEdit(Appearance());status=""},enabled=enabled){Text(tr(lang, TextKey.RESET_APPEARANCE))}
        if(isTest) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text(tr(lang, TextKey.REMEMBER_FOR_FUTURE_TESTS));Text(tr(lang, TextKey.ONLY_THE_EDITABLE_SETTINGS),style=MaterialTheme.typography.bodySmall)}
                Switch(checked=rememberProfile,onCheckedChange={rememberProfile=it},enabled=enabled)
            }
        }
    }
    BoxWithConstraints(Modifier.widthIn(max=880.dp).fillMaxSize().padding(12.dp)) {
        val wide=maxWidth>=600.dp && maxHeight>=320.dp
        val previewSize=if(wide) minOf(320.dp,maxHeight-140.dp) else maxOf(112.dp,minOf(218.dp,maxHeight*.35f))
        val previewContent: @Composable () -> Unit = {
            Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
                AvatarImage(AvatarScenes.create(previewWorldId,previewCharacterId,appearance),
                    Modifier.size(previewSize).clip(RoundedCornerShape(24.dp)),
                    tr(lang, TextKey.AVATAR_PREVIEW))
            }
            Text(tr(lang, TextKey.PREVIEW_COSTUME_DEPENDS_ON_QUIZ_RESULT),
                style=MaterialTheme.typography.labelSmall)
        }
        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(tr(lang, TextKey.AVATAR_STUDIO),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            if(cameraOpen) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                    SelfieCamera(lang,onPhoto={bitmap:Bitmap->
                        cameraOpen=false
                        analyze({LocalFaceDetector.analyze(bitmap)},{bitmap.recycle()})
                    },onCancel={cameraOpen=false})
                }
            } else {
                if(wide){
                    Row(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(16.dp)){
                        Column(Modifier.weight(0.9f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){previewContent()}
                        Column(Modifier.weight(1.1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){editor()}
                    }
                } else {
                    previewContent()
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){editor()}
                }
                if(saveError)Text(tr(lang, TextKey.COULD_NOT_SAVE_YOUR_CHOICE_PLEASE_RETRY),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(onClick={if(isTest)onContinue(false,false) else onCancel()},enabled=enabled,modifier=Modifier.weight(1f)) {
                        Text(if(isTest)tr(lang, TextKey.ORIGINAL_CARD) else tr(lang, TextKey.CANCEL))
                    }
                    Button(onClick={onContinue(true,rememberProfile)},enabled=enabled,modifier=Modifier.weight(1f)){
                        Text(if(isTest)tr(lang, TextKey.START_WITH_AVATAR) else tr(lang, TextKey.SAVE_APPEARANCE))
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> OptionPicker(label:String,value:T,values:List<T>,keys:List<TextKey>,lang:String,enabled:Boolean,onChange:(T)->Unit){
    var open by remember{mutableStateOf(false)}
    require(keys.size == values.size)
    val names=keys.map { tr(lang,it) }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        Text(label,Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
        Box(Modifier.weight(1.15f)){
            OutlinedButton(enabled=enabled,onClick={open=true},modifier=Modifier.fillMaxWidth()){
                Text(names[values.indexOf(value).coerceAtLeast(0)])
            }
            DropdownMenu(expanded=open,onDismissRequest={open=false}){
                values.forEachIndexed{i,v->DropdownMenuItem(text={Text(names[i])},onClick={open=false;onChange(v)})}
            }
        }
    }
}
@Composable
private fun ShapeSlider(label:String,value:Int,enabled:Boolean,onChange:(Int)->Unit){
    Column(Modifier.fillMaxWidth()){
        Row(Modifier.fillMaxWidth()){Text(label,Modifier.weight(1f));Text("$value",style=MaterialTheme.typography.labelMedium)}
        Slider(value=value.toFloat(),onValueChange={onChange((it/5f).roundToInt().coerceIn(0,20)*5)},valueRange=0f..100f,steps=19,enabled=enabled)
    }
}

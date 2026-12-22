package fi.vladi.versome.ui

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
                status=tr(lang,"Face shape applied. Adjust any feature below.","Геометрия лица применена. При желании настрой черты вручную.")
            }
            FaceAnalysis.Problem.NO_FACE->status=tr(lang,"No face found. Try a clear frontal photo.","Лицо не найдено. Попробуй чёткое фото анфас.")
            FaceAnalysis.Problem.MULTIPLE_FACES->status=tr(lang,"Choose a photo showing only one face.","Выбери фото, на котором только одно лицо.")
            FaceAnalysis.Problem.TOO_SMALL->status=tr(lang,"Move closer or select a larger face.","Подойди ближе или выбери более крупное фото лица.")
            FaceAnalysis.Problem.TURNED_FACE->status=tr(lang,"Look directly at the camera without tilting your head.","Смотри прямо в камеру, не наклоняя голову.")
            FaceAnalysis.Problem.MISSING_FEATURES->status=tr(lang,"Some features are unclear. Try another photo or edit manually.","Часть черт не видна. Попробуй другое фото или настрой вручную.")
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
            catch(_:Exception){status=tr(lang,"Could not analyze this image. You can try another or edit manually.","Не удалось обработать фото. Можно выбрать другое или настроить вручную.")}
            finally { cleanup();analyzing=false }
        }
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){ uri->
        if(uri!=null) analyze({PhotoInput.analyzeSelection(context.applicationContext,uri)})
    }
    val cameraPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->
        if(granted) cameraOpen=true else status=tr(lang,"Camera access declined. Gallery and manual editing still work.","Доступ к камере не предоставлен. Галерея и ручные настройки доступны.")
    }
    BackHandler(cameraOpen){cameraOpen=false}
    val editor: @Composable () -> Unit = {
        Text(if(isTest)tr(lang,"Answers alone determine character and rarity. Personalization is optional.","Персонаж и редкость зависят только от ответов. Персонализация необязательна.")
            else tr(lang,"Create an appearance to reuse in future tests.","Создай внешность для будущих тестов."),style=MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Button(enabled=enabled,modifier=Modifier.weight(1f),onClick={
                if(ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) cameraOpen=true
                else cameraPermission.launch(Manifest.permission.CAMERA)
            }){Text(tr(lang,"Take selfie","Селфи"))}
            OutlinedButton(enabled=enabled,modifier=Modifier.weight(1f),onClick={
                try { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                catch(_:Exception){status=tr(lang,"Photo picker unavailable. Use manual editing.","Галерея недоступна. Настрой внешность вручную.")}
            }){Text(tr(lang,"Choose photo","Выбрать фото"))}
        }
        Text(tr(lang,"The original image is processed on your device and not saved by VersoMe. Only artistic controls are stored with a personalized result. No identity recognition.",
            "Исходное фото обрабатывается на устройстве и не сохраняется VersoMe. С персональным результатом сохраняются только художественные настройки. Личность не определяется."),
            style=MaterialTheme.typography.bodySmall)
        if(analyzing){LinearProgressIndicator(modifier=Modifier.fillMaxWidth());Text(tr(lang,"Analyzing face locally…","Анализ геометрии лица…"))}
        if(status.isNotBlank()) Text(status,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.primary)
        if(remembered!=null) OutlinedButton(onClick={onEdit(remembered);status=tr(lang,"Saved appearance loaded.","Сохранённая внешность загружена.")},enabled=enabled,modifier=Modifier.fillMaxWidth()){
            Text(tr(lang,"Use my saved appearance","Использовать сохранённую внешность"))
        }
        Text(tr(lang,"Style","Внешний вид"),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
        val g=appearance.geometry
        OptionPicker(tr(lang,"Skin palette","Оттенок кожи"),appearance.palette,SkinPalette.entries,
            listOf("Peach","Tan","Brown","Deep brown","Olive","Green","Lavender","Metallic"),
            listOf("Персиковый","Загорелый","Коричневый","Тёмно-коричневый","Оливковый","Зелёный","Лавандовый","Металлик"),lang,enabled){onEdit(appearance.copy(palette=it))}
        OptionPicker(tr(lang,"Hair style","Причёска"),appearance.hair,Hair.entries,
            listOf("None","Short","Wavy","Curly","Long","Braids","Crest"),
            listOf("Без волос","Короткие","Волнистые","Кудри","Длинные","Косы","Гребень"),lang,enabled){onEdit(appearance.copy(hair=it))}
        OptionPicker(tr(lang,"Hair color","Цвет волос"),appearance.hairColor,HairColor.entries,
            listOf("Black","Brown","Blond","Auburn","Silver","Blue","Purple","Green"),
            listOf("Чёрный","Каштановый","Светлый","Рыжий","Серебряный","Синий","Фиолетовый","Зелёный"),lang,enabled){onEdit(appearance.copy(hairColor=it))}
        OptionPicker(tr(lang,"Eye color","Цвет глаз"),appearance.eyeColor,EyeColor.entries,
            listOf("Brown","Blue","Green","Gray","Amber","Violet","Glow"),
            listOf("Карий","Голубой","Зелёный","Серый","Янтарный","Фиолетовый","Светящийся"),lang,enabled){onEdit(appearance.copy(eyeColor=it))}
        OptionPicker(tr(lang,"Beard","Борода"),appearance.beard,Beard.entries,
            listOf("None","Stubble","Goatee","Full"),
            listOf("Без бороды","Щетина","Эспаньолка","Полная борода"),lang,enabled){onEdit(appearance.copy(beard=it))}
        OptionPicker(tr(lang,"Moustache","Усы"),appearance.moustache,Moustache.entries,
            listOf("None","Short","Curly"),listOf("Без усов","Короткие","Закрученные"),lang,enabled){onEdit(appearance.copy(moustache=it))}
        OptionPicker(tr(lang,"Glasses","Очки"),appearance.glasses,Glasses.entries,
            listOf("None","Round","Square","Visor"),listOf("Без очков","Круглые","Квадратные","Визор"),lang,enabled){onEdit(appearance.copy(glasses=it))}
        OptionPicker(tr(lang,"Extra","Дополнительно"),appearance.extra,Extra.entries,
            listOf("None","Freckles","Star mark","Glowing marks"),listOf("Нет","Веснушки","Звёздочка","Светящиеся отметки"),lang,enabled){onEdit(appearance.copy(extra=it))}
        OutlinedButton(onClick={geometryOpen=!geometryOpen},enabled=enabled,modifier=Modifier.fillMaxWidth()){
            Text(if(geometryOpen)tr(lang,"Hide face shape","Скрыть параметры лица") else tr(lang,"Adjust face shape (11 controls)","Настроить черты лица (11 параметров)"))
        }
        if(geometryOpen){
            Text(tr(lang,"Face shape controls are artistic, not biometric measurements.","Параметры управляют рисунком и не являются биометрическими измерениями."),style=MaterialTheme.typography.bodySmall)
            ShapeSlider(tr(lang,"Face width","Ширина лица"),g.faceWidth,enabled){onEdit(appearance.copy(geometry=g.copy(faceWidth=it)))}
            ShapeSlider(tr(lang,"Jaw width","Ширина челюсти"),g.jawWidth,enabled){onEdit(appearance.copy(geometry=g.copy(jawWidth=it)))}
            ShapeSlider(tr(lang,"Eye spacing","Расстояние между глазами"),g.eyeSpacing,enabled){onEdit(appearance.copy(geometry=g.copy(eyeSpacing=it)))}
            ShapeSlider(tr(lang,"Eye width","Ширина глаз"),g.eyeWidth,enabled){onEdit(appearance.copy(geometry=g.copy(eyeWidth=it)))}
            ShapeSlider(tr(lang,"Eye opening","Раскрытие глаз"),g.eyeOpening,enabled){onEdit(appearance.copy(geometry=g.copy(eyeOpening=it)))}
            ShapeSlider(tr(lang,"Nose width","Ширина носа"),g.noseWidth,enabled){onEdit(appearance.copy(geometry=g.copy(noseWidth=it)))}
            ShapeSlider(tr(lang,"Nose length","Длина носа"),g.noseLength,enabled){onEdit(appearance.copy(geometry=g.copy(noseLength=it)))}
            ShapeSlider(tr(lang,"Mouth width","Ширина рта"),g.mouthWidth,enabled){onEdit(appearance.copy(geometry=g.copy(mouthWidth=it)))}
            ShapeSlider(tr(lang,"Lip fullness","Полнота губ"),g.lipFullness,enabled){onEdit(appearance.copy(geometry=g.copy(lipFullness=it)))}
            ShapeSlider(tr(lang,"Brow height","Высота бровей"),g.browHeight,enabled){onEdit(appearance.copy(geometry=g.copy(browHeight=it)))}
            ShapeSlider(tr(lang,"Brow tilt","Изгиб бровей"),g.browTilt,enabled){onEdit(appearance.copy(geometry=g.copy(browTilt=it)))}
        }
        TextButton(onClick={onEdit(Appearance());status=""},enabled=enabled){Text(tr(lang,"Reset appearance","Сбросить внешность"))}
        if(isTest) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text(tr(lang,"Remember for future tests","Запомнить для будущих тестов"));Text(tr(lang,"Only the editable settings","Только параметры внешности"),style=MaterialTheme.typography.bodySmall)}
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
                    tr(lang,"Avatar preview","Предпросмотр аватара"))
            }
            Text(tr(lang,"Preview · Costume depends on quiz result","Предпросмотр · Костюм зависит от результата"),
                style=MaterialTheme.typography.labelSmall)
        }
        Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Avatar Studio",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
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
                if(saveError)Text(tr(lang,"Could not save your choice. Please retry.","Не удалось сохранить выбор. Попробуй снова."),color=MaterialTheme.colorScheme.error,style=MaterialTheme.typography.bodySmall)
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton(onClick={if(isTest)onContinue(false,false) else onCancel()},enabled=enabled,modifier=Modifier.weight(1f)) {
                        Text(if(isTest)tr(lang,"Original card","Обычная карточка") else tr(lang,"Cancel","Отмена"))
                    }
                    Button(onClick={onContinue(true,rememberProfile)},enabled=enabled,modifier=Modifier.weight(1f)){
                        Text(if(isTest)tr(lang,"Start with avatar","Начать с аватаром") else tr(lang,"Save appearance","Сохранить"))
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> OptionPicker(label:String,value:T,values:List<T>,en:List<String>,ru:List<String>,lang:String,enabled:Boolean,onChange:(T)->Unit){
    var open by remember{mutableStateOf(false)}
    val names=if(lang=="ru")ru else en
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

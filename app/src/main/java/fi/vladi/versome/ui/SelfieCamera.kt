package fi.vladi.versome.ui

import android.graphics.Bitmap
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import fi.vladi.versome.avatar.PhotoInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import java.util.concurrent.atomic.AtomicBoolean

/** Front camera only; CameraX returns the photo in-memory. No output file exists. */
@Composable
internal fun SelfieCamera(lang:String, onPhoto:(Bitmap)->Unit, onCancel:()->Unit) {
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val main=remember(context){ContextCompat.getMainExecutor(context)}
    val latestPhoto by rememberUpdatedState(onPhoto)
    val view=remember(context){PreviewView(context).apply {
        implementationMode=PreviewView.ImplementationMode.COMPATIBLE
        scaleType=PreviewView.ScaleType.FIT_CENTER
    }}
    val capturing=remember{mutableStateOf(false)}
    var capture by remember{mutableStateOf<ImageCapture?>(null)}
    var error by remember{mutableStateOf(false)}
    val alive=remember(owner,view){AtomicBoolean(false)}
    DisposableEffect(owner,view){
        alive.set(true)
        val active=AtomicBoolean(true)
        val future=ProcessCameraProvider.getInstance(context)
        var provider:ProcessCameraProvider?=null
        var preview:Preview?=null
        var still:ImageCapture?=null
        future.addListener({
            if(active.get()) {
                try{
                    val p=future.get();provider=p
                    val selector=CameraSelector.DEFAULT_FRONT_CAMERA
                    require(p.hasCamera(selector))
                    val pr=Preview.Builder().build()
                    pr.setSurfaceProvider(view.surfaceProvider);preview=pr
                    val st=ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(
                            ResolutionStrategy(Size(1280,960),ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build()).build()
                    still=st
                    p.bindToLifecycle(owner,selector,pr,st)
                    capture=st
                }catch(_:Exception){error=true}
            }
        },main)
        onDispose {
            active.set(false);alive.set(false)
            val useCases=listOfNotNull(preview,still)
            if(useCases.isNotEmpty()) provider?.unbind(*useCases.toTypedArray())
        }
    }
    Text(tr(lang,"Center one face in the frame and look straight at the camera.",
        "Расположи одно лицо по центру кадра и смотри прямо в камеру."),style=MaterialTheme.typography.bodyMedium)
    if(!error) AndroidView(factory={view},modifier=Modifier.fillMaxWidth().height(300.dp))
    if(error) Text(tr(lang,"Camera unavailable. Try selecting a photo or edit manually.","Камера недоступна. Выбери фото или настрой вручную."),color=MaterialTheme.colorScheme.error)
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(onClick=onCancel,modifier=Modifier.weight(1f)){Text(tr(lang,"Cancel","Отмена"))}
        Button(enabled=capture!=null && !capturing.value && !error,modifier=Modifier.weight(1f),onClick={
            val current=capture ?: return@Button
            capturing.value=true
            view.display?.let{current.targetRotation=it.rotation}
            try {
                current.takePicture(Dispatchers.IO.asExecutor(),object:ImageCapture.OnImageCapturedCallback(){
                    override fun onCaptureSuccess(image:ImageProxy){
                        val bitmap=try { if(alive.get()) PhotoInput.captureBitmap(image) else null } catch(_:Exception){null} finally{image.close()}
                        main.execute{
                            if(!alive.get()) bitmap?.recycle()
                            else {
                                capturing.value=false
                                if(bitmap==null) error=true else latestPhoto(bitmap)
                            }
                        }
                    }
                    override fun onError(exception:ImageCaptureException){main.execute{if(alive.get()){capturing.value=false;error=true}}}
                })
            } catch(_:Exception){capturing.value=false;error=true}
        }){Text(tr(lang,"Take selfie","Сделать селфи"))}
    }
    if(capturing.value) LinearProgressIndicator(modifier=Modifier.fillMaxWidth())
}

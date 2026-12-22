package fi.vladi.versome.avatar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.camera.core.ImageProxy
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Photo selection/capture only. No raw image, URI or landmark data is persisted or exported. */
object PhotoInput {
    private const val MAX_SIDE=1600
    private const val MAX_SOURCE_PIXELS=100_000_000L
    private fun size(w: Int,h: Int): Pair<Int,Int> {
        require(w > 0 && h > 0 && w.toLong()*h <= MAX_SOURCE_PIXELS) { "Unsupported image size" }
        val scale = minOf(1f,MAX_SIDE.toFloat()/maxOf(w,h))
        return (w*scale).roundToInt().coerceAtLeast(1) to (h*scale).roundToInt().coerceAtLeast(1)
    }
    private fun sample(w: Int,h: Int): Int {
        size(w,h)
        var sample=1
        while(maxOf(w,h)/sample>MAX_SIDE*2) sample*=2
        return sample
    }
    /** Takes ownership of the supplied bitmap; returns an upright, bounded bitmap. */
    private fun transform(bitmap: Bitmap, matrix: Matrix = Matrix()): Bitmap {
        var current=bitmap
        try {
            if(!matrix.isIdentity) {
                val rotated=Bitmap.createBitmap(current,0,0,current.width,current.height,matrix,true)
                if(rotated !== current) { current.recycle();current=rotated }
            }
            val (w,h)=size(current.width,current.height)
            if(w!=current.width || h!=current.height){
                val resized=Bitmap.createScaledBitmap(current,w,h,true)
                if(resized!==current){current.recycle();current=resized}
            }
            return current
        } catch(e: Throwable) { current.recycle();throw e }
    }

    private fun decode(context: Context,uri: Uri): Bitmap {
        require(uri.scheme=="content")
        val resolver=context.contentResolver
        if(Build.VERSION.SDK_INT>=28){
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver,uri)) { decoder,info,_ ->
                val (w,h)=size(info.size.width,info.size.height)
                decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize(w,h)
            }
        }
        // Android 8/9: bounded decode and apply all eight EXIF orientations.
        val bounds=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        checkNotNull(resolver.openInputStream(uri)).use { BitmapFactory.decodeStream(it,null,bounds) }
        val opts=BitmapFactory.Options().apply { inSampleSize=sample(bounds.outWidth,bounds.outHeight);inPreferredConfig=Bitmap.Config.ARGB_8888 }
        val orientation=runCatching { checkNotNull(resolver.openInputStream(uri)).use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL)
        }}.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val raw=checkNotNull(resolver.openInputStream(uri)).use { BitmapFactory.decodeStream(it,null,opts) } ?: error("Unreadable image")
        val matrix=Matrix().apply {
            when(orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f,1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f,-1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f);postScale(-1f,1f) }
                ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f);postScale(-1f,1f) }
                ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(270f)
            }
        }
        return transform(raw,matrix)
    }
    suspend fun analyzeSelection(context: Context, uri: Uri): FaceAnalysis = withContext(Dispatchers.IO) {
        val bitmap=decode(context,uri)
        try { LocalFaceDetector.analyze(bitmap) } finally { bitmap.recycle() }
    }

    /** Caller closes the ImageProxy. The returned bitmap is owned by caller. */
    fun captureBitmap(image: ImageProxy): Bitmap {
        val rotation=image.imageInfo.rotationDegrees
        val bitmap=if(image.format==android.graphics.ImageFormat.JPEG){
            // ImageCapture normally supplies compressed JPEG; decode bounds before allocating pixels.
            val buffer=image.planes.first().buffer
            val bytes=ByteArray(buffer.remaining());buffer.get(bytes)
            try {
                val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
                BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
                val opts=BitmapFactory.Options().apply{inSampleSize=sample(bounds.outWidth,bounds.outHeight)}
                requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size,opts))
            } finally { bytes.fill(0) }
        } else {
            // Bounded camera resolution and software buffer.
            size(image.width,image.height)
            image.toBitmap()
        }
        return transform(bitmap,Matrix().apply{setRotate(rotation.toFloat())})
    }
}

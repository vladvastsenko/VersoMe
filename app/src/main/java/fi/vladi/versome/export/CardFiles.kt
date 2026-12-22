package fi.vladi.versome.export

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.util.UUID

object CardFiles {
    fun filename(request: CardRequest): String =
        "VersoMe_${request.character.id}_${request.format.name.lowercase()}_${System.currentTimeMillis()}.png"

    private suspend fun encode(renderer: () -> Bitmap, writer: (Bitmap) -> Uri): Uri {
        val image = withContext(Dispatchers.Default) { renderer() }
        return try { withContext(Dispatchers.IO) { writer(image) } } finally { image.recycle() }
    }

    private fun write(image: Bitmap, output: OutputStream?) {
        checkNotNull(output) { "Unable to open image destination" }.use {
            check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) { "PNG encoding failed" }
        }
    }

    suspend fun toDocument(context: Context, request: CardRequest, uri: Uri): Uri =
        toDocumentImage(context,uri) { CardRenderer.render(context.applicationContext,request) }

    suspend fun toDocumentImage(context: Context, uri: Uri, renderer: () -> Bitmap): Uri =
        encode(renderer) { bitmap ->
            write(bitmap, context.contentResolver.openOutputStream(uri, "wt")); uri
        }

    suspend fun toGallery(context: Context, request: CardRequest): Uri =
        toGalleryImage(context,filename(request)) { CardRenderer.render(context.applicationContext,request) }

    suspend fun toGalleryImage(context: Context, name: String, renderer: () -> Bitmap): Uri {
        require(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        return encode(renderer) { bitmap ->
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/VersoMe")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
            try {
                write(bitmap, resolver.openOutputStream(uri, "w"))
                check(resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null) > 0)
                uri
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        }
    }

    suspend fun forSharing(context: Context, request: CardRequest): Uri =
        shareImage(context,filename(request)) { CardRenderer.render(context.applicationContext,request) }

    suspend fun shareImage(context: Context, name: String, renderer: () -> Bitmap): Uri =
        encode(renderer) { bitmap ->
            val directory = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            directory.listFiles()?.filter { it.isFile && System.currentTimeMillis()-it.lastModified() > 2L*24*60*60*1000 }?.forEach { it.delete() }
            val file = File(directory, "${UUID.randomUUID()}_$name")
            try {
                write(bitmap, file.outputStream())
                FileProvider.getUriForFile(context, "${context.packageName}.cards", file)
            } catch (e: Exception) { file.delete(); throw e }
        }

    fun shareIntent(uri: Uri): Intent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("VersoMe", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

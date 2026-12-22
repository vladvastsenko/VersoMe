package fi.vladi.versome.export

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.coroutines.coroutineContext

/** Generate a complete temporary PDF first. Only then copy to the chosen document. */
object ComicBookFiles {
    fun filename(book: ComicBookRequest) = "VersoMe_book_${book.chapters.first().character.id}_${System.currentTimeMillis()}.pdf"
    private const val TTL=2L*24*60*60*1000
    private fun folder(context:Context,name:String):File=File(context.cacheDir,name).apply{
        check(isDirectory || mkdirs())
        listFiles()?.filter { it.isFile && System.currentTimeMillis()-it.lastModified()>TTL }?.forEach { it.delete() }
    }
    private suspend fun generate(context:Context,book:ComicBookRequest,file:File) {
        val jobContext=coroutineContext
        file.outputStream().buffered().use { out ->
            ComicBookRenderer.write(context.applicationContext,book,out){jobContext.ensureActive()}
        }
        jobContext.ensureActive()
        check(file.length()>5)
        file.inputStream().use { stream ->
            val magic=ByteArray(5);check(stream.read(magic)==5 && magic.toString(Charsets.US_ASCII)=="%PDF-")
        }
    }
    suspend fun toDocument(context:Context,book:ComicBookRequest,uri:Uri):Uri=withContext(Dispatchers.IO){
        val file=File.createTempFile("book_",".pdf",folder(context,"pdf_work"))
        try {
            generate(context,book,file)
            checkNotNull(context.contentResolver.openOutputStream(uri,"wt")).use { out->file.inputStream().use{it.copyTo(out)} }
            uri
        } finally { file.delete() }
    }
    suspend fun forSharing(context:Context,book:ComicBookRequest):Uri=withContext(Dispatchers.IO){
        val file=File(folder(context,"shared_books"),"${UUID.randomUUID()}_${filename(book)}")
        try {
            generate(context,book,file)
            FileProvider.getUriForFile(context,"${context.packageName}.cards",file)
        } catch(e:Throwable){file.delete();throw e}
    }
    fun shareIntent(uri:Uri):Intent=Intent(Intent.ACTION_SEND).apply{
        type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri)
        clipData=ClipData.newRawUri("VersoMe PDF",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

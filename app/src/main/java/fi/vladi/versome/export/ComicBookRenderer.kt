package fi.vladi.versome.export

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import fi.vladi.versome.game.Languages
import fi.vladi.versome.data.BookDraft
import fi.vladi.versome.data.BookCoverTheme
import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr
import fi.vladi.versome.quest.QuestEngine
import fi.vladi.versome.quest.AdventureProgress
import fi.vladi.versome.quest.QuestPanel
import fi.vladi.versome.quest.QuestSeries
import java.io.OutputStream

data class ComicBookEdition(val title:String,val theme:BookCoverTheme,val coverChapter:Int,val coverPanel:Int)

data class ComicBookRequest(val chapters: List<ComicRequest>, val series: Boolean,val edition:ComicBookEdition?=null) {
    init {
        require(chapters.size in 1..(if(edition==null)QuestSeries.episodeIds.size else BookDraft.MAX_CHAPTERS))
        val first=chapters.first()
        require(chapters.all { c ->
            c.character.id==first.character.id && c.worldId==first.worldId && c.avatar==first.avatar &&
                c.language==first.language && QuestEngine.complete(c.quest,c.path)
        })
        if(edition==null) {
            require(chapters.map{it.quest.id}.distinct().size==chapters.size)
            require(series || chapters.size==1)
        } else {
            require(!series && BookDraft.validTitle(edition.title) && edition.coverChapter in chapters.indices)
            val cover=chapters[edition.coverChapter]
            require(edition.coverPanel in QuestEngine.trace(cover.quest,cover.path).indices)
        }
        if(series) {
            val indices=chapters.map { QuestSeries.episodeIds.indexOf(it.quest.id) }
            require(indices.all { it>=0 } && indices==indices.sorted())
        }
    }
}

/** Real A4 PDF pages; compose individual panels, never a giant book bitmap. */
object ComicBookRenderer {
    private const val W=595
    private const val H=842
    private const val M=40
    private const val BODY=W-M*2
    private const val TOP=79
    private const val BOTTOM=788
    private const val GAP=12
    private const val ART_WIDTH=460
    private const val ART_HEIGHT=259
    private val INK=Color.rgb(26,21,43)
    private val PAPER=Color.rgb(250,248,244)
    private val ACCENT=Color.rgb(92,53,157)
    private val WHITE=Color.rgb(255,255,255)
    private val MUTED=Color.rgb(89,83,103)
    private val LINE=Color.rgb(226,220,232)

    private data class PanelText(val narration: StaticLayout,val action: StaticLayout?,val height:Int)
    private data class ChapterPlan(val request: ComicRequest,val panels:List<QuestPanel>,val text:List<PanelText>,
                                   val pages:List<List<Int>>,val firstPage:Int,val episode:Int)

    private fun layout(value:String,size:Float,color:Int,width:Int=BODY,bold:Boolean=false,
                       align:Layout.Alignment=Layout.Alignment.ALIGN_NORMAL):StaticLayout {
        val p=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{
            this.color=color;textSize=size;typeface=Typeface.create("sans-serif",if(bold) Typeface.BOLD else Typeface.NORMAL)
        }
        return StaticLayout.Builder.obtain(value,0,value.length,p,width)
            .setAlignment(align).setIncludePad(false).setLineSpacing(2f,1f).build()
    }
    private fun text(canvas:Canvas,layout:StaticLayout,x:Float,y:Float){
        canvas.save();canvas.translate(x,y);layout.draw(canvas);canvas.restore()
    }
    private fun paint(color:Int)=Paint(Paint.ANTI_ALIAS_FLAG).apply{this.color=color}
    private fun line(canvas:Canvas,y:Float) {canvas.drawLine(M.toFloat(),y,(W-M).toFloat(),y,paint(LINE))}
    private fun title(book:ComicBookRequest,lang:String)=book.edition?.let{it.title.ifBlank{tr(lang,TextKey.BOOK_TITLE)}}
        ?: tr(lang,if(book.series)TextKey.SERIES_TITLE else book.chapters.first().quest.title)

    private fun plans(book:ComicBookRequest,lang:String):List<ChapterPlan> {
        val hasContents=book.chapters.size>1
        var nextPage=if(hasContents)3 else 2
        return book.chapters.mapIndexed { index,chapter ->
            val panels=QuestEngine.trace(chapter.quest,chapter.path)
            val captions=panels.map { p ->
                val narration=layout(AdventureProgress.caption(lang,chapter.quest,p.node),12.8f,INK,BODY-32)
                val action=p.action?.let { layout(tr(lang,TextKey.QUEST_ACTION,tr(lang,it.text)),12.5f,ACCENT,BODY-48,true) }
                val height=8+ART_HEIGHT+10+narration.height+(action?.let{it.height+16}?:0)+12
                PanelText(narration,action,height)
            }
            val pages=ComicBookLayout.paginate(captions.map{it.height},BOTTOM-TOP,GAP)
            ChapterPlan(chapter,panels,captions,pages,nextPage,
                if(book.edition!=null)index+1 else QuestSeries.episodeIds.indexOf(chapter.quest.id).let{if(it<0)1 else it+1})
                .also { nextPage+=pages.size }
        }
    }

    private data class CoverColors(val background:Int,val foreground:Int,val soft:Int,val accent:Int)
    private fun coverColors(theme:BookCoverTheme?)=when(theme){
        BookCoverTheme.AURORA -> CoverColors(Color.rgb(12,46,54),WHITE,Color.rgb(187,240,229),Color.rgb(120,226,194))
        BookCoverTheme.PAPER -> CoverColors(Color.rgb(248,238,216),INK,Color.rgb(85,67,48),Color.rgb(156,91,47))
        else -> CoverColors(INK,WHITE,Color.rgb(231,219,251),Color.rgb(207,187,255))
    }

    private fun drawCover(context:Context,canvas:Canvas,book:ComicBookRequest,plans:List<ChapterPlan>,total:Int,owned:MutableList<Bitmap>){
        val first=book.chapters.first()
        val lang=Languages.availableOrEnglish(first.language)
        val colors=coverColors(book.edition?.theme)
        canvas.drawColor(colors.background)
        canvas.drawRect(0f,0f,W.toFloat(),13f,paint(colors.accent))
        text(canvas,layout("VersoMe",22f,colors.accent,BODY,true),M.toFloat(),45f)
        val hero=layout(first.character.name,24f,colors.soft,BODY)
        val count=layout(tr(lang,TextKey.BOOK_CHAPTERS,plans.size),14f,colors.soft)
        val slogan=layout(tr(lang,TextKey.SLOGAN),17f,colors.accent,BODY)
        val title=listOf(39f,34f,29f,24f,20f,16f).map{layout(title(book,lang),it,colors.foreground,BODY,true)}
            .first { maxOf(310f,102f+it.height+18+hero.height+12+count.height+24)+BODY*9/16f+26+slogan.height<785 }
        text(canvas,title,M.toFloat(),102f)
        val heroY=102f+title.height+18f
        text(canvas,hero,M.toFloat(),heroY)
        val countY=heroY+hero.height+12
        text(canvas,count,M.toFloat(),countY)
        val imageY=maxOf(310f,countY+count.height+24f)
        val imageBottom=imageY+BODY*9/16f
        val plan=plans[book.edition?.coverChapter?:0]
        val panel=plan.panels[book.edition?.coverPanel?:0]
        val art=QuestIllustration.render(context,first.worldId,first.character,first.avatar,panel.node,1080)
        owned+=art
        canvas.drawRoundRect(RectF(M-4f,imageY-4f,W-M+4f,imageBottom+4f),14f,14f,paint(colors.accent))
        canvas.drawBitmap(art,null,RectF(M.toFloat(),imageY,W-M.toFloat(),imageBottom),Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        text(canvas,slogan,M.toFloat(),imageBottom+26f)
        text(canvas,layout("vladi.fi/versome",9.5f,colors.soft),M.toFloat(),808f)
        text(canvas,layout(tr(lang,TextKey.BOOK_PAGE,1,total),9.5f,colors.soft,BODY,false,Layout.Alignment.ALIGN_OPPOSITE),M.toFloat(),808f)
    }

    fun previewCover(context:Context,book:ComicBookRequest):Bitmap {
        val lang=Languages.availableOrEnglish(book.chapters.first().language)
        val plans=plans(book,lang)
        val total=1+(if(plans.size>1)1 else 0)+plans.sumOf{it.pages.size}
        val owned=mutableListOf<Bitmap>()
        val bitmap=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888)
        try { drawCover(context,Canvas(bitmap),book,plans,total,owned);return bitmap }
        catch(e:Throwable){bitmap.recycle();throw e}
        finally{owned.forEach{it.recycle()}}
    }

    fun write(context:Context,book:ComicBookRequest,output:OutputStream,checkActive:()->Unit={}) {
        val first=book.chapters.first()
        val lang=Languages.availableOrEnglish(first.language)
        val bookTitle=title(book,lang)
        val plans=plans(book,lang)
        val hasContents=plans.size>1
        val total=1+(if(hasContents)1 else 0)+plans.sumOf{it.pages.size}
        val doc=PdfDocument()
        // Keep at most 1 + a few per chapter bounded bitmaps alive until PDF serialization is finished,
        // so native PDF drawing can retain image references safely.
        val images=mutableListOf<Bitmap>()
        try {
            var number=0
            fun page(draw:(Canvas,MutableList<Bitmap>)->Unit) {
                checkActive()
                val p=doc.startPage(PdfDocument.PageInfo.Builder(W,H,++number).create())
                try { draw(p.canvas,images) }
                finally { doc.finishPage(p) }
            }
            fun footer(canvas:Canvas,dark:Boolean=false){
                val color=if(dark)Color.rgb(226,216,248)else MUTED
                text(canvas,layout("vladi.fi/versome",9.5f,color),M.toFloat(),808f)
                text(canvas,layout(tr(lang,TextKey.BOOK_PAGE,number,total),9.5f,color,BODY,false,Layout.Alignment.ALIGN_OPPOSITE),M.toFloat(),808f)
            }
            page { c,owned -> drawCover(context,c,book,plans,total,owned) }
            if(hasContents) page { c,_ ->
                c.drawColor(PAPER)
                text(c,layout(bookTitle,15f,ACCENT,BODY,true),M.toFloat(),34f)
                text(c,layout(tr(lang,TextKey.BOOK_CONTENTS),32f,INK,BODY,true),M.toFloat(),90f)
                var y=166f
                for(plan in plans) {
                    val heading=tr(lang,TextKey.SERIES_EPISODE,plan.episode)
                    text(c,layout(heading,11f,ACCENT,BODY-65,true),M.toFloat(),y)
                    val title=layout(tr(lang,plan.request.quest.title),19f,INK,BODY-70,true)
                    text(c,title,M.toFloat(),y+20f)
                    text(c,layout(plan.firstPage.toString(),20f,ACCENT,60,true,Layout.Alignment.ALIGN_OPPOSITE),W-M-60f,y+20f)
                    y+=title.height+38f
                    line(c,y);y+=14f
                    check(y<795f) { "Contents exceeds page" }
                }
                line(c,795f);footer(c)
            }
            for(plan in plans)for(indices in plan.pages)page { c,owned ->
                c.drawColor(PAPER)
                text(c,layout(tr(lang,plan.request.quest.title),17f,INK,BODY,true),M.toFloat(),25f)
                text(c,layout((if(book.edition==null && plan.request.quest.worldId!=null)tr(lang,TextKey.WORLD_ADVENTURE) else tr(lang,TextKey.SERIES_EPISODE,plan.episode))+" · "+first.character.name,10.5f,ACCENT),M.toFloat(),52f)
                line(c,68f)
                val used=indices.sumOf{plan.text[it].height}+(indices.size-1)*GAP
                var y=TOP+(BOTTOM-TOP-used)/2f
                for(i in indices) {
                    checkActive()
                    val panel=plan.panels[i];val caption=plan.text[i]
                    c.drawRoundRect(RectF(M.toFloat(),y,(W-M).toFloat(),y+caption.height),11f,11f,paint(WHITE))
                    val img=QuestIllustration.render(context,plan.request.worldId,plan.request.character,plan.request.avatar,panel.node,800)
                    owned+=img
                    val left=(W-ART_WIDTH)/2f
                    c.drawBitmap(img,null,RectF(left,y+8,left+ART_WIDTH,y+8+ART_HEIGHT),
                        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    c.drawCircle(left+15f,y+23f,11.5f,paint(INK))
                    text(c,layout((i+1).toString(),10f,WHITE,23,true,Layout.Alignment.ALIGN_CENTER),left+3.5f,y+17f)
                    val narrationY=y+8+ART_HEIGHT+10
                    text(c,caption.narration,M+16f,narrationY)
                    caption.action?.let { action ->
                        val ay=narrationY+caption.narration.height+7
                        c.drawRoundRect(RectF(M+16f,ay,W-M-16f,ay+action.height+9),7f,7f,paint(Color.rgb(238,231,251)))
                        text(c,action,M+24f,ay+4)
                    }
                    y+=caption.height+GAP
                }
                line(c,795f);footer(c)
            }
            check(number==total)
            checkActive()
            doc.writeTo(output)
        } finally {
            try { doc.close() } finally { images.forEach { it.recycle() } }
        }
    }
}

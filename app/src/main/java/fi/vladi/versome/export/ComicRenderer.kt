package fi.vladi.versome.export

import android.content.Context
import android.graphics.*
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import fi.vladi.versome.avatar.AvatarRenderer
import fi.vladi.versome.avatar.AvatarScene
import fi.vladi.versome.game.Character
import fi.vladi.versome.game.Languages
import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr
import fi.vladi.versome.quest.*
import kotlin.math.max

/** Composes existing artwork and different framing into a visual quest panel.
 * No generated art, no network and no storage of individual scene bitmaps. */
object QuestIllustration {
    private fun load(context: Context, path: String): Bitmap = checkNotNull(
        context.assets.open(path).use { BitmapFactory.decodeStream(it) }
    )
    private fun fillImage(canvas: Canvas, bitmap: Bitmap, destination: RectF) {
        val scale = max(destination.width()/bitmap.width,destination.height()/bitmap.height)
        val dx = (destination.width()-bitmap.width*scale)*.5f
        val dy = (destination.height()-bitmap.height*scale)*.5f
        canvas.save()
        canvas.clipRect(destination)
        canvas.drawBitmap(bitmap,null,RectF(destination.left+dx,destination.top+dy,
            destination.left+dx+bitmap.width*scale,destination.top+dy+bitmap.height*scale),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
    }
    fun render(context: Context, world: String, character: Character, avatar: AvatarScene?, node: QuestNode,
               width: Int = 960): Bitmap {
        require(width in 320..1080)
        require(avatar == null || avatar.characterId == character.id)
        val h = width*9/16
        val result = Bitmap.createBitmap(width,h,Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(result)
            canvas.scale(width/960f,h/540f)
            val art = load(context,"worlds/${QuestEngine.setting(world,node.alternate)}.webp")
            try { fillImage(canvas,art,RectF(0f,0f,960f,540f)) } finally { art.recycle() }
            canvas.drawRect(0f,0f,960f,540f,Paint().apply {
                shader=LinearGradient(0f,0f,960f,540f,intArrayOf(Color.argb(10,12,10,26),Color.argb(110,12,10,26)),null,Shader.TileMode.CLAMP)
            })
            val portrait = avatar?.let { AvatarRenderer.render(context,it.copy(settingId=QuestEngine.setting(world,node.alternate)),640) }
                ?: load(context,"portraits/${character.id}.webp")
            try {
                // Inset portrait frames keep the existing opaque stock illustrations intact.
                val rect = when(node.shot) {
                    Shot.ESTABLISHING -> RectF(606f,212f,918f,524f)
                    Shot.EXPLORATION -> RectF(38f,158f,390f,510f)
                    Shot.CLOSE_UP -> RectF(462f,44f,916f,498f)
                }
                canvas.drawRoundRect(RectF(rect.left-5,rect.top-5,rect.right+5,rect.bottom+5),25f,25f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {color=Color.rgb(254,237,192)})
                canvas.save()
                canvas.clipPath(Path().apply {addRoundRect(rect,21f,21f,Path.Direction.CW)})
                fillImage(canvas,portrait,rect)
                canvas.restore()
            } finally { portrait.recycle() }
            return result
        } catch(e: Throwable) { result.recycle(); throw e }
    }
}

data class ComicRequest(val worldId: String, val character: Character, val avatar: AvatarScene?,
                        val quest: QuestDefinition, val path: String, val language: String) {
    init { require(quest.supportsWorld(worldId)) }
}

object ComicRenderer {
    private const val WIDTH = 1080
    private const val MARGIN = 40
    private const val BODY = WIDTH - 2*MARGIN
    private const val IMAGE_HEIGHT = 562
    private val light = Color.rgb(249,242,225)
    private val ink = Color.rgb(29,23,48)
    private val accent = Color.rgb(101,58,172)

    private fun layout(value: String, size: Float, color: Int, bold: Boolean = false): StaticLayout {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color=color; textSize=size
            typeface=Typeface.create("sans-serif",if(bold) Typeface.BOLD else Typeface.NORMAL)
        }
        return StaticLayout.Builder.obtain(value,0,value.length,p,BODY-44)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(5f,1f).build()
    }
    fun render(context: Context, req: ComicRequest): Bitmap {
        require(QuestEngine.complete(req.quest,req.path))
        val lang=Languages.availableOrEnglish(req.language)
        val panels=QuestEngine.trace(req.quest,req.path)
        val title=layout("VersoMe · "+tr(lang,req.quest.title),43f,light,true)
        val name=layout(req.character.name,32f,light)
        val captions=panels.mapIndexed { i,p ->
            layout("${i+1}. "+AdventureProgress.caption(lang,req.quest,p.node),32f,ink) to p.action?.let {
                layout(tr(lang,TextKey.QUEST_ACTION,tr(lang,it.text)),31f,accent,true)
            }
        }
        val header=title.height+name.height+64
        val bodyHeight=captions.sumOf { (a,b) -> IMAGE_HEIGHT+36+a.height+(b?.height?.plus(22) ?: 0)+32 }
        val height=header+bodyHeight+100
        require(height in 1..8192)
        val bitmap=Bitmap.createBitmap(WIDTH,height,Bitmap.Config.ARGB_8888)
        try {
            val canvas=Canvas(bitmap)
            canvas.drawColor(ink)
            fun text(l:StaticLayout,x:Float,y:Float) {canvas.save();canvas.translate(x,y);l.draw(canvas);canvas.restore()}
            text(title,MARGIN+22f,24f)
            text(name,MARGIN+22f,30f+title.height)
            var y=header.toFloat()
            for((i,panel) in panels.withIndex()) {
                val (narration,action)=captions[i]
                val panelHeight=IMAGE_HEIGHT+36+narration.height+(action?.height?.plus(22) ?: 0)
                val rect=RectF(MARGIN.toFloat(),y,MARGIN+BODY.toFloat(),y+panelHeight)
                canvas.drawRoundRect(rect,16f,16f,Paint(Paint.ANTI_ALIAS_FLAG).apply { color=light })
                val art=QuestIllustration.render(context,req.worldId,req.character,req.avatar,panel.node,1000)
                try {
                    canvas.drawBitmap(art,null,RectF(MARGIN.toFloat(),y,MARGIN+BODY.toFloat(),y+IMAGE_HEIGHT),
                        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                } finally { art.recycle() }
                text(narration,MARGIN+22f,y+IMAGE_HEIGHT+16f)
                action?.let { text(it,MARGIN+22f,y+IMAGE_HEIGHT+16f+narration.height+22f) }
                y+=panelHeight+32
            }
            text(layout("vladi.fi/versome",30f,light,true),MARGIN+22f,y+4f)
            return bitmap
        } catch(e: Throwable) { bitmap.recycle(); throw e }
    }
}

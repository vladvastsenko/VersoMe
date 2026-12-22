package fi.vladi.versome.export

import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import fi.vladi.versome.game.Character
import fi.vladi.versome.game.Languages
import fi.vladi.versome.avatar.AvatarScene
import fi.vladi.versome.avatar.AvatarRenderer

enum class CardFormat { FULL, SOCIAL, STORY }
data class CardRequest(val character: Character, val language: String, val name: String, val format: CardFormat, val avatar: AvatarScene? = null)

/** Renders the card from the localized dataset, not a screen capture. */
object CardRenderer {
    private const val WIDTH = 1080
    private const val MARGIN = 64f
    private const val CONTENT = 952
    private val white = Color.rgb(249, 246, 255)
    private val muted = Color.rgb(211, 205, 235)
    private val navy = Color.rgb(24, 21, 46)
    private val paint get() = Paint(Paint.ANTI_ALIAS_FLAG)


    private data class Step(val size: Float, val draw: (Canvas, Float) -> Unit)
    private class Plan {
        val steps = mutableListOf<Step>()
        val height get() = steps.sumOf { it.size.toDouble() }.toFloat()
        fun space(size: Float) { steps.add(Step(size) { _, _ -> }) }
        fun add(size: Float, action: (Canvas, Float) -> Unit) { steps.add(Step(size, action)) }
        fun text(value: String, size: Float, color: Int, bold: Boolean = false,
                 center: Boolean = false, lines: Int? = null, after: Float = 0f) {
            if (value.isBlank()) return
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                textSize = size
                typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
            val builder = StaticLayout.Builder.obtain(value, 0, value.length, p, CONTENT)
                .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false).setLineSpacing(3f, 1f)
            if (lines != null) builder.setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
            val layout = builder.build()
            add(layout.height.toFloat() + after) { canvas, y ->
                canvas.save(); canvas.translate(MARGIN, y); layout.draw(canvas); canvas.restore()
            }
        }
        fun draw(canvas: Canvas, start: Float) {
            var y = start
            steps.forEach { step -> step.draw(canvas, y); y += step.size }
        }
    }

    private fun rarityColor(rarity: String) = when (rarity) {
        "rare" -> Color.rgb(82, 231, 242)
        "epic" -> Color.rgb(232, 147, 255)
        "legendary" -> Color.rgb(255, 198, 92)
        else -> Color.rgb(184, 186, 203)
    }
    private fun rarity(value: String, lang: String) = when (value) {
        "rare" -> tr(lang, TextKey.RARE)
        "epic" -> tr(lang, TextKey.EPIC)
        "legendary" -> tr(lang, TextKey.LEGENDARY)
        else -> tr(lang, TextKey.COMMON)
    }
    private fun labels(lang: String) = listOf(
        tr(lang, TextKey.CURIOSITY), tr(lang, TextKey.COURAGE),
        tr(lang, TextKey.INGENUITY), tr(lang, TextKey.DIPLOMACY),
        tr(lang, TextKey.INDEPENDENCE), tr(lang, TextKey.CHAOS)
    )

    fun render(context: Context, request: CardRequest): Bitmap {
        val character = request.character
        val lang = Languages.availableOrEnglish(request.language)
        val color = rarityColor(character.rarity)
        val full = request.format == CardFormat.FULL
        val story = request.format == CardFormat.STORY
        val portrait = request.avatar?.let {
            require(it.characterId == character.id)
            AvatarRenderer.render(context,it,1080)
        } ?: (context.assets.open("portraits/${character.id}.webp").use { BitmapFactory.decodeStream(it) }
            ?: error("Portrait missing"))
        try {
            val plan = Plan()
            plan.text("VersoMe", 62f, white, bold = true, center = true, after = 4f)
            plan.text(tr(lang, TextKey.SLOGAN), 30f, color, center = true, after = 22f)
            val imageSize = if (story || full) 790f else 600f
            plan.add(imageSize + 26f) { canvas, y ->
                val x = (WIDTH - imageSize) / 2f
                val rect = RectF(x, y, x + imageSize, y + imageSize)
                val path = Path().apply { addRoundRect(rect, 34f, 34f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(path)
                canvas.drawBitmap(portrait, null, rect, paint.apply { isFilterBitmap = true })
                canvas.restore()
                canvas.drawRoundRect(rect, 34f, 34f, paint.apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = 4f })
            }
            plan.text(character.name, 67f, white, bold = true, center = true, lines = if (full) null else 2, after = 6f)
            plan.text(rarity(character.rarity, lang), 34f, color, bold = true, center = true, after = 8f)
            if (request.name.isNotBlank()) {
                plan.text(tr(lang, TextKey.ALTERNATE_SELF_OF, request.name),
                    32f, muted, center = true, lines = 2, after = 12f)
            }
            fun field(label: String, value: String, lines: Int? = null) {
                plan.text(label, 27f, color, bold = true, after = 4f)
                plan.text(value, 34f, white, lines = lines, after = 16f)
            }
            field(tr(lang, TextKey.TYPE), character.type.inLanguage(lang), if (full) null else 2)
            if (full || story) field(tr(lang, TextKey.ORIGIN), character.origin.inLanguage(lang), if (full) null else 2)
            if (full) field(tr(lang, TextKey.BIOGRAPHY), character.biography.inLanguage(lang))
            if (full || story) field(tr(lang, TextKey.POWER), character.power.inLanguage(lang), if (full) null else 2)
            if (full) {
                field(tr(lang, TextKey.STRENGTH), character.strength.inLanguage(lang))
                field(tr(lang, TextKey.WEAKNESS), character.weakness.inLanguage(lang))
            }
            field(tr(lang, TextKey.MISSION), character.mission.inLanguage(lang), if (full) null else 3)
            if (full || story) {
                plan.text(tr(lang, TextKey.GAME_STATISTICS), 30f, color, bold = true, after = 10f)
                character.traits.forEachIndexed { index, value ->
                    plan.add(46f) { canvas, y ->
                        val label = labels(lang)[index]
                        val p = paint.apply { this.color = white; textSize = 26f; typeface = Typeface.create("sans-serif", Typeface.NORMAL) }
                        canvas.drawText(label, MARGIN, y + 29f, p)
                        val left = MARGIN + 350
                        val right = WIDTH - MARGIN - 112
                        canvas.drawRoundRect(left, y + 12f, right, y + 34f, 11f, 11f, paint.apply { this.color = Color.rgb(70, 64, 101) })
                        if (value > 0) canvas.drawRoundRect(left, y + 12f, left + (right-left)*value.coerceIn(0,100)/100f, y+34f, 11f, 11f, paint.apply { this.color = color })
                        canvas.drawText("$value%", WIDTH - MARGIN - 100f, y + 29f, p.apply { this.color = color })
                    }
                }
            }
            plan.space(12f)
            plan.text(tr(lang, TextKey.FICTIONAL_ENTERTAINMENT_ONLY), 24f, muted, center = true, lines = 2, after = 10f)
            plan.text("vladi.fi/versome", 28f, color, bold = true, center = true)
            val height = when(request.format) {
                CardFormat.SOCIAL -> 1350
                CardFormat.STORY -> 1920
                CardFormat.FULL -> (plan.height + 2*MARGIN).toInt().coerceIn(1350, 4096)
            }
            val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(navy)
            val bg = paint.apply {
                shader = LinearGradient(0f,0f,WIDTH.toFloat(),height.toFloat(),
                    intArrayOf(Color.rgb(42,34,81), navy, Color.rgb(19,35,57)), null, Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f,0f,WIDTH.toFloat(), height.toFloat(),bg)
            canvas.drawRoundRect(22f,22f,WIDTH-22f,height-22f,42f,42f,
                paint.apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = 4f })
            val scale = minOf(1f, (height - 2*MARGIN)/plan.height)
            val insetX = (WIDTH-WIDTH*scale)/2
            val insetY = (height - plan.height*scale)/2
            canvas.save()
            canvas.translate(insetX, insetY)
            canvas.scale(scale, scale)
            plan.draw(canvas, 0f)
            canvas.restore()
            return bitmap
        } finally { portrait.recycle() }
    }
}

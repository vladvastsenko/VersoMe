package fi.vladi.versome.avatar

import kotlin.math.abs

/** Ephemeral geometry from a frontal, single-face observation. Never serialize this type. */
internal data class Pt(val x: Float,val y: Float)
internal data class FaceContours(
    val outline: List<Pt>,
    val leftEye: List<Pt>, val rightEye: List<Pt>,
    val noseBridge: List<Pt>, val noseBase: List<Pt>,
    val upperLip: List<Pt>, val lowerLip: List<Pt>,
    val leftBrow: List<Pt>, val rightBrow: List<Pt>
)

internal object FaceGeometry {
    private fun List<Pt>.width() = maxOf { it.x } - minOf { it.x }
    private fun List<Pt>.height() = maxOf { it.y } - minOf { it.y }
    private fun List<Pt>.centerX() = map { it.x }.average().toFloat()
    private fun List<Pt>.centerY() = map { it.y }.average().toFloat()

    fun measure(c: FaceContours): FaceShape? {
        val parts = listOf(c.outline,c.leftEye,c.rightEye,c.noseBridge,c.noseBase,
            c.upperLip,c.lowerLip,c.leftBrow,c.rightBrow)
        if (parts.any { it.size < 2 || it.any { p -> !p.x.isFinite() || !p.y.isFinite() } }) return null
        val w = c.outline.width(); val h = c.outline.height()
        if (w < 100f || h < 100f) return null
        val y = c.outline.minOf { it.y }
        val jaw = c.outline.filter { it.y in (y+h*.66f)..(y+h*.9f) }
        val brows = c.leftBrow + c.rightBrow
        val eyes = c.leftEye + c.rightEye
        val lip = c.upperLip + c.lowerLip
        val mouthW = lip.width()
        val eyeW = (c.leftEye.width()+c.rightEye.width())/2f
        if (eyeW <= 0f || mouthW <= 0f) return null
        fun tilt(points: List<Pt>) = (points.maxBy { it.x }.y-points.minBy { it.x }.y)/points.width().coerceAtLeast(1f)
        // Absolute symmetric tilt, not mood, age, ethnicity or gender.
        return FaceShape(
            faceWidth = artisticValue(w/h,.58f,.95f),
            jawWidth = if (jaw.size >= 2) artisticValue(jaw.width()/w,.48f,.94f) else 50,
            eyeSpacing = artisticValue(abs(c.leftEye.centerX()-c.rightEye.centerX())/w,.32f,.63f),
            eyeWidth = artisticValue(eyeW/w,.15f,.31f),
            eyeOpening = artisticValue((c.leftEye.height()+c.rightEye.height())/2f/eyeW,.15f,.55f),
            noseWidth = artisticValue(c.noseBase.width()/w,.14f,.38f),
            noseLength = artisticValue((c.noseBase+c.noseBridge).height()/h,.15f,.37f),
            mouthWidth = artisticValue(mouthW/w,.26f,.58f),
            lipFullness = artisticValue(lip.height()/mouthW,.12f,.45f),
            browHeight = artisticValue((eyes.centerY()-brows.centerY())/h,.03f,.14f),
            browTilt = artisticValue((abs(tilt(c.leftBrow))+abs(tilt(c.rightBrow)))/2f,0f,.6f)
        )
    }
}

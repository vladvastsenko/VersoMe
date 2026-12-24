package fi.vladi.versome.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.sin
import kotlin.math.cos

internal fun DrawScope.drawAstronaut(x: Float, floor: Float, u: Float, breath: Float, phase: Float, moving: Boolean, facing: Float, reach: Float) {
    val suit = Color(0xFFD4E3ED)
    val shadow = Color(0xFF849EB5)
    val joint = Color(0xFF354D65)
    val swing = if (moving) sin(phase) else 0f
    val bob = if (moving) kotlin.math.abs(cos(phase))*u*.07f else breath*u*.035f
    val y = floor-u*2.7f-bob
    fun point(dx: Float, dy: Float) = Offset(x+dx*u*facing,y+dy*u)
    fun limb(a: Offset,b: Offset,c: Offset,color: Color,width: Float) {
        drawLine(color,a,b,u*width,StrokeCap.Round)
        drawCircle(joint,u*width*.43f,b)
        drawLine(color,b,c,u*width*.85f,StrokeCap.Round)
    }
    drawOval(Color.Black.copy(alpha=.28f),Offset(x-u*.8f,floor-u*.12f),Size(u*1.6f,u*.24f))
    for (side in listOf(-1f,1f)) {
        val step = swing*side
        val lift = if(moving) maxOf(0f,cos(phase)*side)*u*.23f else 0f
        val hip = point(side*.20f,1.18f)
        val knee = point(side*.24f+step*.25f,1.91f)
        val foot = Offset(x+(side*.30f+step*.55f)*u*facing,floor-u*.10f-lift)
        limb(hip,knee,foot,if(side<0) shadow else suit,.34f)
        drawLine(joint,foot,foot+Offset(u*.22f*facing,0f),u*.22f,StrokeCap.Round)
    }
    drawRoundRect(shadow,Offset(x-u*.55f,y+u*.12f),Size(u*1.1f,u*1.12f),CornerRadius(u*.2f))
    drawRoundRect(suit,Offset(x-u*.43f,y),Size(u*.86f,u*1.35f),CornerRadius(u*.23f))
    for(side in listOf(-1f,1f)) {
        val action = if(side>0) reach else 0f
        val shoulder = point(side*.40f,.24f)
        val elbow = point(side*.61f+swing*side*.17f+action*.22f,.72f-action*.22f)
        val hand = point(side*.67f+swing*side*.32f+action*.65f,1.12f-action*.82f)
        limb(shoulder,elbow,hand,if(side<0) shadow else suit,.25f)
        drawCircle(joint,u*.13f,hand)
    }
    drawCircle(suit,u*.53f,point(0f,-.48f))
    drawOval(joint,Offset(x-u*.40f+facing*u*.06f,y-u*.78f),Size(u*.76f,u*.49f))
    drawOval(Color(0xFF5C9CB9),Offset(x-u*.30f+facing*u*.06f,y-u*.72f),Size(u*.49f,u*.12f))
    drawCircle(Color(0xFF53D6DB),u*.09f,point(.10f,.42f))
}

package fi.vladi.versome.avatar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Original, resolution-independent illustrated bust rig. It draws artwork from
 * appearance parameters, never pixels of a real face. The same renderer supplies
 * preview, collection and PNG export; paint order follows AvatarLayer.
 * All paths share a 1000x1000 design coordinate system.
 */
object AvatarRenderer {
    private fun rgb(hex: String) = Color.parseColor("#"+hex)
    private fun mix(c: Int, d: Int, f: Float): Int = Color.rgb(
        (Color.red(c)+(Color.red(d)-Color.red(c))*f).toInt().coerceIn(0,255),
        (Color.green(c)+(Color.green(d)-Color.green(c))*f).toInt().coerceIn(0,255),
        (Color.blue(c)+(Color.blue(d)-Color.blue(c))*f).toInt().coerceIn(0,255))
    private fun light(c:Int,f:Float=.3f)=mix(c,Color.WHITE,f)
    private fun dark(c:Int,f:Float=.32f)=mix(c,rgb("18112C"),f)
    private fun alpha(c:Int,a:Int)=Color.argb(a,Color.red(c),Color.green(c),Color.blue(c))
    private val ink=rgb("20182F")
    private val metal=rgb("F2BB70")

    private val costumeColors=mapOf(
        "alien-ziblo" to "9264DF","alien-vrek" to "3DBEBA","alien-melu" to "7CB765","alien-unol" to "565BAE",
        "robot-bolt" to "4FA6CD","robot-zip" to "E2AB4D","robot-bella" to "CD7597","robot-echo" to "7772D8",
        "wizard-tinka" to "8D56BB","wizard-grum" to "4176BB","wizard-olva" to "A78652","wizard-morvi" to "628D6A",
        "hero-patch" to "268F96","hero-ripple" to "318DD1","hero-beacon" to "D9982B","hero-quill" to "7962BB",
        "hero-prism" to "CE6EAC","hero-compass" to "258A76","hero-velvet" to "80449D","hero-kettle" to "CA563E",
        "hero-loop" to "5F9A9F","hero-mirth" to "C24BAA",
        "villain-backlog" to "41486D","villain-detour" to "A55B42","villain-courtesy" to "8F7299",
        "villain-snooze" to "67304C","villain-pantry" to "8C55B5","villain-marshal" to "29645A",
        "villain-hush" to "503681","villain-snack" to "B98936","villain-clock" to "84444A","villain-jam" to "BF4077",
        "mythic-moss" to "678C43","mythic-flint" to "BD633C","mythic-honey" to "B58A43",
        "mythic-dusk" to "7962AE","mythic-glimmer" to "478EAE","mythic-bramble" to "A0584E",
        "mythic-fog" to "68858D","mythic-thistle" to "638F59","mythic-pebble" to "AB8E69","mythic-quirk" to "B94F72",
        "fantasy-ivo" to "3F8185","fantasy-runa" to "A75D3C","fantasy-mira" to "956CB2",
        "fantasy-nox" to "494B82","fantasy-vela" to "C28B45","fantasy-corin" to "7D8955",
        "fantasy-sable" to "734C86","fantasy-bram" to "B6893F","fantasy-elowen" to "74866B","fantasy-pippa" to "CB6677",
        "travel-taro" to "319B9E","travel-nova" to "385D9B","travel-soli" to "D3AA4F",
        "travel-iri" to "61769A","travel-luma" to "B55E9A","travel-kade" to "4D809E",
        "travel-pax" to "8263B4","travel-juno" to "CF793B","travel-oren" to "7D9BAE","travel-kiki" to "CF73B3"
    )
    private fun skin(p:SkinPalette)=rgb(when(p){
        SkinPalette.PEACH->"E4A47D";SkinPalette.TAN->"B87E58";SkinPalette.BROWN->"925C42"
        SkinPalette.DEEP_BROWN->"684A42";SkinPalette.OLIVE->"B39D65";SkinPalette.GREEN->"82C68E"
        SkinPalette.LAVENDER->"AC92D3";SkinPalette.METALLIC->"A3B5C9"
    })
    private fun hair(p:HairColor)=rgb(when(p){
        HairColor.BLACK->"302D42";HairColor.BROWN->"74503C";HairColor.BLOND->"D7AB60";HairColor.AUBURN->"AD5943"
        HairColor.SILVER->"B7C7DA";HairColor.BLUE->"4481C4";HairColor.PURPLE->"A761C6";HairColor.GREEN->"4DAB85"
    })
    private fun eye(p:EyeColor)=rgb(when(p){
        EyeColor.BROWN->"825035";EyeColor.BLUE->"4697D3";EyeColor.GREEN->"4F9B6F";EyeColor.GRAY->"9CAEBF"
        EyeColor.AMBER->"D89938";EyeColor.VIOLET->"9B67D7";EyeColor.GLOW->"74F5F4"
    })

    fun render(context: Context, scene: AvatarScene, size: Int = 900): Bitmap {
        require(size in 64..1600)
        val bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
        try {
            val canvas=Canvas(bitmap)
            canvas.scale(size/1000f,size/1000f)
            Rig(canvas,scene).draw(context)
            return bitmap
        } catch(e: Throwable) { bitmap.recycle(); throw e }
    }

    private class Rig(private val c: Canvas, private val scene: AvatarScene) {
        private val a=scene.appearance
        private val g=AvatarLayout.from(a.geometry)
        private val x=500f
        private val left=x-g.halfFace
        private val right=x+g.halfFace
        private val skin=AvatarRenderer.skin(a.palette)
        private val hair=AvatarRenderer.hair(a.hairColor)
        private val main=rgb(costumeColors[scene.characterId] ?: "507CB7")
        private val accent=light(main,.62f)
        private val alien=scene.rigId=="alien"
        private val robot=scene.rigId=="robot"
        private val wizard=scene.rigId=="wizard"
        private val villain=scene.rigId=="villain"
        private val mythic=scene.rigId=="mythic"
        private val fantasy=scene.rigId=="fantasy"
        private val traveler=scene.rigId=="traveler"
        private val pointedEars=alien || mythic || fantasy
        private fun p(color:Int)=Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color=color;isFilterBitmap=true }
        private fun gradient(color:Int, y0:Float,y1:Float)=p(color).apply {
            shader=LinearGradient(280f,y0,720f,y1,intArrayOf(light(color,.32f),color,dark(color,.47f)),null,Shader.TileMode.CLAMP)
        }
        private fun radial(color:Int,cx:Float,cy:Float,r:Float)=p(color).apply {
            shader=RadialGradient(cx,cy,r,intArrayOf(light(color,.38f),color,dark(color,.40f)),null,Shader.TileMode.CLAMP)
        }
        private fun path(draw:Path.()->Unit):Path=Path().apply(draw)
        private fun fill(shape:Path,paint:Paint)=c.drawPath(shape,paint)
        private fun solid(shape:Path,color:Int)=fill(shape,p(color))
        private fun line(shape:Path,color:Int,w:Float) {
            fill(shape,p(color).apply{style=Paint.Style.STROKE;strokeWidth=w;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND})
        }
        private fun oval(l:Float,t:Float,r:Float,b:Float,paint:Paint)=c.drawOval(l,t,r,b,paint)
        private fun circle(cx:Float,cy:Float,r:Float,color:Int)=c.drawCircle(cx,cy,r,p(color))
        private fun round(l:Float,t:Float,r:Float,b:Float,radius:Float,paint:Paint)=c.drawRoundRect(l,t,r,b,radius,radius,paint)
        private fun ring(cx:Float,cy:Float,r:Float,color:Int,w:Float) {
            c.drawCircle(cx,cy,r,p(color).apply { style=Paint.Style.STROKE;strokeWidth=w })
        }

        fun draw(context:Context) {
            // Fixed back-to-front rig, each feature retains its own anchors.
            background(context); rearEffects(); backHair(); body(); outfit(); neck()
            head(); ears(); eyes(); brows(); nose(); mouth(); facialHair(); frontHair()
            glasses(); extras(); frontEffects()
        }
        private fun background(context:Context) {
            c.drawColor(dark(main,.78f))
            val image=runCatching { context.assets.open("worlds/${scene.settingId}.webp").use { BitmapFactory.decodeStream(it) } }.getOrNull()
            if(image!=null) try { c.drawBitmap(image,null,RectF(0f,0f,1000f,1000f),p(Color.WHITE)) } finally { image.recycle() }
            c.drawRect(0f,0f,1000f,1000f,p(ink).apply {
                shader=LinearGradient(0f,0f,0f,1000f,intArrayOf(alpha(ink,55),alpha(dark(main,.75f),145),alpha(ink,215)),null,Shader.TileMode.CLAMP)
            })
        }
        private fun rearEffects() {
            c.drawCircle(500f,445f,408f,p(accent).apply{shader=RadialGradient(500f,445f,420f,intArrayOf(alpha(accent,75),alpha(accent,0)),null,Shader.TileMode.CLAMP)})
            ring(500f,450f,367f,alpha(accent,120),5f)
            ring(500f,450f,389f,alpha(metal,90),2f)
            c.save();c.rotate(-24f,500f,450f)
            oval(90f,330f,910f,570f,p(accent).apply{style=Paint.Style.STROKE;strokeWidth=4f;color=alpha(accent,120)})
            c.restore()
            if(mythic || fantasy) for(i in 0..11) {
                val angle=(-Math.PI/2+i*Math.PI/6)
                val px=500f+(cos(angle)*380).toFloat();val py=450f+(sin(angle)*380).toFloat()
                c.save();c.rotate(i*30f,px,py)
                val leaf=path{moveTo(px,py-22f);quadTo(px+22f,py,px,py+23f);quadTo(px-22f,py,px,py-22f);close()}
                fill(leaf,gradient(if(mythic) main else metal,py-22f,py+23f));c.restore()
            }
            if(traveler) {
                ring(500f,450f,410f,alpha(accent,115),3f)
                for(i in 0..7){
                    val angle=i*Math.PI/4
                    val px=500f+(cos(angle)*410).toFloat();val py=450f+(sin(angle)*410).toFloat()
                    circle(px,py,9f,accent);circle(px,py,4f,Color.WHITE)
                }
            }
            val random=Random(scene.characterId.hashCode())
            repeat(27){
                val px=random.nextInt(50,950).toFloat();val py=random.nextInt(70,885).toFloat()
                if(px<255f || px>745f || py<155f) circle(px,py,random.nextInt(2,7).toFloat(),alpha(accent,random.nextInt(95,235)))
            }
        }
        private fun backHair() {
            if(a.hair==Hair.LONG || a.hair==Hair.BRAIDS || a.hair==Hair.WAVY || a.hair==Hair.CURLY) {
                val length=when(a.hair){ Hair.LONG->820f;Hair.BRAIDS->790f;Hair.WAVY->680f;else->575f }
                fill(path{ moveTo(left-25f,330f);cubicTo(left-55f,140f,right+40f,125f,right+32f,330f)
                    cubicTo(right+55f,480f,right+52f,length-15f,right+5f,length);quadTo(500f,length+36f,left-15f,length)
                    cubicTo(left-65f,length-90f,left-30f,460f,left-25f,330f);close() },gradient(hair,170f,length))
                if(a.hair==Hair.BRAIDS) for(side in listOf(-1,1)) for(i in 0..7) {
                    val xx=500f+side*(g.halfFace+8f+if(i%2==0)0f else 10f)
                    oval(xx-31f,430f+i*42f,xx+31f,491f+i*42f,radial(hair,xx-12f,443f+i*42f,62f))
                }
            }
        }
        private fun body() {
            val cape=path{moveTo(325f,704f);quadTo(500f,652f,675f,704f);quadTo(833f,744f,920f,1000f)
                lineTo(80f,1000f);quadTo(145f,746f,325f,704f);close()}
            fill(cape,gradient(dark(main,.35f),680f,1000f))
            val torso=path{moveTo(320f,704f);quadTo(500f,650f,680f,704f);quadTo(828f,746f,830f,1000f)
                lineTo(170f,1000f);quadTo(172f,746f,320f,704f);close()}
            fill(torso,gradient(main,680f,1000f))
        }
        private fun outfit() {
            if(robot || scene.rigId=="hero" || alien || traveler) {
                for(side in listOf(-1,1)) {
                    c.save();c.scale(side.toFloat(),1f,500f,800f)
                    val shoulder=path{moveTo(325f,721f);quadTo(215f,732f,170f,850f);quadTo(257f,889f,358f,826f);close()}
                    fill(shoulder,gradient(light(main,.22f),720f,876f))
                    line(shoulder,alpha(accent,185),5f)
                    c.restore()
                }
                val panel=path{moveTo(365f,756f);lineTo(500f,800f);lineTo(635f,756f);lineTo(697f,998f);lineTo(303f,998f);close()}
                fill(panel,gradient(dark(main,.30f),760f,1000f))
                line(panel,alpha(accent,150),5f)
                if(traveler) {
                    for(side in listOf(-1,1)){
                        val bx=500f+side*196f
                        round(bx-39f,848f,bx+39f,894f,10f,gradient(dark(main,.4f),848f,894f))
                        for(i in 0..2) circle(bx-21f+i*21f,871f,5f,if(i==1)metal else accent)
                    }
                }
                if(robot) for(i in 0..3) {
                    round(391f,925f+i*14f,609f,933f+i*14f,4f,p(alpha(accent,120)))
                }
            } else {
                for(side in listOf(-1,1)){
                    c.save();c.scale(side.toFloat(),1f,500f,780f)
                    val collar=path{moveTo(330f,708f);lineTo(286f,775f);lineTo(344f,808f);lineTo(319f,852f)
                        lineTo(500f,975f);lineTo(434f,747f);close()}
                    fill(collar,gradient(light(main,.20f),700f,985f));line(collar,alpha(metal,185),4f);c.restore()
                }
                if(villain) {
                    val tie=path{moveTo(473f,786f);lineTo(527f,786f);lineTo(542f,900f);lineTo(500f,944f);lineTo(458f,900f);close()}
                    fill(tie,gradient(metal,786f,944f))
                }
                if(mythic || fantasy) for(side in listOf(-1,1)) for(i in 0..3){
                    val px=500f+side*(120f+i*25f);val py=792f+i*31f
                    val gem=path{moveTo(px,py-11f);lineTo(px+8f,py);lineTo(px,py+11f);lineTo(px-8f,py);close()}
                    fill(gem,gradient(metal,py-11f,py+11f))
                }
                if(wizard) for(i in 0..5) circle(500f+(if(i%2==0)-1 else 1)*(135f+i*10f),810f+i*24f,4f,metal)
            }
            // A distinct emblem derived from the fictional character ID, not user data.
            circle(500f,885f,57f,dark(main,.65f));ring(500f,885f,53f,metal,4f)
            val arms=when(Math.floorMod(scene.characterId.hashCode(),4)){0->4;1->5;2->6;else->7}
            val badge=path{for(i in 0 until arms*2){
                val angle=-Math.PI/2+i*Math.PI/arms;val radius=if(i%2==0)37f else 17f
                val px=500f+(cos(angle)*radius).toFloat();val py=885f+(sin(angle)*radius).toFloat()
                if(i==0)moveTo(px,py) else lineTo(px,py)
            };close()}
            fill(badge,gradient(metal,848f,922f));circle(500f,885f,7f,accent)
        }
        private fun neck() {
            val n=path{moveTo(427f,615f);lineTo(573f,615f);lineTo(593f,738f);quadTo(500f,795f,407f,738f);close()}
            fill(n,gradient(skin,625f,785f))
            if(robot) for(i in 0..2) line(path{moveTo(432f,693f+i*15f);quadTo(500f,717f+i*15f,568f,693f+i*15f)},dark(skin,.6f),6f)
            line(path{moveTo(407f,738f);quadTo(500f,799f,593f,738f)},metal,5f)
            if(traveler){
                val collar=path{moveTo(385f,730f);quadTo(500f,785f,615f,730f);lineTo(635f,765f)
                    quadTo(500f,838f,365f,765f);close()}
                fill(collar,gradient(main,730f,825f));line(collar,metal,4f)
            }
        }
        private fun head() {
            val jaw=g.halfJaw
            val h=path{
                moveTo(x,221f);cubicTo(left+22f,220f,left-18f,310f,left,445f)
                cubicTo(left-12f,544f,x-jaw-30f,621f,x-jaw,651f)
                quadTo(x-91f,704f,x,710f);quadTo(x+91f,704f,x+jaw,651f)
                cubicTo(x+jaw+30f,621f,right+12f,544f,right,445f)
                cubicTo(right+18f,310f,right-22f,220f,x,221f);close()
            }
            fill(h,radial(skin,420f,352f,490f))
            line(h,alpha(dark(skin,.5f),180),3.5f)
            c.save();c.clipPath(h)
            for(side in listOf(-1,1)){
                val cx=x+side*g.halfFace*.63f
                c.drawCircle(cx,517f,69f,p(skin).apply{shader=RadialGradient(cx,517f,69f,intArrayOf(alpha(light(rgb("D76C7D"),.08f),if(robot)30 else 120),alpha(skin,0)),null,Shader.TileMode.CLAMP)})
            }
            oval(405f,250f,540f,332f,p(skin).apply{shader=RadialGradient(470f,290f,90f,intArrayOf(alpha(light(skin,.6f),100),alpha(skin,0)),null,Shader.TileMode.CLAMP)})
            if(robot){
                for(side in listOf(-1,1)){
                    val sx=x+side*g.halfFace*.82f
                    line(path{moveTo(sx,350f);lineTo(sx+side*16f,412f);lineTo(sx+side*10f,548f);lineTo(sx-side*32f,610f)},dark(skin,.55f),5f)
                    ring(sx,545f,13f,accent,4f)
                }
                line(path{moveTo(460f,255f);lineTo(460f,305f);lineTo(540f,305f);lineTo(540f,255f)},dark(skin,.5f),4f)
            }
            c.restore()
        }
        private fun ears() {
            for(side in listOf(-1,1)){
                val ex=x+side*(g.halfFace-5f)
                val e=path{moveTo(ex-side*6f,433f);quadTo(ex+side*35f,if(pointedEars)374f else 439f,ex+side*(if(pointedEars)68f else 46f),if(pointedEars)368f else 458f)
                    quadTo(ex+side*64f,515f,ex+side*8f,543f);quadTo(ex-side*13f,510f,ex-side*6f,433f);close()}
                fill(e,radial(skin,ex-side*12f,454f,95f))
                line(path{moveTo(ex+side*11f,465f);quadTo(ex+side*46f,447f,ex+side*16f,517f)},dark(skin,.31f),7f)
                if(robot){circle(ex+side*34f,474f,24f,dark(main,.5f));ring(ex+side*34f,474f,19f,accent,6f)}
                if(traveler){circle(ex+side*28f,474f,30f,dark(main,.5f));ring(ex+side*28f,474f,25f,accent,5f);circle(ex+side*28f,474f,8f,metal)}
            }
        }
        private fun eyes() {
            for(side in listOf(-1,1)) {
                val cx=x+side*g.eyeX;val cy=451f
                val rx=g.eyeWidth/2;val ry=g.eyeHeight/2
                val lid=path{moveTo(cx-rx,cy);quadTo(cx,cy-ry*1.65f,cx+rx,cy);quadTo(cx,cy+ry*1.76f,cx-rx,cy);close()}
                oval(cx-rx-12f,cy-ry-15f,cx+rx+12f,cy+ry+15f,p(alpha(dark(skin,.55f),95)))
                fill(lid,gradient(rgb("F9F3EC"),cy-ry,cy+ry))
                c.save();c.clipPath(lid)
                val ir=minOf(rx*.49f,maxOf(11f,ry*.82f))
                c.drawCircle(cx+2f,cy,ir,p(eye(a.eyeColor)).apply{
                    shader=RadialGradient(cx-4f,cy-5f,ir*1.55f,intArrayOf(light(eye(a.eyeColor),.45f),eye(a.eyeColor),dark(eye(a.eyeColor),.64f)),null,Shader.TileMode.CLAMP)
                })
                circle(cx+2f,cy,ir*.46f,ink);circle(cx-ir*.16f,cy-ir*.29f,maxOf(3f,ir*.22f),Color.WHITE)
                circle(cx+ir*.35f,cy+ir*.35f,maxOf(2f,ir*.10f),alpha(Color.WHITE,185))
                c.restore()
                line(path{moveTo(cx-rx,cy);quadTo(cx,cy-ry*1.65f,cx+rx,cy)},dark(hair,.58f),5.5f)
                line(path{moveTo(cx-rx+4f,cy+3f);quadTo(cx,cy+ry*1.58f,cx+rx-4f,cy+3f)},alpha(dark(skin,.5f),220),2.7f)
            }
        }
        private fun brows() {
            for(side in listOf(-1,1)) {
                val cx=x+side*g.eyeX;val w=g.eyeWidth*.56f
                val y=g.browY
                val shape=path{moveTo(cx-side*w,y+g.browSlope);quadTo(cx,y-13f,cx+side*w,y+2f)
                    quadTo(cx,y+3f,cx-side*w,y+g.browSlope+10f);close()}
                fill(shape,gradient(dark(hair,.22f),y-13f,y+25f))
            }
        }
        private fun nose() {
            val nw=g.noseWidth/2;val b=g.noseBottom
            val n=path{moveTo(500f,472f);quadTo(500f-nw*.35f,b-25f,500f-nw,b-16f)
                cubicTo(500f-nw-10f,b+4f,500f-10f,b+13f,500f,b+6f)
                cubicTo(500f+10f,b+13f,500f+nw+10f,b+4f,500f+nw,b-16f)
                quadTo(500f+nw*.3f,b-25f,500f,472f);close()}
            fill(n,radial(skin,491f,b-33f,88f))
            oval(500f-nw+3f,b-3f,500f-nw*.15f,b+6f,p(alpha(dark(skin,.58f),150)))
            oval(500f+nw*.15f,b-3f,500f+nw-3f,b+6f,p(alpha(dark(skin,.58f),150)))
            oval(485f,b-27f,512f,b-13f,p(alpha(light(skin,.48f),160)))
        }
        private fun mouth() {
            val w=g.mouthWidth/2;val y=620f
            val lip=mix(skin,rgb("B44F68"),.47f)
            val shape=path{moveTo(500f-w,y-7f);quadTo(500f-w*.44f,y-g.lipHeight,500f,y-7f)
                quadTo(500f+w*.44f,y-g.lipHeight,500f+w,y-7f)
                cubicTo(500f+w*.65f,y+g.lipHeight+16f,500f-w*.55f,y+g.lipHeight+16f,500f-w,y-7f);close()}
            fill(shape,gradient(lip,y-22f,y+43f))
            line(path{moveTo(500f-w+4f,y-6f);quadTo(500f,y+20f,500f+w-4f,y-6f)},dark(lip,.6f),4f)
            line(path{moveTo(500f-w*.38f,y+g.lipHeight+5f);quadTo(500f,y+g.lipHeight+15f,500f+w*.34f,y+g.lipHeight+4f)},alpha(light(lip,.4f),150),3f)
        }
        private fun facialHair() {
            if(a.beard!=Beard.NONE){
                val jaw=g.halfJaw
                val beard=when(a.beard){
                    Beard.STUBBLE -> path{moveTo(left+15f,533f);quadTo(left+65f,614f,440f,650f);quadTo(500f,668f,560f,650f)
                        quadTo(right-65f,614f,right-15f,533f);quadTo(500f+jaw+25f,695f,500f,713f);quadTo(500f-jaw-25f,695f,left+15f,533f);close()}
                    Beard.GOATEE -> path{moveTo(443f,651f);quadTo(500f,674f,557f,651f);quadTo(574f,718f,500f,744f);quadTo(426f,718f,443f,651f);close()}
                    else -> path{moveTo(left+19f,510f);quadTo(left+44f,578f,408f,630f);quadTo(435f,660f,500f,660f)
                        quadTo(565f,660f,592f,630f);quadTo(right-44f,578f,right-19f,510f)
                        cubicTo(right-6f,690f,603f,735f,500f,762f);cubicTo(397f,735f,left+6f,690f,left+19f,510f);close()}
                }
                fill(beard,if(a.beard==Beard.STUBBLE)p(alpha(dark(hair,.2f),105)) else gradient(hair,535f,760f))
                if(a.beard!=Beard.STUBBLE) { c.save();c.clipPath(beard);for(i in 0..20){
                    val bx=left+i*(right-left)/20f
                    line(path{moveTo(bx,570f);quadTo(bx+8f,665f,500f+(bx-500f)*.7f,751f)},alpha(light(hair,.18f),100),3f)
                };c.restore() }
            }
            if(a.moustache!=Moustache.NONE){
                val curl=a.moustache==Moustache.CURLY
                for(side in listOf(-1,1)) {
                    c.save();c.scale(side.toFloat(),1f,500f,600f)
                    val moustache=path{moveTo(500f,592f);quadTo(533f,572f,570f,596f)
                        quadTo(if(curl)619f else 580f,if(curl)613f else 605f,if(curl)624f else 586f,if(curl)579f else 610f)
                        quadTo(613f,638f,551f,619f);quadTo(518f,613f,500f,601f);close()}
                    fill(moustache,gradient(hair,580f,633f));c.restore()
                }
            }
        }
        private fun frontHair() {
            // Keep the eyes, brow and nose anchors unobstructed; all seven styles are distinct.
            if(a.hair==Hair.NONE) return
            val cap=path{
                moveTo(left-19f,430f);cubicTo(left-67f,239f,left+5f,155f,500f,155f)
                cubicTo(right-14f,155f,right+56f,237f,right+19f,430f)
                quadTo(right-4f,366f,right-15f,317f);quadTo(500f,345f,left+20f,311f)
                quadTo(left+6f,365f,left-19f,430f);close()
            }
            when(a.hair) {
                Hair.CREST -> {
                    val crest=path{moveTo(left+18f,335f);quadTo(left-10f,244f,449f,229f);quadTo(457f,108f,521f,91f)
                        quadTo(549f,160f,575f,197f);quadTo(650f,158f,right+22f,289f);lineTo(right-15f,375f)
                        quadTo(543f,301f,left+18f,335f);close()}
                    fill(crest,gradient(hair,90f,390f));line(crest,alpha(light(hair,.35f),160),4f)
                }
                Hair.CURLY -> {
                    fill(cap,gradient(hair,150f,430f))
                    for(i in 0..8){
                        val cx=left-12f+i*(right-left+24f)/8f
                        val cy=239f+if(i==0||i==8)42f else (i%2)*19f
                        c.drawCircle(cx,cy,48f,radial(hair,cx-17f,cy-22f,68f))
                        line(path{moveTo(cx-19f,cy+12f);quadTo(cx-31f,cy-26f,cx+10f,cy-26f);quadTo(cx+33f,cy-18f,cx+11f,cy+1f)},alpha(light(hair,.35f),145),4f)
                    }
                }
                Hair.BRAIDS -> {
                    fill(cap,gradient(hair,150f,430f))
                    for(i in 1..7){ val cx=left+i*(right-left)/8f;line(path{moveTo(500f+(cx-500f)*.6f,179f);quadTo(cx,247f,cx,319f)},alpha(dark(hair,.42f),170),8f) }
                }
                Hair.SHORT,Hair.WAVY,Hair.LONG -> {
                    fill(cap,gradient(hair,155f,430f))
                    val sweep=path{moveTo(left-18f,327f);cubicTo(left-12f,163f,475f,154f,right+10f,271f)
                        quadTo(583f,283f,445f,344f);quadTo(390f,365f,left+15f,358f);close()}
                    fill(sweep,radial(hair,410f,193f,385f))
                    if(a.hair==Hair.WAVY||a.hair==Hair.LONG) for(side in listOf(-1,1)) {
                        val xx=x+side*(g.halfFace+3f)
                        val lock=path{moveTo(xx,286f);quadTo(xx+side*46f,385f,xx+side*13f,460f)
                            quadTo(xx-side*13f,540f,xx+side*23f,if(a.hair==Hair.LONG)713f else 525f)
                            quadTo(xx-side*45f,548f,xx-side*35f,459f);quadTo(xx-side*18f,361f,xx,286f);close()}
                        fill(lock,gradient(hair,280f,720f))
                    }
                    for(i in 0..5) line(path{moveTo(left+26f+i*23f,303f-i*9f);quadTo(431f+i*20f,183f+i*8f,right-9f-i*12f,264f+i*9f)},alpha(light(hair,.29f),130),4f)
                }
                else -> Unit
            }
        }
        private fun glasses() {
            if(a.glasses==Glasses.NONE) return
            val ey=g.eyeX;val r=g.eyeWidth*.68f+8f
            val frame=if(robot)accent else dark(main,.60f)
            val hi=light(frame,.48f)
            for(side in listOf(-1,1)){
                val cx=x+side*ey
                val rect=RectF(cx-r,410f,cx+r,495f)
                val lens=path{if(a.glasses==Glasses.ROUND)addOval(rect,Path.Direction.CW) else addRoundRect(rect,if(a.glasses==Glasses.VISOR)24f else 12f,if(a.glasses==Glasses.VISOR)24f else 12f,Path.Direction.CW)}
                solid(lens,alpha(if(a.glasses==Glasses.VISOR)rgb("80CDE8") else rgb("C8E8FF"),if(a.glasses==Glasses.VISOR)105 else 30))
                line(lens,frame,10f);line(path{moveTo(cx-r+11f,423f);quadTo(cx-r*.1f,403f,cx+r*.62f,417f)},hi,3f)
                line(path{moveTo(cx+side*r,432f);lineTo(x+side*(g.halfFace+18f),444f)},frame,8f)
            }
            line(path{moveTo(500f-ey+r,438f);quadTo(500f,423f,500f+ey-r,438f)},frame,8f)
        }
        private fun extras() {
            when(a.extra){
                Extra.NONE->Unit
                Extra.FRECKLES->for(side in listOf(-1,1)) for(i in 0..5) circle(x+side*(g.halfFace*.40f+i*12f),510f+(i%3)*10f,3.8f,alpha(dark(skin,.45f),150))
                Extra.STAR_MARK->{
                    val cx=x+g.halfFace*.64f;val cy=524f
                    val star=path{moveTo(cx,cy-26f);lineTo(cx+7f,cy-7f);lineTo(cx+26f,cy);lineTo(cx+7f,cy+7f);lineTo(cx,cy+26f);lineTo(cx-7f,cy+7f);lineTo(cx-26f,cy);lineTo(cx-7f,cy-7f);close()}
                    fill(star,gradient(metal,cy-26f,cy+26f))
                }
                Extra.GLOW_MARKS->for(side in listOf(-1,1)) for(i in 0..2) circle(x+side*(g.halfFace*.57f+i*12f),515f+i*9f,5f,accent)
            }
            if(alien) {
                for(side in listOf(-1,1)){
                    line(path{moveTo(x+side*g.halfFace*.80f,235f);quadTo(x+side*250f,156f,x+side*260f,148f)},dark(main,.25f),13f)
                    c.drawCircle(x+side*260f,148f,25f,radial(accent,x+side*260f-7f,139f,40f));ring(x+side*260f,148f,25f,metal,3f)
                }
            }
            if(mythic){
                for(side in listOf(-1,1)){
                    val base=x+side*g.halfFace*.75f
                    val horn=path{moveTo(base-28f,250f);quadTo(base+side*68f,205f,base+side*73f,108f)
                        quadTo(base+side*133f,188f,base+side*28f,278f);quadTo(base,283f,base-28f,250f);close()}
                    fill(horn,gradient(metal,108f,278f));line(horn,dark(main,.4f),3f)
                    for(i in 0..2) circle(base+side*(25f+i*18f),237f-i*25f,5f,accent)
                }
            }
            if(fantasy){
                val diadem=path{moveTo(x-102f,291f);quadTo(x,322f,x+102f,291f)}
                line(diadem,metal,7f);circle(x,310f,12f,accent);ring(x,310f,13f,metal,3f)
            }
            if(wizard){
                val brooch=path{moveTo(500f,137f);lineTo(516f,165f);lineTo(500f,193f);lineTo(484f,165f);close()}
                fill(brooch,gradient(metal,137f,193f));circle(500f,165f,7f,accent)
            }
        }
        private fun frontEffects(){
            for(i in 0..3){
                val xx=if(i%2==0)106f+i*16f else 891f-i*16f;val yy=760f+i*47f
                circle(xx,yy,7f,accent);circle(xx,yy,2f,Color.WHITE)
            }
            c.drawRect(0f,0f,1000f,1000f,p(ink).apply{shader=RadialGradient(500f,455f,675f,intArrayOf(Color.TRANSPARENT,Color.TRANSPARENT,alpha(ink,115)),floatArrayOf(0f,.65f,1f),Shader.TileMode.CLAMP)})
        }
    }
}

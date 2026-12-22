package fi.vladi.versome.avatar

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class AppearanceTest {
    @Test fun roundTripOfPortableAppearanceDoesNotContainPhotoOrIdentity() {
        val scene = AvatarScene(characterId="hero-patch",appearance=Appearance(
            geometry=FaceShape(faceWidth=65,eyeSpacing=40),hair=Hair.BRAIDS,
            glasses=Glasses.ROUND,eyeColor=EyeColor.AMBER,beard=Beard.GOATEE),
            rigId="hero-human",poseId="portrait-front",outfitId="repair-hero")
        val encoded = Json.encodeToString(AvatarScene.serializer(),scene)
        assertEquals(scene,Json.decodeFromString(AvatarScene.serializer(),encoded))
        listOf("photo","uri","bitmap","embedding","landmarks").forEach { assertFalse(encoded.contains(it,ignoreCase=true)) }
    }

    @Test fun boundedControlsAndVersion() {
        assertThrows(IllegalArgumentException::class.java) { FaceShape(eyeSpacing=101) }
        assertThrows(IllegalArgumentException::class.java) { FaceShape(eyeSpacing=43) }
        assertThrows(IllegalArgumentException::class.java) { Appearance(schemaVersion=2) }
        assertThrows(IllegalArgumentException::class.java) {
            AvatarScene(characterId="../escape",appearance=Appearance(),rigId="basic")
        }
        assertEquals(0,artisticValue(-5f,0f,1f))
        assertEquals(100,artisticValue(5f,0f,1f))
        assertEquals(50,artisticValue(Float.NaN,0f,1f))
    }

    private val face=FaceContours(
        outline=listOf(Pt(150f,0f),Pt(290f,90f),Pt(280f,225f),Pt(230f,320f),Pt(150f,360f),Pt(70f,320f),Pt(20f,225f),Pt(10f,90f)),
        leftEye=listOf(Pt(58f,135f),Pt(85f,124f),Pt(112f,135f),Pt(85f,148f)),
        rightEye=listOf(Pt(188f,135f),Pt(215f,124f),Pt(242f,135f),Pt(215f,148f)),
        noseBridge=listOf(Pt(150f,139f),Pt(149f,220f)),noseBase=listOf(Pt(123f,230f),Pt(178f,230f)),
        upperLip=listOf(Pt(97f,270f),Pt(150f,259f),Pt(203f,270f)),
        lowerLip=listOf(Pt(97f,270f),Pt(150f,289f),Pt(203f,270f)),
        leftBrow=listOf(Pt(55f,105f),Pt(85f,92f),Pt(115f,100f)),
        rightBrow=listOf(Pt(185f,100f),Pt(215f,92f),Pt(245f,105f))
    )
    @Test fun coarseGeometryIsTranslationAndScaleInvariant() {
        fun scale(points: List<Pt>) = points.map { Pt(it.x*2f+100f,it.y*2f+250f) }
        val scaled=FaceContours(scale(face.outline),scale(face.leftEye),scale(face.rightEye),
            scale(face.noseBridge),scale(face.noseBase),scale(face.upperLip),scale(face.lowerLip),
            scale(face.leftBrow),scale(face.rightBrow))
        val a=FaceGeometry.measure(face)
        assertNotNull(a)
        assertEquals(a,FaceGeometry.measure(scaled))
        assertTrue(a!!.values().all { it in 0..100 && it%5==0 })
    }
    @Test fun malformedOrMissingContoursDoNotInventMeasurements() {
        assertNull(FaceGeometry.measure(face.copy(outline=emptyList())))
        assertNull(FaceGeometry.measure(face.copy(leftEye=listOf(Pt(Float.NaN,0f),Pt(1f,2f)))))
    }
}

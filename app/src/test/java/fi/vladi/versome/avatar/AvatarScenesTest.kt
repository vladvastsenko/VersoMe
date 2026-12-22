package fi.vladi.versome.avatar

import fi.vladi.versome.game.Catalog
import fi.vladi.versome.game.QuizEngine
import fi.vladi.versome.game.Session
import fi.vladi.versome.data.ResultRow
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class AvatarScenesTest {
    private val catalog by lazy {
        val file=listOf(File("src/main/assets/catalog.json"),File("app/src/main/assets/catalog.json")).first { it.isFile }
        Json.decodeFromString(Catalog.serializer(),file.readText())
    }
    @Test fun allCharactersHaveVersionedPersonalRigs() {
        val known=setOf("alien","robot","wizard","hero","villain","mythic","fantasy","traveler")
        for(u in catalog.universes) for(c in u.characters){
            val a=Appearance(geometry=FaceShape(faceWidth=80),hair=Hair.BRAIDS,glasses=Glasses.ROUND)
            val scene=AvatarScenes.create(u.id,c.id,a)
            assertTrue(scene.rigId in known)
            assertEquals(scene,AvatarScenes.decode(AvatarScenes.encode(scene),u.id,c.id))
            assertNull(AvatarScenes.decode(AvatarScenes.encode(scene),u.id,"wrong"))
            assertNull(AvatarScenes.decode(AvatarScenes.encode(scene.copy(rigId="fake")),u.id,c.id))
        }
    }
    @Test fun originalSavedResultsRemainStockAndPersonalSnapshotIsImmutable() {
        val u=catalog.universes.first();val c=u.characters.first()
        val stock=ResultRow("id",u.id,c.id,"10,20,30,40,50,60",1700000000000L,1)
        assertNull(stock.avatarScene())
        val original=Appearance(hair=Hair.CURLY)
        val scene=AvatarScenes.create(u.id,c.id,original)
        val result=stock.copy(appearanceSnapshot=AvatarScenes.encode(scene))
        val newSaved=original.copy(hair=Hair.SHORT)
        assertNotEquals(newSaved,result.avatarScene()?.appearance)
        assertEquals(original,result.avatarScene()?.appearance)
    }
    @Test fun identicalAnswersIgnoreAppearance() {
        for(u in catalog.universes){
            var session=QuizEngine.newSession(catalog,u,43)
            for(q in QuizEngine.questions(u,session)) session=QuizEngine.append(u,session,q.answers.first().id)
            val withAvatar=session.copy(appearance=Appearance(geometry=FaceShape(noseWidth=100,eyeSpacing=0),hair=Hair.CREST))
            assertEquals(QuizEngine.profile(u,session),QuizEngine.profile(u,withAvatar))
            assertEquals(QuizEngine.match(u,QuizEngine.profile(u,session)),QuizEngine.match(u,QuizEngine.profile(u,withAvatar)))
            assertTrue(QuizEngine.canResume(catalog,withAvatar))
            assertEquals(withAvatar,Json.decodeFromString(Session.serializer(),Json.encodeToString(Session.serializer(),withAvatar)))
        }
    }
    @Test fun skinAndHairChoicesNeverChangeQuizIdentityOrRarity() {
        for (u in catalog.universes) {
            var session = QuizEngine.newSession(catalog,u,108)
            for (q in QuizEngine.questions(u,session)) session = QuizEngine.append(u,session,q.answers.last().id)
            val baseline = QuizEngine.profile(u,session)
            val expected = QuizEngine.match(u,baseline)
            for (palette in SkinPalette.entries) for (hair in Hair.entries) {
                val look = Appearance(palette=palette,hair=hair)
                val personalized = session.copy(appearance=look)
                assertEquals(baseline,QuizEngine.profile(u,personalized))
                val actual = QuizEngine.match(u,QuizEngine.profile(u,personalized))
                assertEquals(expected.id,actual.id)
                assertEquals(expected.rarity,actual.rarity)
                val scene = AvatarScenes.create(u.id,actual.id,look)
                assertEquals(look,AvatarScenes.decode(AvatarScenes.encode(scene),u.id,actual.id)?.appearance)
            }
        }
    }

    @Test fun allAnchorExtremesStayInsideFace() {
        for(face in listOf(0,100))for(spacing in listOf(0,100))for(eye in listOf(0,100)){
            val g=AvatarLayout.from(FaceShape(faceWidth=face,eyeSpacing=spacing,eyeWidth=eye,jawWidth=100))
            assertTrue(g.eyeX+g.eyeWidth/2 < g.halfFace)
            assertTrue(g.eyeX > g.eyeWidth/2)
            assertTrue(g.halfJaw < g.halfFace)
        }
        val a=AvatarLayout.from(FaceShape())
        val b=AvatarLayout.from(FaceShape(100,100,100,100,100,100,100,100,100,100,100))
        assertTrue(a.halfFace!=b.halfFace && a.halfJaw!=b.halfJaw && a.eyeX!=b.eyeX && a.eyeWidth!=b.eyeWidth &&
            a.eyeHeight!=b.eyeHeight && a.noseWidth!=b.noseWidth && a.noseBottom!=b.noseBottom &&
            a.mouthWidth!=b.mouthWidth && a.lipHeight!=b.lipHeight && a.browY!=b.browY && a.browSlope!=b.browSlope)
    }
}

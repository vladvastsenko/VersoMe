package fi.vladi.versome.avatar

import kotlinx.serialization.json.Json

/** Version-1 portrait rigs. More rigs, poses and outfits can be added without changing quiz traits. */
object AvatarScenes {
    private val codec = Json { encodeDefaults = true; ignoreUnknownKeys = false }
    fun rigFor(universeId: String): String = when (universeId) {
        "aliens" -> "alien"
        "robots" -> "robot"
        "wizards" -> "wizard"
        "heroes" -> "hero"
        "villains" -> "villain"
        "mythics" -> "mythic"
        "fantasy" -> "fantasy"
        "travelers" -> "traveler"
        else -> "fantasy"
    }
    fun create(universeId: String, characterId: String, appearance: Appearance): AvatarScene =
        AvatarScene(characterId = characterId, appearance = appearance, rigId = rigFor(universeId),
            outfitId = characterId, settingId = universeId)
    /** A snapshot belongs to exactly one fictional character and a supported rig. */
    fun valid(scene: AvatarScene, universeId: String, characterId: String): Boolean =
        scene == create(universeId,characterId,scene.appearance)
    fun encode(scene: AvatarScene): String = codec.encodeToString(AvatarScene.serializer(),scene)
    fun decode(value: String?, universeId: String, characterId: String): AvatarScene? {
        if (value.isNullOrBlank() || value.length > 8192) return null
        return runCatching { codec.decodeFromString(AvatarScene.serializer(),value) }
            .getOrNull()?.takeIf { valid(it,universeId,characterId) }
    }
    fun encodeAppearance(value: Appearance): String = codec.encodeToString(Appearance.serializer(),value)
    fun decodeAppearance(value: String?): Appearance? {
        if(value.isNullOrBlank() || value.length>4096) return null
        return runCatching { codec.decodeFromString(Appearance.serializer(),value) }.getOrNull()
    }
}

/** Normalized front-facing bust layout (1000x1000 design coordinates).
 * All controls deform anchors rather than stretching an already painted face.
 */
internal data class AvatarLayout(
    val halfFace: Float, val halfJaw: Float, val eyeX: Float, val eyeWidth: Float,
    val eyeHeight: Float, val noseWidth: Float, val noseBottom: Float,
    val mouthWidth: Float, val lipHeight: Float, val browY: Float, val browSlope: Float
) {
    companion object {
        fun from(s: FaceShape): AvatarLayout {
            fun between(value: Int,lo: Float,hi: Float) = lo+(hi-lo)*value/100f
            val half = between(s.faceWidth,172f,226f)
            val spacing = half * between(s.eyeSpacing,.43f,.58f)
            val eyeW = half * between(s.eyeWidth,.38f,.54f)
            return AvatarLayout(
                half,half*between(s.jawWidth,.58f,.92f),spacing,eyeW,
                between(s.eyeOpening,31f,64f),between(s.noseWidth,46f,83f),
                between(s.noseLength,546f,578f),half*between(s.mouthWidth,.61f,.94f),
                between(s.lipFullness,9f,22f),between(s.browHeight,383f,350f),
                between(s.browTilt,2f,17f)
            )
        }
    }
}

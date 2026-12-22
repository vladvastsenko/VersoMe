package fi.vladi.versome.avatar

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/**
 * Portable, coarse artistic controls. These are NOT facial embeddings, identity
 * descriptors or quiz traits. All values are editable and quantized to 5 steps.
 * Default 50 means a neutral stylized feature. No images or raw landmark paths.
 */
@Serializable
data class FaceShape(
    val faceWidth: Int = 50, val jawWidth: Int = 50, val eyeSpacing: Int = 50,
    val eyeWidth: Int = 50, val eyeOpening: Int = 50,
    val noseWidth: Int = 50, val noseLength: Int = 50,
    val mouthWidth: Int = 50, val lipFullness: Int = 50,
    val browHeight: Int = 50, val browTilt: Int = 50
) {
    init { require(values().all { it in 0..100 && it % 5 == 0 }) }
    fun values() = listOf(faceWidth,jawWidth,eyeSpacing,eyeWidth,eyeOpening,
        noseWidth,noseLength,mouthWidth,lipFullness,browHeight,browTilt)
}

@Serializable enum class Hair { NONE, SHORT, WAVY, CURLY, LONG, BRAIDS, CREST }
@Serializable enum class HairColor { BLACK, BROWN, BLOND, AUBURN, SILVER, BLUE, PURPLE, GREEN }
@Serializable enum class EyeColor { BROWN, BLUE, GREEN, GRAY, AMBER, VIOLET, GLOW }
@Serializable enum class SkinPalette { PEACH, TAN, BROWN, DEEP_BROWN, OLIVE, GREEN, LAVENDER, METALLIC }
@Serializable enum class Beard { NONE, STUBBLE, GOATEE, FULL }
@Serializable enum class Moustache { NONE, SHORT, CURLY }
@Serializable enum class Glasses { NONE, ROUND, SQUARE, VISOR }
@Serializable enum class Extra { NONE, FRECKLES, STAR_MARK, GLOW_MARKS }

@Serializable
data class Appearance(
    val schemaVersion: Int = 1,
    val geometry: FaceShape = FaceShape(),
    val hair: Hair = Hair.SHORT,
    val hairColor: HairColor = HairColor.BROWN,
    val eyeColor: EyeColor = EyeColor.BROWN,
    val palette: SkinPalette = SkinPalette.PEACH,
    val beard: Beard = Beard.NONE,
    val moustache: Moustache = Moustache.NONE,
    val glasses: Glasses = Glasses.NONE,
    val extra: Extra = Extra.NONE
) {
    init { require(schemaVersion == 1) }
}

/** Future poses and costumes have independent IDs; changes do not change quiz identity. */
@Serializable
data class AvatarScene(
    val schemaVersion: Int = 1,
    val characterId: String,
    val appearance: Appearance,
    val rigId: String,
    val poseId: String = "portrait-front",
    val outfitId: String = "default",
    val settingId: String = "default",
    val expressionId: String = "smile"
) {
    init {
        require(schemaVersion == 1)
        require(listOf(characterId,rigId,poseId,outfitId,settingId,expressionId).all { it.matches(Regex("[a-z0-9][a-z0-9-]{0,79}")) })
    }
}

/** Stable back-to-front drawing order shared with a future Swift renderer. */
enum class AvatarLayer { BACKGROUND, REAR_EFFECTS, BACK_HAIR, BODY, OUTFIT, NECK, HEAD,
    EARS, EYES, BROWS, NOSE, MOUTH, FACIAL_HAIR, FRONT_HAIR, GLASSES, EXTRA, FRONT_EFFECTS }

internal fun artisticValue(value: Float, low: Float, high: Float): Int =
    if (!value.isFinite() || high <= low) 50
    else (((value-low)/(high-low)*20f).coerceIn(0f,20f).roundToInt()*5)

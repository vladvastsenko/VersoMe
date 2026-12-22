package fi.vladi.versome.quest

import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr

/** Story trophies, not psychological scores. Stable IDs are derived from completed paths.
 * No duplication of stored data, random rewards, purchases or XP farming. */
enum class StoryReward(val title: TextKey, val detail: TextKey, val companion: Boolean = false) {
    PIKO(TextKey.REWARD_PIKO,TextKey.REWARD_PIKO_INFO,true),
    FESTIVAL_BADGE(TextKey.REWARD_BADGE,TextKey.REWARD_BADGE_INFO),
    CAFE_KEY(TextKey.REWARD_CAFE,TextKey.REWARD_CAFE_INFO),
    SKY_SEED(TextKey.REWARD_SEED,TextKey.REWARD_SEED_INFO),
    STAR_LANTERN(TextKey.REWARD_LANTERN,TextKey.REWARD_LANTERN_INFO),
    HUM(TextKey.REWARD_HUM,TextKey.REWARD_HUM_INFO,true),
    ROUTE_POSTCARD(TextKey.REWARD_POSTCARD,TextKey.REWARD_POSTCARD_INFO),
    QUESTION_COMPASS(TextKey.REWARD_COMPASS,TextKey.REWARD_COMPASS_INFO),
    FESTIVAL_PASS(TextKey.REWARD_PASS,TextKey.REWARD_PASS_INFO),
    TEA_KETTLE(TextKey.REWARD_KETTLE,TextKey.REWARD_KETTLE_INFO),
    CLOCK_BUTTON(TextKey.REWARD_BUTTON,TextKey.REWARD_BUTTON_INFO),
    TIK(TextKey.REWARD_TIK,TextKey.REWARD_TIK_INFO,true),
    LIBRARY_CARD(TextKey.REWARD_LIBRARY,TextKey.REWARD_LIBRARY_INFO),
    FUTURE_LETTER(TextKey.REWARD_LETTER,TextKey.REWARD_LETTER_INFO),
    BLANK_BOOK(TextKey.REWARD_BOOK,TextKey.REWARD_BOOK_INFO)
}

data class StoryProgress(val rewards: Set<StoryReward>, val completedEpisodes: Set<String>) {
    val items get() = rewards.filterNot { it.companion }
    val companions get() = rewards.filter { it.companion }
    val endingCount get() = rewards.size
    val level get() = 1 + endingCount / 3
    val secretUnlocked get() = completedEpisodes.containsAll(QuestSeries.mainEpisodeIds) &&
        StoryReward.PIKO in rewards && StoryReward.STAR_LANTERN in rewards
}

object AdventureProgress {
    private val byEnding = mapOf(
        "misaddressed-portal-v1" to mapOf("end-guide" to StoryReward.PIKO,"end-party" to StoryReward.FESTIVAL_BADGE,"end-cafe" to StoryReward.CAFE_KEY),
        "missing-star-v1" to mapOf("end-sky" to StoryReward.SKY_SEED,"end-lantern" to StoryReward.STAR_LANTERN,"end-show" to StoryReward.HUM),
        "map-of-tomorrow-v1" to mapOf("end-bridge" to StoryReward.ROUTE_POSTCARD,"end-surprise" to StoryReward.QUESTION_COMPASS,"end-friends" to StoryReward.FESTIVAL_PASS),
        "borrowed-minutes-v1" to mapOf("end-tea" to StoryReward.TEA_KETTLE,"end-clock" to StoryReward.CLOCK_BUTTON,"end-minute" to StoryReward.TIK),
        "secret-hour-v1" to mapOf("end-library" to StoryReward.LIBRARY_CARD,"end-letter" to StoryReward.FUTURE_LETTER,"end-story" to StoryReward.BLANK_BOOK)
    )

    fun rewardForNode(quest: QuestDefinition,node: QuestNode): StoryReward? =
        if(node.choices.isEmpty()) byEnding[quest.id]?.get(node.id) else null

    fun reward(quest: QuestDefinition,path: String): StoryReward? =
        rewardForNode(quest,QuestEngine.trace(quest,path).last().node)

    // The same epilogue is used in the scene, readable comic, PNG and PDF.
    fun caption(lang: String,quest: QuestDefinition,node: QuestNode): String {
        val narration=tr(lang,node.narration)
        val reward=rewardForNode(quest,node) ?: return narration
        return narration+"\n\n"+tr(lang,TextKey.STORY_REWARD_LINE,tr(lang,reward.title),tr(lang,reward.detail))
    }

    /** All completed variants count, even if a different ending was selected for the PDF.
     * Deleting the sole source run also removes the associated trophy. */
    fun forResult(result: ResultRow,runs: List<QuestRun>): StoryProgress {
        val rewards=linkedSetOf<StoryReward>()
        val completed=linkedSetOf<String>()
        runs.filter { it.resultId==result.id && it.characterId==result.characterId && it.valid() }.forEach { run ->
            val quest=QuestEngine.definition(run.questId) ?: return@forEach
            reward(quest,run.path)?.let { trophy -> rewards+=trophy; completed+=quest.id }
        }
        // Canonical order, independent of DB order or backup import order.
        return StoryProgress(StoryReward.entries.filter { it in rewards }.toSet(),completed.toSet())
    }

    fun canStart(questId: String,progress: StoryProgress): Boolean =
        questId in QuestSeries.mainEpisodeIds || (questId==QuestSeries.secretId && progress.secretUnlocked)
}

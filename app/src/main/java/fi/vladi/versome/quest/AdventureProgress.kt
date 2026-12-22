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
    BLANK_BOOK(TextKey.REWARD_BOOK,TextKey.REWARD_BOOK_INFO),
    ALI_TAG(TextKey.REWARD_ALI_TAG,TextKey.REWARD_ALI_TAG_INFO),
    ALI_SOUVENIR(TextKey.REWARD_ALI_SOUVENIR,TextKey.REWARD_ALI_SOUVENIR_INFO),
    ALI_ATLAS(TextKey.REWARD_ALI_ATLAS,TextKey.REWARD_ALI_ATLAS_INFO),
    HER_WHISTLE(TextKey.REWARD_HER_WHISTLE,TextKey.REWARD_HER_WHISTLE_INFO),
    HER_PASS(TextKey.REWARD_HER_PASS,TextKey.REWARD_HER_PASS_INFO),
    HER_RIBBON(TextKey.REWARD_HER_RIBBON,TextKey.REWARD_HER_RIBBON_INFO),
    VIL_RULES(TextKey.REWARD_VIL_RULES,TextKey.REWARD_VIL_RULES_INFO),
    VIL_GADGET(TextKey.REWARD_VIL_GADGET,TextKey.REWARD_VIL_GADGET_INFO),
    VIL_MENU(TextKey.REWARD_VIL_MENU,TextKey.REWARD_VIL_MENU_INFO),
    ROB_ROSTER(TextKey.REWARD_ROB_ROSTER,TextKey.REWARD_ROB_ROSTER_INFO),
    ROB_TOAST(TextKey.REWARD_ROB_TOAST,TextKey.REWARD_ROB_TOAST_INFO),
    ROB_TIMER(TextKey.REWARD_ROB_TIMER,TextKey.REWARD_ROB_TIMER_INFO),
    MYT_LAMP(TextKey.REWARD_MYT_LAMP,TextKey.REWARD_MYT_LAMP_INFO),
    MYT_STONE(TextKey.REWARD_MYT_STONE,TextKey.REWARD_MYT_STONE_INFO),
    MYT_BLOOM(TextKey.REWARD_MYT_BLOOM,TextKey.REWARD_MYT_BLOOM_INFO),
    FAN_TOLL(TextKey.REWARD_FAN_TOLL,TextKey.REWARD_FAN_TOLL_INFO),
    FAN_TALE(TextKey.REWARD_FAN_TALE,TextKey.REWARD_FAN_TALE_INFO),
    FAN_ROAD(TextKey.REWARD_FAN_ROAD,TextKey.REWARD_FAN_ROAD_INFO),
    WIZ_CHALK(TextKey.REWARD_WIZ_CHALK,TextKey.REWARD_WIZ_CHALK_INFO),
    WIZ_HAT(TextKey.REWARD_WIZ_HAT,TextKey.REWARD_WIZ_HAT_INFO),
    WIZ_RIDDLE(TextKey.REWARD_WIZ_RIDDLE,TextKey.REWARD_WIZ_RIDDLE_INFO),
    TRA_TICKET(TextKey.REWARD_TRA_TICKET,TextKey.REWARD_TRA_TICKET_INFO),
    TRA_TOKEN(TextKey.REWARD_TRA_TOKEN,TextKey.REWARD_TRA_TOKEN_INFO),
    TRA_ADDRESS(TextKey.REWARD_TRA_ADDRESS,TextKey.REWARD_TRA_ADDRESS_INFO),
    RETURN_STAMP(TextKey.REWARD_RETURN_STAMP,TextKey.REWARD_RETURN_STAMP_INFO),
    SHARED_MAILBOX(TextKey.REWARD_SHARED_MAILBOX,TextKey.REWARD_SHARED_MAILBOX_INFO),
    FOLDED_ROUTE(TextKey.REWARD_FOLDED_ROUTE,TextKey.REWARD_FOLDED_ROUTE_INFO),
    MONDAY_TOKEN(TextKey.REWARD_MONDAY_TOKEN,TextKey.REWARD_MONDAY_TOKEN_INFO),
    TEA_CALENDAR(TextKey.REWARD_TEA_CALENDAR,TextKey.REWARD_TEA_CALENDAR_INFO),
    EXTRA_DAY_MAP(TextKey.REWARD_EXTRA_DAY_MAP,TextKey.REWARD_EXTRA_DAY_MAP_INFO),
    CHOICE_TICKET(TextKey.REWARD_CHOICE_TICKET,TextKey.REWARD_CHOICE_TICKET_INFO),
    FRIENDSHIP_CLOCK(TextKey.REWARD_FRIENDSHIP_CLOCK,TextKey.REWARD_FRIENDSHIP_CLOCK_INFO),
    IMPOSSIBLE_PASSPORT(TextKey.REWARD_IMPOSSIBLE_PASSPORT,TextKey.REWARD_IMPOSSIBLE_PASSPORT_INFO)
}

data class StoryProgress(val rewards: Set<StoryReward>, val completedEpisodes: Set<String>,val possibleEndingCount: Int = 24) {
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
        if(node.choices.isEmpty()) byEnding[quest.id]?.get(node.id) ?: WorldAdventures.reward(quest.id,node.id) ?: CampaignAdventures.reward(quest.id,node.id) else null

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
        runs.filter { it.belongsTo(result) }.forEach { run ->
            val quest=QuestEngine.definition(run.questId) ?: return@forEach
            reward(quest,run.path)?.let { trophy -> rewards+=trophy; completed+=quest.id }
        }
        // Canonical order, independent of DB order or backup import order.
        return StoryProgress(StoryReward.entries.filter { it in rewards }.toSet(),completed.toSet(),
            byEnding.values.sumOf { it.size }+WorldAdventures.rewardsForWorld(result.universeId).size+CampaignAdventures.rewardCount)
    }

    fun canStart(questId: String,progress: StoryProgress,worldId: String? = null): Boolean =
        questId in QuestSeries.mainEpisodeIds || (questId==QuestSeries.secretId && progress.secretUnlocked) ||
            (worldId!=null && WorldAdventures.forWorld(worldId)?.id==questId) || CampaignAdventures.canStart(questId,progress)
}

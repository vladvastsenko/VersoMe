package fi.vladi.versome.quest

import fi.vladi.versome.i18n.TextKey

/** Standalone stories bound to their actual world. The reusable graph has two normal
 * endings and an optional extra scene unlocked via an earned artefact or companion.
 * Decision IDs and rewards are part of the persisted story contract. */
object WorldAdventures {
    private data class Pack(val quest: QuestDefinition,val endings: Map<String,StoryReward>)
    private fun pack(world:String, slug:String, texts:Map<String,TextKey>, required:StoryReward,
                     normal:StoryReward, shared:StoryReward, secret:StoryReward):Pack {
        fun k(s:String)=texts.getValue(s)
        fun c(id:String,text:TextKey,next:String,gate:StoryReward?=null)=QuestChoice(id,text,next,gate)
        fun n(id:String,text:String,shot:Shot,alt:Boolean,vararg choices:QuestChoice)=QuestNode(id,k(text),shot,alt,choices.toList())
        val quest=QuestDefinition("world-$slug-v1",k("TITLE"),k("INTRO"),listOf(
            n("start","START",Shot.ESTABLISHING,false,
                c("a",k("A"),"scene-a"),c("b",k("B"),"scene-b")),
            n("scene-a","SCENE_A",Shot.CLOSE_UP,true,
                c("investigate",k("INVESTIGATE"),"cross"),c("ask",k("ASK"),"help")),
            n("scene-b","SCENE_B",Shot.EXPLORATION,true,
                c("investigate",k("INVESTIGATE"),"cross"),c("ask",k("ASK"),"help")),
            n("cross","CROSS",Shot.CLOSE_UP,false,
                c("solve",k("SOLVE"),"end-solve"),c("share",k("SHARE"),"end-share"),
                c("use-reward",k("USE"),"artifact",required)),
            n("help","HELP",Shot.EXPLORATION,false,
                c("solve",k("SOLVE"),"end-solve"),c("share",k("SHARE"),"end-share")),
            n("artifact","ARTIFACT",Shot.EXPLORATION,true,
                c("keep",k("KEEP"),"end-artifact"),c("share-discovery",k("DISCOVER"),"end-share")),
            n("end-solve","END_SOLVE",Shot.ESTABLISHING,true),
            n("end-share","END_SHARE",Shot.EXPLORATION,true),
            n("end-artifact","END_ARTIFACT",Shot.CLOSE_UP,true)
        ),worldId=world,maxDecisions=4)
        return Pack(quest,mapOf("end-solve" to normal,"end-share" to shared,"end-artifact" to secret))
    }
    private val packs = listOf(
        pack("aliens","weightless-luggage",mapOf(
            "TITLE" to TextKey.W_ALI_TITLE,
            "INTRO" to TextKey.W_ALI_INTRO,
            "START" to TextKey.W_ALI_START,
            "A" to TextKey.W_ALI_A,
            "B" to TextKey.W_ALI_B,
            "SCENE_A" to TextKey.W_ALI_SCENE_A,
            "SCENE_B" to TextKey.W_ALI_SCENE_B,
            "INVESTIGATE" to TextKey.W_ALI_INVESTIGATE,
            "ASK" to TextKey.W_ALI_ASK,
            "CROSS" to TextKey.W_ALI_CROSS,
            "HELP" to TextKey.W_ALI_HELP,
            "SOLVE" to TextKey.W_ALI_SOLVE,
            "SHARE" to TextKey.W_ALI_SHARE,
            "USE" to TextKey.W_ALI_USE,
            "ARTIFACT" to TextKey.W_ALI_ARTIFACT,
            "KEEP" to TextKey.W_ALI_KEEP,
            "DISCOVER" to TextKey.W_ALI_DISCOVER,
            "END_SOLVE" to TextKey.W_ALI_END_SOLVE,
            "END_SHARE" to TextKey.W_ALI_END_SHARE,
            "END_ARTIFACT" to TextKey.W_ALI_END_ARTIFACT
        ),StoryReward.STAR_LANTERN,StoryReward.ALI_TAG,StoryReward.ALI_SOUVENIR,StoryReward.ALI_ATLAS),
        pack("heroes","day-off-rescue",mapOf(
            "TITLE" to TextKey.W_HER_TITLE,
            "INTRO" to TextKey.W_HER_INTRO,
            "START" to TextKey.W_HER_START,
            "A" to TextKey.W_HER_A,
            "B" to TextKey.W_HER_B,
            "SCENE_A" to TextKey.W_HER_SCENE_A,
            "SCENE_B" to TextKey.W_HER_SCENE_B,
            "INVESTIGATE" to TextKey.W_HER_INVESTIGATE,
            "ASK" to TextKey.W_HER_ASK,
            "CROSS" to TextKey.W_HER_CROSS,
            "HELP" to TextKey.W_HER_HELP,
            "SOLVE" to TextKey.W_HER_SOLVE,
            "SHARE" to TextKey.W_HER_SHARE,
            "USE" to TextKey.W_HER_USE,
            "ARTIFACT" to TextKey.W_HER_ARTIFACT,
            "KEEP" to TextKey.W_HER_KEEP,
            "DISCOVER" to TextKey.W_HER_DISCOVER,
            "END_SOLVE" to TextKey.W_HER_END_SOLVE,
            "END_SHARE" to TextKey.W_HER_END_SHARE,
            "END_ARTIFACT" to TextKey.W_HER_END_ARTIFACT
        ),StoryReward.FESTIVAL_BADGE,StoryReward.HER_WHISTLE,StoryReward.HER_PASS,StoryReward.HER_RIBBON),
        pack("villains","villain-club",mapOf(
            "TITLE" to TextKey.W_VIL_TITLE,
            "INTRO" to TextKey.W_VIL_INTRO,
            "START" to TextKey.W_VIL_START,
            "A" to TextKey.W_VIL_A,
            "B" to TextKey.W_VIL_B,
            "SCENE_A" to TextKey.W_VIL_SCENE_A,
            "SCENE_B" to TextKey.W_VIL_SCENE_B,
            "INVESTIGATE" to TextKey.W_VIL_INVESTIGATE,
            "ASK" to TextKey.W_VIL_ASK,
            "CROSS" to TextKey.W_VIL_CROSS,
            "HELP" to TextKey.W_VIL_HELP,
            "SOLVE" to TextKey.W_VIL_SOLVE,
            "SHARE" to TextKey.W_VIL_SHARE,
            "USE" to TextKey.W_VIL_USE,
            "ARTIFACT" to TextKey.W_VIL_ARTIFACT,
            "KEEP" to TextKey.W_VIL_KEEP,
            "DISCOVER" to TextKey.W_VIL_DISCOVER,
            "END_SOLVE" to TextKey.W_VIL_END_SOLVE,
            "END_SHARE" to TextKey.W_VIL_END_SHARE,
            "END_ARTIFACT" to TextKey.W_VIL_END_ARTIFACT
        ),StoryReward.CAFE_KEY,StoryReward.VIL_RULES,StoryReward.VIL_GADGET,StoryReward.VIL_MENU),
        pack("robots","toaster-strike",mapOf(
            "TITLE" to TextKey.W_ROB_TITLE,
            "INTRO" to TextKey.W_ROB_INTRO,
            "START" to TextKey.W_ROB_START,
            "A" to TextKey.W_ROB_A,
            "B" to TextKey.W_ROB_B,
            "SCENE_A" to TextKey.W_ROB_SCENE_A,
            "SCENE_B" to TextKey.W_ROB_SCENE_B,
            "INVESTIGATE" to TextKey.W_ROB_INVESTIGATE,
            "ASK" to TextKey.W_ROB_ASK,
            "CROSS" to TextKey.W_ROB_CROSS,
            "HELP" to TextKey.W_ROB_HELP,
            "SOLVE" to TextKey.W_ROB_SOLVE,
            "SHARE" to TextKey.W_ROB_SHARE,
            "USE" to TextKey.W_ROB_USE,
            "ARTIFACT" to TextKey.W_ROB_ARTIFACT,
            "KEEP" to TextKey.W_ROB_KEEP,
            "DISCOVER" to TextKey.W_ROB_DISCOVER,
            "END_SOLVE" to TextKey.W_ROB_END_SOLVE,
            "END_SHARE" to TextKey.W_ROB_END_SHARE,
            "END_ARTIFACT" to TextKey.W_ROB_END_ARTIFACT
        ),StoryReward.CLOCK_BUTTON,StoryReward.ROB_ROSTER,StoryReward.ROB_TOAST,StoryReward.ROB_TIMER),
        pack("mythics","forgotten-constellations",mapOf(
            "TITLE" to TextKey.W_MYT_TITLE,
            "INTRO" to TextKey.W_MYT_INTRO,
            "START" to TextKey.W_MYT_START,
            "A" to TextKey.W_MYT_A,
            "B" to TextKey.W_MYT_B,
            "SCENE_A" to TextKey.W_MYT_SCENE_A,
            "SCENE_B" to TextKey.W_MYT_SCENE_B,
            "INVESTIGATE" to TextKey.W_MYT_INVESTIGATE,
            "ASK" to TextKey.W_MYT_ASK,
            "CROSS" to TextKey.W_MYT_CROSS,
            "HELP" to TextKey.W_MYT_HELP,
            "SOLVE" to TextKey.W_MYT_SOLVE,
            "SHARE" to TextKey.W_MYT_SHARE,
            "USE" to TextKey.W_MYT_USE,
            "ARTIFACT" to TextKey.W_MYT_ARTIFACT,
            "KEEP" to TextKey.W_MYT_KEEP,
            "DISCOVER" to TextKey.W_MYT_DISCOVER,
            "END_SOLVE" to TextKey.W_MYT_END_SOLVE,
            "END_SHARE" to TextKey.W_MYT_END_SHARE,
            "END_ARTIFACT" to TextKey.W_MYT_END_ARTIFACT
        ),StoryReward.SKY_SEED,StoryReward.MYT_LAMP,StoryReward.MYT_STONE,StoryReward.MYT_BLOOM),
        pack("fantasy","story-bridge",mapOf(
            "TITLE" to TextKey.W_FAN_TITLE,
            "INTRO" to TextKey.W_FAN_INTRO,
            "START" to TextKey.W_FAN_START,
            "A" to TextKey.W_FAN_A,
            "B" to TextKey.W_FAN_B,
            "SCENE_A" to TextKey.W_FAN_SCENE_A,
            "SCENE_B" to TextKey.W_FAN_SCENE_B,
            "INVESTIGATE" to TextKey.W_FAN_INVESTIGATE,
            "ASK" to TextKey.W_FAN_ASK,
            "CROSS" to TextKey.W_FAN_CROSS,
            "HELP" to TextKey.W_FAN_HELP,
            "SOLVE" to TextKey.W_FAN_SOLVE,
            "SHARE" to TextKey.W_FAN_SHARE,
            "USE" to TextKey.W_FAN_USE,
            "ARTIFACT" to TextKey.W_FAN_ARTIFACT,
            "KEEP" to TextKey.W_FAN_KEEP,
            "DISCOVER" to TextKey.W_FAN_DISCOVER,
            "END_SOLVE" to TextKey.W_FAN_END_SOLVE,
            "END_SHARE" to TextKey.W_FAN_END_SHARE,
            "END_ARTIFACT" to TextKey.W_FAN_END_ARTIFACT
        ),StoryReward.ROUTE_POSTCARD,StoryReward.FAN_TOLL,StoryReward.FAN_TALE,StoryReward.FAN_ROAD),
        pack("wizards","unruly-magic",mapOf(
            "TITLE" to TextKey.W_WIZ_TITLE,
            "INTRO" to TextKey.W_WIZ_INTRO,
            "START" to TextKey.W_WIZ_START,
            "A" to TextKey.W_WIZ_A,
            "B" to TextKey.W_WIZ_B,
            "SCENE_A" to TextKey.W_WIZ_SCENE_A,
            "SCENE_B" to TextKey.W_WIZ_SCENE_B,
            "INVESTIGATE" to TextKey.W_WIZ_INVESTIGATE,
            "ASK" to TextKey.W_WIZ_ASK,
            "CROSS" to TextKey.W_WIZ_CROSS,
            "HELP" to TextKey.W_WIZ_HELP,
            "SOLVE" to TextKey.W_WIZ_SOLVE,
            "SHARE" to TextKey.W_WIZ_SHARE,
            "USE" to TextKey.W_WIZ_USE,
            "ARTIFACT" to TextKey.W_WIZ_ARTIFACT,
            "KEEP" to TextKey.W_WIZ_KEEP,
            "DISCOVER" to TextKey.W_WIZ_DISCOVER,
            "END_SOLVE" to TextKey.W_WIZ_END_SOLVE,
            "END_SHARE" to TextKey.W_WIZ_END_SHARE,
            "END_ARTIFACT" to TextKey.W_WIZ_END_ARTIFACT
        ),StoryReward.QUESTION_COMPASS,StoryReward.WIZ_CHALK,StoryReward.WIZ_HAT,StoryReward.WIZ_RIDDLE),
        pack("travelers","last-station",mapOf(
            "TITLE" to TextKey.W_TRA_TITLE,
            "INTRO" to TextKey.W_TRA_INTRO,
            "START" to TextKey.W_TRA_START,
            "A" to TextKey.W_TRA_A,
            "B" to TextKey.W_TRA_B,
            "SCENE_A" to TextKey.W_TRA_SCENE_A,
            "SCENE_B" to TextKey.W_TRA_SCENE_B,
            "INVESTIGATE" to TextKey.W_TRA_INVESTIGATE,
            "ASK" to TextKey.W_TRA_ASK,
            "CROSS" to TextKey.W_TRA_CROSS,
            "HELP" to TextKey.W_TRA_HELP,
            "SOLVE" to TextKey.W_TRA_SOLVE,
            "SHARE" to TextKey.W_TRA_SHARE,
            "USE" to TextKey.W_TRA_USE,
            "ARTIFACT" to TextKey.W_TRA_ARTIFACT,
            "KEEP" to TextKey.W_TRA_KEEP,
            "DISCOVER" to TextKey.W_TRA_DISCOVER,
            "END_SOLVE" to TextKey.W_TRA_END_SOLVE,
            "END_SHARE" to TextKey.W_TRA_END_SHARE,
            "END_ARTIFACT" to TextKey.W_TRA_END_ARTIFACT
        ),StoryReward.PIKO,StoryReward.TRA_TICKET,StoryReward.TRA_TOKEN,StoryReward.TRA_ADDRESS)
    )
    val quests = packs.map { it.quest }
    fun forWorld(world:String) = quests.singleOrNull { it.worldId==world }
    fun reward(questId:String,nodeId:String):StoryReward? =
        packs.firstOrNull { it.quest.id==questId }?.endings?.get(nodeId)
    fun rewardsForWorld(world:String):Set<StoryReward> =
        packs.firstOrNull { it.quest.worldId==world }?.endings?.values?.toSet().orEmpty()
    fun requiredReward(quest:QuestDefinition):StoryReward? =
        quest.nodes.flatMap{it.choices}.firstNotNullOfOrNull{it.requiredReward}
}

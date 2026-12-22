package fi.vladi.versome.quest

import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.i18n.TextKey

/** A separate, replayable connected story. Original Between Worlds chapter IDs,
 * archive paths and daily schedules are deliberately unchanged. */
object CampaignAdventures {
    const val FIRST="tomorrow-mail-v1"
    const val SECOND="lost-mondays-v1"
    const val THIRD="unmade-plans-v1"
    private const val PORTAL="misaddressed-portal-v1"

    private data class Pack(val quest:QuestDefinition,val prerequisite:String,val rewards:Map<String,StoryReward>)
    private fun pack(id:String,prerequisite:String,t:Map<String,TextKey>,
                     gateA:StoryReward,gateB:StoryReward,normal:StoryReward,shared:StoryReward,secret:StoryReward,
                     locations:List<String>):Pack {
        fun k(name:String)=t.getValue(name)
        fun c(id:String,text:String,next:String,gate:StoryReward?=null)=QuestChoice(id,k(text),next,gate)
        fun n(id:String,text:String,shot:Shot,location:Int,vararg choices:QuestChoice)=
            QuestNode(id,k(text),shot,false,choices.toList(),locations[location])
        val quest=QuestDefinition(id,k("TITLE"),k("INTRO"),listOf(
            n("start","START",Shot.ESTABLISHING,0,c("a","A","scene-a"),c("b","B","scene-b")),
            n("scene-a","SCENE_A",Shot.CLOSE_UP,1,c("inspect","INSPECT","cross"),c("ask","ASK","help")),
            n("scene-b","SCENE_B",Shot.EXPLORATION,2,c("inspect","INSPECT","cross"),c("ask","ASK","help")),
            n("cross","CROSS",Shot.CLOSE_UP,1,c("solve","SOLVE","end-solve"),c("share","SHARE","end-share"),c("use-a","USE_A","bonus-a",gateA)),
            n("help","HELP",Shot.EXPLORATION,2,c("solve","SOLVE","end-solve"),c("share","SHARE","end-share"),c("use-b","USE_B","bonus-b",gateB)),
            n("bonus-a","BONUS_A",Shot.EXPLORATION,3,c("keep","KEEP","end-secret"),c("share-discovery","DISCOVER","end-share")),
            n("bonus-b","BONUS_B",Shot.CLOSE_UP,3,c("keep","KEEP","end-secret"),c("share-discovery","DISCOVER","end-share")),
            n("end-solve","END_SOLVE",Shot.ESTABLISHING,0),
            n("end-share","END_SHARE",Shot.EXPLORATION,2),
            n("end-secret","END_SECRET",Shot.CLOSE_UP,3)
        ),maxDecisions=4)
        return Pack(quest,prerequisite,mapOf("end-solve" to normal,"end-share" to shared,"end-secret" to secret))
    }
    private val packs=listOf(
        pack(FIRST,PORTAL,mapOf(
            "TITLE" to TextKey.CM_TITLE,
            "INTRO" to TextKey.CM_INTRO,
            "START" to TextKey.CM_START,
            "A" to TextKey.CM_A,
            "B" to TextKey.CM_B,
            "SCENE_A" to TextKey.CM_SCENE_A,
            "SCENE_B" to TextKey.CM_SCENE_B,
            "INSPECT" to TextKey.CM_INSPECT,
            "ASK" to TextKey.CM_ASK,
            "CROSS" to TextKey.CM_CROSS,
            "HELP" to TextKey.CM_HELP,
            "SOLVE" to TextKey.CM_SOLVE,
            "SHARE" to TextKey.CM_SHARE,
            "USE_A" to TextKey.CM_USE_A,
            "USE_B" to TextKey.CM_USE_B,
            "BONUS_A" to TextKey.CM_BONUS_A,
            "BONUS_B" to TextKey.CM_BONUS_B,
            "KEEP" to TextKey.CM_KEEP,
            "DISCOVER" to TextKey.CM_DISCOVER,
            "END_SOLVE" to TextKey.CM_END_SOLVE,
            "END_SHARE" to TextKey.CM_END_SHARE,
            "END_SECRET" to TextKey.CM_END_SECRET
        ),StoryReward.PIKO,StoryReward.CAFE_KEY,StoryReward.RETURN_STAMP,StoryReward.SHARED_MAILBOX,StoryReward.FOLDED_ROUTE,listOf("travelers-port","robots-station","heroes-lounge","wizards-library")),
        pack(SECOND,FIRST,mapOf(
            "TITLE" to TextKey.CT_TITLE,
            "INTRO" to TextKey.CT_INTRO,
            "START" to TextKey.CT_START,
            "A" to TextKey.CT_A,
            "B" to TextKey.CT_B,
            "SCENE_A" to TextKey.CT_SCENE_A,
            "SCENE_B" to TextKey.CT_SCENE_B,
            "INSPECT" to TextKey.CT_INSPECT,
            "ASK" to TextKey.CT_ASK,
            "CROSS" to TextKey.CT_CROSS,
            "HELP" to TextKey.CT_HELP,
            "SOLVE" to TextKey.CT_SOLVE,
            "SHARE" to TextKey.CT_SHARE,
            "USE_A" to TextKey.CT_USE_A,
            "USE_B" to TextKey.CT_USE_B,
            "BONUS_A" to TextKey.CT_BONUS_A,
            "BONUS_B" to TextKey.CT_BONUS_B,
            "KEEP" to TextKey.CT_KEEP,
            "DISCOVER" to TextKey.CT_DISCOVER,
            "END_SOLVE" to TextKey.CT_END_SOLVE,
            "END_SHARE" to TextKey.CT_END_SHARE,
            "END_SECRET" to TextKey.CT_END_SECRET
        ),StoryReward.RETURN_STAMP,StoryReward.FOLDED_ROUTE,StoryReward.MONDAY_TOKEN,StoryReward.TEA_CALENDAR,StoryReward.EXTRA_DAY_MAP,listOf("robots-station","wizards-library","heroes-lounge","mythics-lake")),
        pack(THIRD,SECOND,mapOf(
            "TITLE" to TextKey.CP_TITLE,
            "INTRO" to TextKey.CP_INTRO,
            "START" to TextKey.CP_START,
            "A" to TextKey.CP_A,
            "B" to TextKey.CP_B,
            "SCENE_A" to TextKey.CP_SCENE_A,
            "SCENE_B" to TextKey.CP_SCENE_B,
            "INSPECT" to TextKey.CP_INSPECT,
            "ASK" to TextKey.CP_ASK,
            "CROSS" to TextKey.CP_CROSS,
            "HELP" to TextKey.CP_HELP,
            "SOLVE" to TextKey.CP_SOLVE,
            "SHARE" to TextKey.CP_SHARE,
            "USE_A" to TextKey.CP_USE_A,
            "USE_B" to TextKey.CP_USE_B,
            "BONUS_A" to TextKey.CP_BONUS_A,
            "BONUS_B" to TextKey.CP_BONUS_B,
            "KEEP" to TextKey.CP_KEEP,
            "DISCOVER" to TextKey.CP_DISCOVER,
            "END_SOLVE" to TextKey.CP_END_SOLVE,
            "END_SHARE" to TextKey.CP_END_SHARE,
            "END_SECRET" to TextKey.CP_END_SECRET
        ),StoryReward.MONDAY_TOKEN,StoryReward.EXTRA_DAY_MAP,StoryReward.CHOICE_TICKET,StoryReward.FRIENDSHIP_CLOCK,StoryReward.IMPOSSIBLE_PASSPORT,listOf("travelers-port","aliens-canyon","fantasy-garden","mythics-lake"))
    )
    val quests=packs.map{it.quest}
    val ids=quests.map{it.id}
    val rewardCount=packs.sumOf{it.rewards.size}
    fun contains(id:String)=id in ids
    fun prerequisite(questId:String)=packs.firstOrNull{it.quest.id==questId}?.prerequisite
    fun canStart(questId:String,progress:StoryProgress):Boolean =
        prerequisite(questId)?.let{it in progress.completedEpisodes}==true
    fun reward(questId:String,nodeId:String):StoryReward? =
        packs.firstOrNull{it.quest.id==questId}?.rewards?.get(nodeId)
    fun gates(quest:QuestDefinition):List<StoryReward> =
        quest.nodes.flatMap{it.choices}.mapNotNull{it.requiredReward}.distinct()
    fun latest(result:ResultRow,runs:List<QuestRun>,quest:QuestDefinition,complete:Boolean):QuestRun? =
        runs.filter{it.questId==quest.id && it.belongsTo(result) && QuestEngine.complete(quest,it.path)==complete}
            .maxWithOrNull(compareBy<QuestRun>{it.createdAt}.thenBy{it.id})
}

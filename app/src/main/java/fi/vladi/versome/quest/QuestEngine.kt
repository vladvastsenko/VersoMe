package fi.vladi.versome.quest

import fi.vladi.versome.i18n.TextKey

/** Scene descriptors refer to existing themed art, not pre-rendered comic panels. */
enum class Shot { ESTABLISHING, EXPLORATION, CLOSE_UP }
data class QuestChoice(val id: String, val text: TextKey, val next: String, val requiredReward: StoryReward? = null)
data class QuestNode(val id: String, val narration: TextKey, val shot: Shot, val alternate: Boolean,
                     val choices: List<QuestChoice> = emptyList(),val sceneSetting:String? = null)
data class QuestDefinition(val id: String, val title: TextKey, val intro: TextKey, val nodes: List<QuestNode>,
                           val worldId: String? = null, val maxDecisions: Int = 3) {
    fun supportsWorld(world: String) = worldId==null || worldId==world
    fun node(id: String) = nodes.firstOrNull { it.id == id } ?: error("Unknown quest node")
}
data class QuestPanel(val node: QuestNode, val action: QuestChoice? = null)

object QuestEngine {
    private fun c(id: String, text: TextKey, next: String) = QuestChoice(id,text,next)
    private fun n(id: String, text: TextKey, shot: Shot, alt: Boolean, vararg choices: QuestChoice) =
        QuestNode(id,text,shot,alt,choices.toList())
    private val sharedQuests = listOf(
        QuestDefinition("misaddressed-portal-v1",TextKey.QUEST_PORTAL_TITLE,TextKey.QUEST_PORTAL_INTRO,listOf(
            n("start",TextKey.QP_START,Shot.ESTABLISHING,false,
                c("inspect",TextKey.QP_INSPECT,"map"),c("enter",TextKey.QP_ENTER,"courier")),
            n("map",TextKey.QP_MAP,Shot.CLOSE_UP,true,
                c("decode",TextKey.QP_DECODE,"switch"),c("ask",TextKey.QP_ASK,"parcel")),
            n("courier",TextKey.QP_COURIER,Shot.EXPLORATION,true,
                c("follow",TextKey.QP_FOLLOW,"parcel"),c("trace",TextKey.QP_TRACE,"switch")),
            n("switch",TextKey.QP_SWITCH,Shot.CLOSE_UP,false,
                c("repair",TextKey.QP_REPAIR,"end-guide"),c("broadcast",TextKey.QP_BROADCAST,"end-party")),
            n("parcel",TextKey.QP_PARCEL,Shot.EXPLORATION,false,
                c("deliver",TextKey.QP_DELIVER,"end-guide"),c("unpack",TextKey.QP_UNPACK,"end-cafe")),
            n("end-guide",TextKey.QP_END_GUIDE,Shot.ESTABLISHING,true),
            n("end-party",TextKey.QP_END_PARTY,Shot.CLOSE_UP,true),
            n("end-cafe",TextKey.QP_END_CAFE,Shot.EXPLORATION,true)
        )),
        QuestDefinition("missing-star-v1",TextKey.QUEST_STAR_TITLE,TextKey.QUEST_STAR_INTRO,listOf(
            n("start",TextKey.QS_START,Shot.ESTABLISHING,false,
                c("search",TextKey.QS_SEARCH,"trail"),c("listen",TextKey.QS_LISTEN,"song")),
            n("trail",TextKey.QS_TRAIL,Shot.EXPLORATION,true,
                c("collect",TextKey.QS_COLLECT,"box"),c("project",TextKey.QS_PROJECT,"stage")),
            n("song",TextKey.QS_SONG,Shot.CLOSE_UP,true,
                c("hum",TextKey.QS_HUM,"stage"),c("signal",TextKey.QS_SIGNAL,"box")),
            n("box",TextKey.QS_BOX,Shot.CLOSE_UP,false,
                c("free",TextKey.QS_FREE,"end-sky"),c("offer",TextKey.QS_OFFER,"end-lantern")),
            n("stage",TextKey.QS_STAGE,Shot.EXPLORATION,false,
                c("concert",TextKey.QS_CONCERT,"end-show"),c("rest",TextKey.QS_REST,"end-sky")),
            n("end-sky",TextKey.QS_END_SKY,Shot.ESTABLISHING,true),
            n("end-lantern",TextKey.QS_END_LANTERN,Shot.CLOSE_UP,true),
            n("end-show",TextKey.QS_END_SHOW,Shot.EXPLORATION,true)
        )),
        QuestDefinition("map-of-tomorrow-v1",TextKey.QUEST_MAP_TITLE,TextKey.QUEST_MAP_INTRO,listOf(
            n("start",TextKey.QM_START,Shot.ESTABLISHING,false,
                c("unfold",TextKey.QM_UNFOLD,"compass"),c("deliver",TextKey.QM_DELIVER,"post")),
            n("compass",TextKey.QM_COMPASS,Shot.CLOSE_UP,true,
                c("align",TextKey.QM_ALIGN,"crossroads"),c("ask",TextKey.QM_ASK,"festival")),
            n("post",TextKey.QM_POST,Shot.EXPLORATION,true,
                c("follow",TextKey.QM_FOLLOW,"festival"),c("chart",TextKey.QM_CHART,"crossroads")),
            n("crossroads",TextKey.QM_CROSSROADS,Shot.EXPLORATION,false,
                c("connect",TextKey.QM_CONNECT,"end-bridge"),c("surprise",TextKey.QM_SURPRISE,"end-surprise")),
            n("festival",TextKey.QM_FESTIVAL,Shot.CLOSE_UP,false,
                c("share",TextKey.QM_SHARE,"end-friends"),c("guide",TextKey.QM_GUIDE,"end-bridge")),
            n("end-bridge",TextKey.QM_END_BRIDGE,Shot.ESTABLISHING,true),
            n("end-surprise",TextKey.QM_END_SURPRISE,Shot.EXPLORATION,true),
            n("end-friends",TextKey.QM_END_FRIENDS,Shot.CLOSE_UP,true)
        )),
        QuestDefinition("borrowed-minutes-v1",TextKey.QUEST_MINUTES_TITLE,TextKey.QUEST_MINUTES_INTRO,listOf(
            n("start",TextKey.QT_START,Shot.ESTABLISHING,false,
                c("bell",TextKey.QT_BELL,"counter"),c("clock",TextKey.QT_CLOCK,"workshop")),
            n("counter",TextKey.QT_COUNTER,Shot.EXPLORATION,true,
                c("sort",TextKey.QT_SORT,"queue"),c("trade",TextKey.QT_TRADE,"vault")),
            n("workshop",TextKey.QT_WORKSHOP,Shot.CLOSE_UP,true,
                c("adjust",TextKey.QT_ADJUST,"vault"),c("talk",TextKey.QT_TALK,"queue")),
            n("queue",TextKey.QT_QUEUE,Shot.EXPLORATION,false,
                c("gift",TextKey.QT_GIFT,"end-tea"),c("balance",TextKey.QT_BALANCE,"end-clock")),
            n("vault",TextKey.QT_VAULT,Shot.CLOSE_UP,false,
                c("return",TextKey.QT_RETURN,"end-clock"),c("invent",TextKey.QT_INVENT,"end-minute")),
            n("end-tea",TextKey.QT_END_TEA,Shot.EXPLORATION,true),
            n("end-clock",TextKey.QT_END_CLOCK,Shot.ESTABLISHING,true),
            n("end-minute",TextKey.QT_END_MINUTE,Shot.CLOSE_UP,true)
        )),
        QuestDefinition("secret-hour-v1",TextKey.QUEST_HOUR_TITLE,TextKey.QUEST_HOUR_INTRO,listOf(
            n("start",TextKey.QH_START,Shot.ESTABLISHING,true,
                c("piko",TextKey.QH_PIKO,"shelf"),c("lantern",TextKey.QH_LANTERN,"mirror")),
            n("shelf",TextKey.QH_SHELF,Shot.EXPLORATION,false,
                c("listen",TextKey.QH_LISTEN,"door"),c("read",TextKey.QH_READ,"desk")),
            n("mirror",TextKey.QH_MIRROR,Shot.CLOSE_UP,false,
                c("reflect",TextKey.QH_REFLECT,"desk"),c("light",TextKey.QH_LIGHT,"door")),
            n("door",TextKey.QH_DOOR,Shot.EXPLORATION,true,
                c("open",TextKey.QH_OPEN,"end-library"),c("leave",TextKey.QH_LEAVE,"end-letter")),
            n("desk",TextKey.QH_DESK,Shot.CLOSE_UP,true,
                c("write",TextKey.QH_WRITE,"end-story"),c("stamp",TextKey.QH_STAMP,"end-letter")),
            n("end-library",TextKey.QH_END_LIBRARY,Shot.ESTABLISHING,false),
            n("end-letter",TextKey.QH_END_LETTER,Shot.CLOSE_UP,false),
            n("end-story",TextKey.QH_END_STORY,Shot.EXPLORATION,false)
        ))
    )
    val quests: List<QuestDefinition> get() = sharedQuests + WorldAdventures.quests + CampaignAdventures.quests
    fun definition(id: String) = sharedQuests.firstOrNull { it.id == id } ?: WorldAdventures.quests.firstOrNull { it.id == id } ?: CampaignAdventures.quests.firstOrNull { it.id==id }
    /** The path is persisted as stable choice identifiers. Presentation language, appearance
     * and random numbers never enter the branching logic. */
    fun trace(quest: QuestDefinition, path: String): List<QuestPanel> {
        require(path.length <= 120)
        val choices = if(path.isEmpty()) emptyList() else path.split(',')
        require(choices.size <= quest.maxDecisions && choices.all { it.isNotBlank() })
        var node = quest.node("start")
        val panels = mutableListOf<QuestPanel>()
        for(id in choices) {
            val selected = node.choices.firstOrNull { it.id == id } ?: throw IllegalArgumentException("Invalid quest choice")
            panels += QuestPanel(node,selected)
            node = quest.node(selected.next)
        }
        panels += QuestPanel(node)
        return panels
    }
    fun complete(quest: QuestDefinition, path: String) = trace(quest,path).last().node.choices.isEmpty()
    fun advance(quest: QuestDefinition, path: String, choiceId: String): String {
        require(trace(quest,path).last().node.choices.any { it.id == choiceId })
        return if(path.isEmpty()) choiceId else "$path,$choiceId"
    }
    fun available(choice: QuestChoice, rewards: Set<StoryReward>) =
        choice.requiredReward==null || choice.requiredReward in rewards

    fun advanceWithRewards(quest: QuestDefinition,path: String,choiceId: String,rewards: Set<StoryReward>): String {
        val choice=trace(quest,path).last().node.choices.firstOrNull { it.id==choiceId }
            ?: throw IllegalArgumentException("Invalid adventure choice")
        require(available(choice,rewards)) { "Required story reward not found" }
        return advance(quest,path,choiceId)
    }

    fun validForWorld(questId: String,path: String,worldId: String) =
        definition(questId)?.supportsWorld(worldId)==true && valid(questId,path)

    fun valid(questId: String, path: String) = definition(questId)?.let {
        runCatching { trace(it,path); true }.getOrDefault(false)
    } ?: false

    fun sceneSetting(world:String,node:QuestNode):String = node.sceneSetting ?: setting(world,node.alternate)

    /** Assets already bundled in 0.5.3. No new art or runtime AI is needed. */
    fun setting(world: String, alternate: Boolean): String = if(!alternate) world else when(world) {
        "aliens" -> "aliens-canyon"
        "robots" -> "robots-station"
        "wizards" -> "wizards-library"
        "heroes" -> "heroes-lounge"
        "villains" -> "villains-lair"
        "mythics" -> "mythics-lake"
        "fantasy" -> "fantasy-garden"
        "travelers" -> "travelers-port"
        else -> world
    }
}

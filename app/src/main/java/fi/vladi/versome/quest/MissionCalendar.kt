package fi.vladi.versome.quest

import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.game.Achievement
import fi.vladi.versome.i18n.TextKey
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class CompletionStamp(val time: Long,val day: Long)

enum class WeeklyGoal(val title:TextKey,val target:Int) {
    ADVENTURES(TextKey.MISSION_WEEK_ADVENTURES,3),
    ENDINGS(TextKey.MISSION_WEEK_ENDINGS,3),
    DAYS(TextKey.MISSION_WEEK_DAYS,3)
}

data class MissionSummary(val today:LocalDate,val dailyDone:Boolean,val weeklyGoal:WeeklyGoal,
    val weeklyCount:Int,val dailyStamps:Int,val weeklyStamps:Int,val adventureBadges:List<Achievement>,
    val calendarBadges:List<Achievement>) {
    val weeklyDone get() = weeklyCount>=weeklyGoal.target
    val weekEnd get() = MissionCalendar.weekStart(today).plusDays(6)
    val allBadges get() = adventureBadges+calendarBadges
}

/** Device-local calendar. No server, streak penalties, purchases or random reward grants.
 * Period awards are derived from valid final choices, not launch times or UI taps.
 * The daily/weekly schedules are versioned implicitly by these fixed orders: do not
 * reorder them, or historical dates would acquire different missions after an update. */
object MissionCalendar {
    private val sharedDaily = listOf("misaddressed-portal-v1","missing-star-v1","map-of-tomorrow-v1","borrowed-minutes-v1")
    private val weeklyOrder = listOf(WeeklyGoal.ADVENTURES,WeeklyGoal.ENDINGS,WeeklyGoal.DAYS)
    private data class Completed(val result:ResultRow,val quest:QuestDefinition,val ending:String,
                                 val reward:StoryReward?,val usedReward:Boolean,val day:LocalDate?)

    fun finishStamp(createdAt:Long,now:Long,zone:ZoneId):CompletionStamp? {
        // If the device clock went backward during play, retain the story but don't
        // invent a completion date. A later fresh playthrough can earn calendar credit.
        if(createdAt !in 1..4_102_444_800_000L || now !in createdAt..4_102_444_800_000L) return null
        return CompletionStamp(now,Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toEpochDay())
    }

    fun dailyQuest(date:LocalDate,world:String):QuestDefinition {
        val slot=Math.floorMod(date.toEpochDay(),5L).toInt()
        return if(slot<sharedDaily.size) checkNotNull(QuestEngine.definition(sharedDaily[slot]))
        else WorldAdventures.forWorld(world) ?: checkNotNull(QuestEngine.definition(sharedDaily.first()))
    }

    fun weekStart(date:LocalDate):LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weeklyGoal(date:LocalDate):WeeklyGoal {
        val week=Math.floorDiv(weekStart(date).toEpochDay()-4,7L)
        return weeklyOrder[Math.floorMod(week,weeklyOrder.size.toLong()).toInt()]
    }

    private fun records(results:List<ResultRow>,runs:List<QuestRun>):List<Completed> {
        val byId=results.associateBy { it.id }
        return runs.distinctBy{it.id}.mapNotNull { run ->
            val owner=byId[run.resultId] ?: return@mapNotNull null
            if(!run.belongsTo(owner)) return@mapNotNull null
            val q=QuestEngine.definition(run.questId) ?: return@mapNotNull null
            val trace=QuestEngine.trace(q,run.path)
            val ending=trace.last().node
            if(ending.choices.isNotEmpty()) return@mapNotNull null
            Completed(owner,q,ending.id,AdventureProgress.rewardForNode(q,ending),
                trace.any { it.action?.requiredReward!=null },run.completionDay?.let(LocalDate::ofEpochDay))
        }
    }

    private fun weeklyCount(records:List<Completed>,goal:WeeklyGoal):Int = when(goal) {
        WeeklyGoal.ADVENTURES -> records.map { it.quest.id }.distinct().size
        WeeklyGoal.ENDINGS -> records.map { it.quest.id to it.ending }.distinct().size
        WeeklyGoal.DAYS -> records.map { it.day }.distinct().size
    }

    fun summary(today:LocalDate,results:List<ResultRow>,runs:List<QuestRun>):MissionSummary {
        val all=records(results,runs)
        // Restoring an archive created with a future device date must not count
        // that future date towards today's calendar or medals.
        val dated=all.filter { it.day!=null && !it.day.isAfter(today) }
        val earnedDays=dated.filter { dailyQuest(checkNotNull(it.day),it.result.universeId).id==it.quest.id }
            .map { checkNotNull(it.day) }.toSet()
        val byWeek=dated.groupBy { weekStart(checkNotNull(it.day)) }
        val earnedWeeks=byWeek.count { (week,entries) -> weeklyCount(entries,weeklyGoal(week))>=weeklyGoal(week).target }
        val goal=weeklyGoal(today)
        val count=weeklyCount(byWeek[weekStart(today)].orEmpty(),goal)
        fun badge(id:String,title:TextKey,detail:TextKey,unlocked:Boolean)=Achievement(id,title,detail,unlocked)
        val byResult=all.groupBy { it.result.id }
        val worlds=all.mapNotNull { it.quest.worldId }.toSet()
        val adventures=listOf(
            badge("story_first",TextKey.MEDAL_STORY_FIRST,TextKey.MEDAL_STORY_FIRST_INFO,all.isNotEmpty()),
            badge("story_five",TextKey.MEDAL_STORY_FIVE,TextKey.MEDAL_STORY_FIVE_INFO,all.map{it.quest.id}.distinct().size>=5),
            badge("story_series",TextKey.MEDAL_STORY_SERIES,TextKey.MEDAL_STORY_SERIES_INFO,byResult.values.any { list -> list.map{it.quest.id}.containsAll(QuestSeries.mainEpisodeIds) }),
            badge("story_secret",TextKey.MEDAL_STORY_SECRET,TextKey.MEDAL_STORY_SECRET_INFO,all.any{it.quest.id==QuestSeries.secretId}),
            badge("story_artifact",TextKey.MEDAL_STORY_ARTIFACT,TextKey.MEDAL_STORY_ARTIFACT_INFO,all.any{it.usedReward}),
            badge("story_three_worlds",TextKey.MEDAL_STORY_THREE_WORLDS,TextKey.MEDAL_STORY_THREE_WORLDS_INFO,worlds.size>=3),
            badge("story_all_worlds",TextKey.MEDAL_STORY_ALL_WORLDS,TextKey.MEDAL_STORY_ALL_WORLDS_INFO,worlds.size>=8),
            badge("story_tomorrow_files",TextKey.MEDAL_CAMPAIGN,TextKey.MEDAL_CAMPAIGN_INFO,byResult.values.any{list->list.map{it.quest.id}.containsAll(CampaignAdventures.ids)}),
            badge("story_trophies",TextKey.MEDAL_STORY_TROPHIES,TextKey.MEDAL_STORY_TROPHIES_INFO,byResult.values.any { list -> list.mapNotNull{it.reward}.distinct().size>=6 })
        )
        val calendar=listOf(
            badge("daily_first",TextKey.MEDAL_DAILY_FIRST,TextKey.MEDAL_DAILY_FIRST_INFO,earnedDays.isNotEmpty()),
            badge("daily_three",TextKey.MEDAL_DAILY_THREE,TextKey.MEDAL_DAILY_THREE_INFO,earnedDays.size>=3),
            badge("daily_seven",TextKey.MEDAL_DAILY_SEVEN,TextKey.MEDAL_DAILY_SEVEN_INFO,earnedDays.size>=7),
            badge("weekly_first",TextKey.MEDAL_WEEK_FIRST,TextKey.MEDAL_WEEK_FIRST_INFO,earnedWeeks>=1),
            badge("weekly_four",TextKey.MEDAL_WEEK_FOUR,TextKey.MEDAL_WEEK_FOUR_INFO,earnedWeeks>=4)
        )
        return MissionSummary(today,today in earnedDays,goal,count,earnedDays.size,earnedWeeks,adventures,calendar)
    }
}

package fi.vladi.versome.game

import fi.vladi.versome.data.*
import fi.vladi.versome.quest.*
import java.io.File
import java.time.*
import java.util.UUID
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class MissionCalendarTest {
    private val catalog by lazy {
        val path=listOf(File("src/main/assets/catalog.json"),File("app/src/main/assets/catalog.json")).first { it.isFile }
        Json.decodeFromString(Catalog.serializer(),path.readText())
    }
    private val start=LocalDate.of(2026,12,21)
    private fun result(world:String="aliens"):ResultRow {
        val u=catalog.universe(world)
        return ResultRow(UUID.randomUUID().toString(),u.id,u.characters.first().id,
            "10,20,30,40,50,60",1700000000000L,catalog.version)
    }
    private fun finishPath(q:QuestDefinition):String {
        var path=""
        while(!QuestEngine.complete(q,path)) {
            path=QuestEngine.advance(q,path,QuestEngine.trace(q,path).last().node.choices.first().id)
        }
        return path
    }
    private fun time(date:LocalDate)=date.atTime(12,0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private fun completed(r:ResultRow,q:QuestDefinition,date:LocalDate,path:String=finishPath(q)):QuestRun {
        val now=time(date)
        return QuestRun(UUID.randomUUID().toString(),r.id,r.characterId,q.id,path,now-86_400_000L,
            now,date.toEpochDay())
    }
    private fun daily(r:ResultRow,date:LocalDate)=completed(r,MissionCalendar.dailyQuest(date,r.universeId),date)
    private fun summary(today:LocalDate,r:ResultRow,runs:List<QuestRun>)=MissionCalendar.summary(today,listOf(r),runs)
    private fun weekFor(goal:WeeklyGoal)= (0L..6L).map{start.plusWeeks(it)}.first { MissionCalendar.weeklyGoal(it)==goal }

    @Test fun dailyRotationIncludesEachMainStoryAndOneSuitableWorldQuest() {
        for(u in catalog.universes) {
            val quests=(0L..4L).map { MissionCalendar.dailyQuest(start.plusDays(it),u.id) }
            assertEquals(5,quests.map{it.id}.distinct().size)
            assertEquals(QuestSeries.mainEpisodeIds.toSet(),quests.filter{it.worldId==null}.map{it.id}.toSet())
            assertEquals(WorldAdventures.forWorld(u.id),quests.single{it.worldId!=null})
            assertTrue(quests.all { it.supportsWorld(u.id) && it.id!=QuestSeries.secretId })
            assertEquals(quests.first(),MissionCalendar.dailyQuest(start.plusDays(5),u.id))
        }
    }

    @Test fun weeksStartOnMondayAndRotationWorksAcrossYearBoundaries() {
        val sunday=LocalDate.of(2027,1,3)
        assertEquals(LocalDate.of(2026,12,28),MissionCalendar.weekStart(sunday))
        val monday=sunday.plusDays(1)
        assertEquals(monday,MissionCalendar.weekStart(monday))
        val goals=(0L..2L).map{MissionCalendar.weeklyGoal(monday.plusWeeks(it))}
        assertEquals(WeeklyGoal.entries.toSet(),goals.toSet())
        assertEquals(goals.first(),MissionCalendar.weeklyGoal(monday.plusWeeks(3)))
        assertEquals(goals.first(),MissionCalendar.weeklyGoal(monday.plusDays(6)))
    }

    @Test fun completionDateUsesFinishZoneNotStartDateAndHandlesClockRollback() {
        val finish=Instant.parse("2026-12-22T22:30:00Z").toEpochMilli()
        val begun=finish-2*86_400_000L
        val finland=checkNotNull(MissionCalendar.finishStamp(begun,finish,ZoneId.of("Europe/Helsinki")))
        val us=checkNotNull(MissionCalendar.finishStamp(begun,finish,ZoneId.of("America/New_York")))
        assertEquals(LocalDate.of(2026,12,23).toEpochDay(),finland.day)
        assertEquals(LocalDate.of(2026,12,22).toEpochDay(),us.day)
        assertEquals(finish,finland.time)
        assertNull(MissionCalendar.finishStamp(begun,begun-1,ZoneOffset.UTC))
    }

    @Test fun dailyStampIsUniqueAcrossHeroesAndMissingDaysDoNotResetIt() {
        val r=result();val other=result("robots")
        val today=start.plusDays(10)
        val one=daily(r,today)
        val archived=daily(r,start)
        val another=daily(r,start.plusDays(4))
        val duplicate=one.copy(id=UUID.randomUUID().toString())
        val sameDayOther=daily(other,today)
        val future=daily(r,today.plusDays(1))
        val withoutDate=daily(r,start.plusDays(2)).copy(completedAt=null,completionDay=null)
        val wrongQuest=QuestEngine.definition(QuestSeries.mainEpisodeIds.first { it!=MissionCalendar.dailyQuest(today,r.universeId).id })!!
        val wrong=completed(r,wrongQuest,today)
        val incomplete=one.copy(id=UUID.randomUUID().toString(),path="",completedAt=null,completionDay=null)
        val s=MissionCalendar.summary(today,listOf(r,other),listOf(one,archived,another,duplicate,sameDayOther,future,withoutDate,wrong,incomplete))
        assertTrue(s.dailyDone)
        assertEquals(3,s.dailyStamps)
        assertTrue(s.calendarBadges.single{it.id=="daily_three"}.unlocked)
        assertFalse(s.calendarBadges.single{it.id=="daily_seven"}.unlocked)
        val next=summary(today.plusDays(2),r,listOf(one,archived,another))
        assertFalse(next.dailyDone)
        assertEquals(3,next.dailyStamps)
        assertTrue(summary(today,r,listOf(withoutDate)).adventureBadges.single{it.id=="story_first"}.unlocked)
        assertEquals(0,summary(today,r,listOf(withoutDate)).dailyStamps)
    }

    @Test fun weeklyGoalsCountDistinctAdventuresEndingsAndDates() {
        val r=result()
        val q=QuestSeries.episodes.first()
        val a=QuestSeries.episodes[1];val b=QuestSeries.episodes[2]
        var week=weekFor(WeeklyGoal.ADVENTURES)
        val sameQuest=(0L..2L).map{completed(r,q,week.plusDays(it))}
        assertEquals(1,summary(week.plusDays(6),r,sameQuest).weeklyCount)
        val distinct=sameQuest+completed(r,a,week)+completed(r,b,week)
        assertTrue(summary(week.plusDays(6),r,distinct).weeklyDone)
        week=weekFor(WeeklyGoal.ENDINGS)
        val endings=listOf("inspect,decode,repair","inspect,decode,broadcast","inspect,ask,unpack")
            .map{completed(r,q,week,it)}
        assertEquals(3,summary(week.plusDays(6),r,endings).weeklyCount)
        assertTrue(summary(week.plusDays(6),r,endings).weeklyDone)
        week=weekFor(WeeklyGoal.DAYS)
        val sameDate=listOf(completed(r,q,week),completed(r,a,week),completed(r,b,week))
        assertEquals(1,summary(week.plusDays(6),r,sameDate).weeklyCount)
        val differentDays=sameDate+completed(r,q,week.plusDays(1))+completed(r,q,week.plusDays(2))
        assertTrue(summary(week.plusDays(6),r,differentDays).weeklyDone)
        assertEquals(0,summary(week.plusWeeks(1),r,differentDays).weeklyCount)
    }

    @Test fun medalsAccumulateByUniqueWeeksAndExistingStoryProgressRemainsMeaningful() {
        val r=result()
        val runs=(0L..3L).flatMap { offset ->
            val w=start.plusWeeks(offset)
            QuestSeries.episodes.take(3).mapIndexed { i,q -> completed(r,q,w.plusDays(i.toLong())) }
        }
        val s=summary(start.plusWeeks(3).plusDays(6),r,runs)
        assertEquals(4,s.weeklyStamps)
        assertTrue(s.calendarBadges.single{it.id=="weekly_four"}.unlocked)
        assertFalse(s.adventureBadges.single{it.id=="story_series"}.unlocked)
        val fourth=completed(r,QuestSeries.episodes[3],start).copy(completedAt=null,completionDay=null)
        assertTrue(summary(start.plusWeeks(4),r,runs+fourth).adventureBadges.single{it.id=="story_series"}.unlocked)
    }

    @Test fun dateMetadataAndBackupsRejectImpossibleStampsAndKeepLegacyRuns() {
        val r=result()
        val done=daily(r,start)
        assertTrue(done.valid())
        assertFalse(done.copy(completionDay=null).valid())
        assertFalse(done.copy(completedAt=null).valid())
        assertFalse(done.copy(completionDay=start.plusDays(7).toEpochDay()).valid())
        assertFalse(done.copy(completedAt=done.createdAt-1).valid())
        assertFalse(done.copy(path="").valid())
        val legacy=done.copy(completedAt=null,completionDay=null)
        assertTrue(legacy.valid())
        val archive=CollectionBackup(catalogVersion=catalog.version,exportedAt=time(start),
            results=listOf(BackupResult.fromRow(r)),adventures=listOf(done))
        assertThrows(IllegalArgumentException::class.java){BackupCodec.validate(archive.copy(schemaVersion=4),catalog)}
        val v5=BackupCodec.decode(BackupCodec.encode(archive,catalog).toByteArray(),catalog)
        assertEquals(done,v5.adventures.single())
        assertEquals(summary(start,r,listOf(done)),MissionCalendar.summary(start,v5.results.map{it.toRow()},v5.adventures))
        val v4=archive.copy(schemaVersion=4,adventures=listOf(legacy))
        // JSON produced by version 4 did not contain these fields.
        val oldJson=BackupCodec.encode(v4,catalog).replace(",\"completedAt\":null,\"completionDay\":null","")
        val restored=BackupCodec.decode(oldJson.toByteArray(),catalog)
        assertEquals(legacy,restored.adventures.single())
        assertEquals(0,summary(start,r,restored.adventures).dailyStamps)
        assertTrue(summary(start,r,restored.adventures).adventureBadges.single{it.id=="story_first"}.unlocked)
    }
}

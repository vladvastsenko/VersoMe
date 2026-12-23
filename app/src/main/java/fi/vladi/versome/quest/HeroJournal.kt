package fi.vladi.versome.quest

import fi.vladi.versome.data.BookDraft
import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.game.Achievement
import java.time.LocalDate

/** The personal hero is a saved result ID, not just a catalog archetype.
 * Every displayed fact is derived from existing durable data, without another store. */
data class HeroJournal(
    val progress:StoryProgress,
    val history:List<QuestRun>,
    val completedCount:Int,
    val unfinishedCount:Int,
    val resume:QuestRun?,
    val suggested:QuestDefinition?,
    val books:List<BookDraft>,
    val achievements:List<Achievement>
) {
    companion object {
        fun build(result:ResultRow,runs:List<QuestRun>,books:List<BookDraft>,today:LocalDate):HeroJournal {
            val owned=runs.filter{it.belongsTo(result)}.distinctBy{it.id}
            val progress=AdventureProgress.forResult(result,owned)
            val newest=compareByDescending<QuestRun>{it.createdAt}.thenBy{it.id}
            val unfinished=owned.filterNot{QuestEngine.complete(checkNotNull(QuestEngine.definition(it.questId)),it.path)}
                .sortedWith(newest)
            val completed=owned.size-unfinished.size
            val suggested=(CampaignAdventures.quests + QuestSeries.episodes + listOfNotNull(WorldAdventures.forWorld(result.universeId)))
                .firstOrNull{it.id !in progress.completedEpisodes && AdventureProgress.canStart(it.id,progress,result.universeId)}
            val mission=MissionCalendar.summary(today,listOf(result),owned)
            return HeroJournal(progress,owned.sortedWith(compareByDescending<QuestRun>{it.completedAt?:it.createdAt}.thenBy{it.id}),
                completed,unfinished.size,unfinished.firstOrNull(),suggested,
                books.filter{it.resultId==result.id}.distinctBy{it.bookId}
                    .sortedWith(compareByDescending<BookDraft>{it.updatedAt}.thenBy{it.bookId}),
                mission.allBadges)
        }
    }
}

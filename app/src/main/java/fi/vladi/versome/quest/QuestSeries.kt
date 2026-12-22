package fi.vladi.versome.quest

import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow

/** Derives a volume from saved choices; no second copy of avatars, chapters or progress. */
object QuestSeries {
    // Explicit, stable episode order. New episodes are appended, not reordered.
    val mainEpisodeIds = listOf("misaddressed-portal-v1","missing-star-v1","map-of-tomorrow-v1","borrowed-minutes-v1")
    const val secretId = "secret-hour-v1"
    val episodeIds = mainEpisodeIds + secretId
    val episodes get() = episodeIds.map { checkNotNull(QuestEngine.definition(it)) }

    private fun owned(result: ResultRow, runs: List<QuestRun>) = runs.filter {
        it.resultId == result.id && it.characterId == result.characterId &&
            it.questId in episodeIds && it.valid()
    }

    /** Latest started run among completed variants; deterministic tie-break. */
    fun chapters(result: ResultRow, runs: List<QuestRun>): List<QuestRun> {
        val completed = owned(result,runs).filter { QuestEngine.complete(checkNotNull(QuestEngine.definition(it.questId)),it.path) }
        return episodeIds.mapNotNull { id ->
            completed.filter { it.questId == id }.maxWithOrNull(compareBy<QuestRun> { it.createdAt }.thenBy { it.id })
        }
    }

    fun nextEpisode(result: ResultRow, runs: List<QuestRun>): QuestDefinition? {
        val completed=chapters(result,runs).map { it.questId }.toSet()
        val progress=AdventureProgress.forResult(result,runs)
        return episodeIds.firstOrNull { it !in completed && AdventureProgress.canStart(it,progress) }?.let(QuestEngine::definition)
    }

    fun unfinished(result: ResultRow, runs: List<QuestRun>, questId: String): QuestRun? =
        owned(result,runs).filter { it.questId==questId && !QuestEngine.complete(checkNotNull(QuestEngine.definition(it.questId)),it.path) }
            .maxWithOrNull(compareBy<QuestRun>{it.createdAt}.thenBy{it.id})
}

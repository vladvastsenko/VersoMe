package fi.vladi.versome.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr
import fi.vladi.versome.quest.MissionCalendar
import fi.vladi.versome.quest.MissionSummary
import fi.vladi.versome.quest.QuestEngine
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
internal fun MissionBoard(result:ResultRow,runs:List<QuestRun>,summary:MissionSummary,lang:String,busy:Boolean,
                          start:(String,String)->Unit,resume:(String)->Unit) {
    val quest=remember(summary.today,result.universeId){MissionCalendar.dailyQuest(summary.today,result.universeId)}
    val unfinished=remember(result,runs,quest.id) {
        runs.filter { it.questId==quest.id && it.belongsTo(result) && !QuestEngine.complete(quest,it.path) }
            .maxWithOrNull(compareBy<QuestRun>{it.createdAt}.thenBy{it.id})
    }
    val dates=remember(lang){DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.forLanguageTag(lang))}
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(tr(lang,TextKey.MISSION_BOARD),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            Text(tr(lang,TextKey.MISSION_DAILY),fontWeight=FontWeight.Bold)
            Text(tr(lang,quest.title),style=MaterialTheme.typography.titleMedium)
            Text(dates.format(summary.today),style=MaterialTheme.typography.bodySmall)
            if(summary.dailyDone) Text(tr(lang,TextKey.MISSION_DAILY_DONE),fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.primary)
            else Text(tr(lang,TextKey.MISSION_DAILY_DETAIL),style=MaterialTheme.typography.bodySmall)
            if(!summary.dailyDone || unfinished!=null) Button(
                onClick={if(unfinished==null)start(result.id,quest.id)else resume(unfinished.id)},
                enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                Text(tr(lang,if(unfinished==null)TextKey.MISSION_PLAY_TODAY else TextKey.SERIES_RESUME))
            }
            HorizontalDivider()
            Text(tr(lang,TextKey.MISSION_WEEKLY),fontWeight=FontWeight.Bold)
            Text(tr(lang,summary.weeklyGoal.title))
            Text(tr(lang,TextKey.MISSION_WEEK_END,dates.format(summary.weekEnd)),style=MaterialTheme.typography.bodySmall)
            val shown=summary.weeklyCount.coerceAtMost(summary.weeklyGoal.target)
            Text(tr(lang,TextKey.MISSION_PROGRESS,shown,summary.weeklyGoal.target))
            LinearProgressIndicator(progress={shown.toFloat()/summary.weeklyGoal.target},modifier=Modifier.fillMaxWidth())
            if(summary.weeklyDone)Text(tr(lang,TextKey.MISSION_WEEK_DONE),fontWeight=FontWeight.Medium,color=MaterialTheme.colorScheme.primary)
            HorizontalDivider()
            Text(tr(lang,TextKey.MISSION_STAMPS,summary.dailyStamps,summary.weeklyStamps),fontWeight=FontWeight.Medium)
            Text(tr(lang,TextKey.MISSION_NO_STREAK),style=MaterialTheme.typography.bodySmall)
        }
    }
}

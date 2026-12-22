package fi.vladi.versome.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fi.vladi.versome.data.QuestRun
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.game.Character
import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr
import fi.vladi.versome.quest.*

@Composable
internal fun CampaignBoard(result:ResultRow,character:Character,runs:List<QuestRun>,progress:StoryProgress,
                           lang:String,busy:Boolean,start:(String,String)->Unit,resume:(String)->Unit,createBook:(String)->Unit) {
    val finished=CampaignAdventures.ids.count{it in progress.completedEpisodes}
    var expanded by rememberSaveable(result.id){mutableStateOf(false)}
    Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)){
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text(tr(lang,TextKey.CAMPAIGN_TITLE),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            Text(tr(lang,TextKey.CAMPAIGN_INTRO))
            Text(tr(lang,TextKey.SERIES_PROGRESS,finished,CampaignAdventures.ids.size))
            LinearProgressIndicator(progress={finished.toFloat()/CampaignAdventures.ids.size},modifier=Modifier.fillMaxWidth())
            val next=CampaignAdventures.quests.firstOrNull{it.id !in progress.completedEpisodes && CampaignAdventures.canStart(it.id,progress)}
            if(next!=null){
                Text(tr(lang,TextKey.SERIES_NEXT,tr(lang,next.title)),fontWeight=FontWeight.Bold)
                val saved=CampaignAdventures.latest(result,runs,next,false)
                Button(onClick={if(saved!=null)resume(saved.id)else start(result.id,next.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()){
                    Text(tr(lang,if(saved!=null)TextKey.SERIES_RESUME else TextKey.QUEST_START))
                }
            }else if(finished==CampaignAdventures.ids.size)Text(tr(lang,TextKey.CAMPAIGN_COMPLETE),fontWeight=FontWeight.Bold)
            else {
                val locked=CampaignAdventures.quests.firstOrNull{it.id !in progress.completedEpisodes}
                val prerequisite=locked?.let{CampaignAdventures.prerequisite(it.id)}?.let(QuestEngine::definition)
                prerequisite?.let{Text(tr(lang,TextKey.CAMPAIGN_LOCKED,tr(lang,it.title)))}
            }
            if(finished>0)OutlinedButton(onClick={createBook(result.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()){Text(tr(lang,TextKey.CAMPAIGN_BOOK))}
            TextButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth()){
                Text(tr(lang,if(expanded)TextKey.STORY_HIDE else TextKey.CAMPAIGN_CHAPTERS))
            }
        }
    }
    if(expanded)CampaignAdventures.quests.forEachIndexed{index,quest->
        val latest=CampaignAdventures.latest(result,runs,quest,true)
        val unfinished=CampaignAdventures.latest(result,runs,quest,false)
        val unlocked=CampaignAdventures.canStart(quest.id,progress)
        Card {
            Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text(tr(lang,TextKey.SERIES_EPISODE,index+1),color=MaterialTheme.colorScheme.primary)
                Text(tr(lang,quest.title),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                if(unlocked || latest!=null || unfinished!=null){
                    QuestImage(result.universeId,character,result.avatarScene(),quest.node("start"),lang)
                    Text(tr(lang,quest.intro))
                    CampaignAdventures.gates(quest).forEach{reward->
                        Text(tr(lang,if(reward in progress.rewards)TextKey.WORLD_BRANCH_OPEN else TextKey.WORLD_BRANCH_LOCK,tr(lang,reward.title)),style=MaterialTheme.typography.bodySmall)
                    }
                }
                if(!unlocked)CampaignAdventures.prerequisite(quest.id)?.let(QuestEngine::definition)?.let{
                    Text(tr(lang,TextKey.CAMPAIGN_LOCKED,tr(lang,it.title)),style=MaterialTheme.typography.bodySmall)
                }
                if(unfinished!=null)Button(onClick={resume(unfinished.id)},enabled=!busy){Text(tr(lang,TextKey.SERIES_RESUME))}
                if(unlocked)OutlinedButton(onClick={start(result.id,quest.id)},enabled=!busy,modifier=Modifier.fillMaxWidth()){
                    Text(tr(lang,if(latest!=null)TextKey.SERIES_REPLAY else TextKey.QUEST_START))
                }
                if(latest!=null)TextButton(onClick={resume(latest.id)},enabled=!busy){Text(tr(lang,TextKey.WORLD_OPEN_LAST))}
            }
        }
    }
}

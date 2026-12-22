package fi.vladi.versome.ui

import fi.vladi.versome.i18n.TextKey
import fi.vladi.versome.i18n.tr
import fi.vladi.versome.quest.MissionSummary

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fi.vladi.versome.data.ResultRow
import fi.vladi.versome.game.Catalog
import fi.vladi.versome.avatar.AvatarScene
import fi.vladi.versome.game.Character
import fi.vladi.versome.game.CollectionFeatures
import fi.vladi.versome.game.DailyCharacter

@Composable
internal fun DailyCard(daily: DailyCharacter, lang: String, enabled: Boolean, start: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr(lang, TextKey.CHARACTER_OF_THE_DAY), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Portrait(daily.character, Modifier.size(94.dp).clip(RoundedCornerShape(14.dp)))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(daily.character.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text(daily.universe.title.inLanguage(lang), style = MaterialTheme.typography.bodyMedium)
                    Text(rarity(lang,daily.character.rarity), style = MaterialTheme.typography.labelLarge)
                }
            }
            Text(tr(lang, TextKey.EXPLORE_THEIR_WORLD_YOUR_OWN_RESULT_DEPENDS_ON_YOUR_ANS),
                style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = start, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text(tr(lang, TextKey.EXPLORE_THIS_UNIVERSE))
            }
        }
    }
}

@Composable
internal fun ProgressSummary(catalog: Catalog, results: List<ResultRow>, lang: String) {
    val progress = CollectionFeatures.progress(catalog, results)
    val unlocked = CollectionFeatures.unlocked(catalog, results)
    val count = catalog.universes.sumOf { it.characters.size }
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(tr(lang, TextKey.COLLECTED), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Text("${unlocked.size} / $count", fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(progress = { unlocked.size.toFloat()/count.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
            Text(tr(lang, TextKey.COMPLETED_TESTS, results.size), style = MaterialTheme.typography.bodySmall)
            progress.forEach { p ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(p.universe.title.inLanguage(lang), Modifier.weight(1f))
                    Text("${p.collected} / ${p.universe.characters.size}", color = MaterialTheme.colorScheme.primary)
                }
                LinearProgressIndicator(progress = { p.collected.toFloat()/p.universe.characters.size.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
            }
            Text(tr(lang, TextKey.RARITY_COLLECTION), fontWeight = FontWeight.Medium)
            listOf("common","rare","epic","legendary").forEach { key ->
                Row(Modifier.fillMaxWidth()) {
                    Text(rarity(lang,key), Modifier.weight(1f))
                    Text(unlocked.count { it.rarity == key }.toString())
                }
            }
        }
    }
}

@Composable
internal fun AchievementsScreen(catalog: Catalog, results: List<ResultRow>, mission:MissionSummary, lang: String) {
    val collection=CollectionFeatures.achievements(catalog, results)
    val all=collection+mission.allBadges
    Text(tr(lang, TextKey.ACHIEVEMENTS), style = MaterialTheme.typography.headlineSmall)
    Text(tr(lang, TextKey.OF_UNLOCKED, all.count { it.unlocked }, all.size), style = MaterialTheme.typography.bodyMedium)
    val groups=listOf(TextKey.COLLECTION to collection,TextKey.MEDAL_ADVENTURES to mission.adventureBadges,TextKey.MEDAL_CALENDAR to mission.calendarBadges)
    for((title,badges) in groups) {
        Text(tr(lang,title),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
        if(title==TextKey.MEDAL_CALENDAR) {
            Text(tr(lang,TextKey.MISSION_STAMPS,mission.dailyStamps,mission.weeklyStamps),style=MaterialTheme.typography.bodySmall)
        }
        badges.forEach { badge ->
            Card(colors = CardDefaults.cardColors(containerColor = if (badge.unlocked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if(badge.unlocked) "🏆" else "🔒", fontSize = 30.sp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr(lang,badge.title), fontWeight = FontWeight.Bold)
                        Text(tr(lang,badge.description), style = MaterialTheme.typography.bodyMedium)
                        Text(if (badge.unlocked) tr(lang, TextKey.UNLOCKED) else tr(lang, TextKey.NOT_UNLOCKED), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
internal fun CompareScreen(catalog: Catalog, results: List<ResultRow>, lang: String) {
    val unlocked = CollectionFeatures.unlocked(catalog,results)
    Text(tr(lang, TextKey.COMPARE_CHARACTERS), style = MaterialTheme.typography.headlineSmall)
    if (unlocked.size < 2) {
        Text(tr(lang, TextKey.COLLECT_AT_LEAST_TWO_DIFFERENT_CHARACTERS_TO_COMPARE_TH))
        return
    }
    var firstId by rememberSaveable { mutableStateOf(unlocked[0].id) }
    var secondId by rememberSaveable { mutableStateOf(unlocked[1].id) }
    val first = unlocked.find { it.id == firstId } ?: unlocked.first()
    val second = unlocked.find { it.id == secondId && it.id != first.id } ?: unlocked.first { it.id != first.id }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CompareChoice(tr(lang, TextKey.CHARACTER_1), first, unlocked.filter { it.id != second.id }, Modifier.weight(1f), results.firstOrNull{ it.characterId==first.id }?.avatarScene()) { firstId = it }
        CompareChoice(tr(lang, TextKey.CHARACTER_2), second, unlocked.filter { it.id != first.id }, Modifier.weight(1f), results.firstOrNull{ it.characterId==second.id }?.avatarScene()) { secondId = it }
    }
    val labels = listOf(tr(lang, TextKey.CURIOSITY),tr(lang, TextKey.COURAGE),tr(lang, TextKey.INGENUITY),
        tr(lang, TextKey.DIPLOMACY),tr(lang, TextKey.INDEPENDENCE),tr(lang, TextKey.CHAOS))
    labels.forEachIndexed { index, label ->
        Text(label, fontWeight = FontWeight.Medium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TraitValue(first.traits[index], Modifier.weight(1f), false)
            TraitValue(second.traits[index], Modifier.weight(1f), true)
        }
    }
    val pairing = CollectionFeatures.pair(first, second)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr(lang, TextKey.FICTIONAL_COMPATIBILITY), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("${pairing.score}%", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
            Text(tr(lang,pairing.story))
            Text(tr(lang, TextKey.CHARACTER_GAME_STATISTICS_ONLY_NOT_A_REAL_COMPATIBILITY), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CompareChoice(label: String, chosen: Character, options: List<Character>, modifier: Modifier, scene:AvatarScene?, select: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Portrait(chosen, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)),scene,420)
        Box {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text(chosen.name) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { c ->
                    DropdownMenuItem(text = { Text(c.name) }, onClick = { select(c.id); open = false })
                }
            }
        }
    }
}

@Composable
private fun TraitValue(value: Int, modifier: Modifier, second: Boolean) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$value%", fontWeight = FontWeight.Bold)
        LinearProgressIndicator(progress = { value/100f }, modifier = Modifier.fillMaxWidth(),
            color = if(second) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
    }
}

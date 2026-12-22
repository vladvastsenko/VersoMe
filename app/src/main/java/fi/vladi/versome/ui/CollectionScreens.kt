package fi.vladi.versome.ui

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
            Text(tr(lang,"Character of the day","Персонаж дня"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Portrait(daily.character, Modifier.size(94.dp).clip(RoundedCornerShape(14.dp)))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(daily.character.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    Text(daily.universe.title.inLanguage(lang), style = MaterialTheme.typography.bodyMedium)
                    Text(rarity(lang,daily.character.rarity), style = MaterialTheme.typography.labelLarge)
                }
            }
            Text(tr(lang,"Explore their world. Your own result depends on your answers.","Загляни в эту вселенную. Твой результат зависит от ответов."),
                style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = start, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text(tr(lang,"Explore this universe","Исследовать вселенную"))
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
                Text(tr(lang,"Collected","Собрано"), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Text("${unlocked.size} / $count", fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(progress = { unlocked.size.toFloat()/count.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
            Text(tr(lang,"Completed tests: ${results.size}","Пройдено тестов: ${results.size}"), style = MaterialTheme.typography.bodySmall)
            progress.forEach { p ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(p.universe.title.inLanguage(lang), Modifier.weight(1f))
                    Text("${p.collected} / ${p.universe.characters.size}", color = MaterialTheme.colorScheme.primary)
                }
                LinearProgressIndicator(progress = { p.collected.toFloat()/p.universe.characters.size.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
            }
            Text(tr(lang,"Rarity collection","Редкость коллекции"), fontWeight = FontWeight.Medium)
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
internal fun AchievementsScreen(catalog: Catalog, results: List<ResultRow>, lang: String) {
    val badges = CollectionFeatures.achievements(catalog, results)
    Text(tr(lang,"Achievements","Достижения"), style = MaterialTheme.typography.headlineSmall)
    Text(tr(lang,"${badges.count { it.unlocked }} of ${badges.size} unlocked","Открыто ${badges.count { it.unlocked }} из ${badges.size}"), style = MaterialTheme.typography.bodyMedium)
    badges.forEach { badge ->
        Card(colors = CardDefaults.cardColors(containerColor = if (badge.unlocked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if(badge.unlocked) "🏆" else "🔒", fontSize = 30.sp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(badge.title.inLanguage(lang), fontWeight = FontWeight.Bold)
                    Text(badge.description.inLanguage(lang), style = MaterialTheme.typography.bodyMedium)
                    Text(if (badge.unlocked) tr(lang,"Unlocked","Открыто") else tr(lang,"Not unlocked","Не открыто"), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
internal fun CompareScreen(catalog: Catalog, results: List<ResultRow>, lang: String) {
    val unlocked = CollectionFeatures.unlocked(catalog,results)
    Text(tr(lang,"Compare characters","Сравнение персонажей"), style = MaterialTheme.typography.headlineSmall)
    if (unlocked.size < 2) {
        Text(tr(lang,"Collect at least two different characters to compare them.","Открой минимум двух разных персонажей, чтобы сравнить их."))
        return
    }
    var firstId by rememberSaveable { mutableStateOf(unlocked[0].id) }
    var secondId by rememberSaveable { mutableStateOf(unlocked[1].id) }
    val first = unlocked.find { it.id == firstId } ?: unlocked.first()
    val second = unlocked.find { it.id == secondId && it.id != first.id } ?: unlocked.first { it.id != first.id }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CompareChoice(tr(lang,"Character 1","Персонаж 1"), first, unlocked.filter { it.id != second.id }, Modifier.weight(1f), results.firstOrNull{ it.characterId==first.id }?.avatarScene()) { firstId = it }
        CompareChoice(tr(lang,"Character 2","Персонаж 2"), second, unlocked.filter { it.id != first.id }, Modifier.weight(1f), results.firstOrNull{ it.characterId==second.id }?.avatarScene()) { secondId = it }
    }
    val labels = listOf(tr(lang,"Curiosity","Любопытство"),tr(lang,"Courage","Смелость"),tr(lang,"Ingenuity","Изобретательность"),
        tr(lang,"Diplomacy","Дипломатичность"),tr(lang,"Independence","Независимость"),tr(lang,"Chaos","Хаос"))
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
            Text(tr(lang,"Fictional compatibility","Шуточная совместимость"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("${pairing.score}%", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
            Text(pairing.story.inLanguage(lang))
            Text(tr(lang,"Character game statistics only. Not a real compatibility test.","Только игровые характеристики персонажей. Не реальный тест совместимости."), style = MaterialTheme.typography.bodySmall)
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

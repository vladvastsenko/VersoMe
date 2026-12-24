package fi.vladi.versome.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

@Composable
fun CinematicPrototype() {
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var target by rememberSaveable { mutableFloatStateOf(0.25f) }
    val position by animateFloatAsState(target, tween(1100), label = "walk")
    val moving = kotlin.math.abs(position - target) > 0.005f
    val clock = rememberInfiniteTransition(label = "scene")
    val breath by clock.animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Reverse), label = "breath")
    val stride by clock.animateFloat(-1f, 1f, infiniteRepeatable(tween(240, easing = LinearEasing), RepeatMode.Reverse), label = "stride")
    val camera by animateFloatAsState(if (stage == 1 || stage == 4) 0.06f else 0f, tween(700), label = "camera")
    val ru = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "ru"
    fun t(en: String, russian: String) = if (ru) russian else en
    Surface(color = Color(0xFF080F20), contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("BEYOND THE SIGNAL", style = MaterialTheme.typography.titleLarge)
            Canvas(Modifier.weight(1f).fillMaxWidth().pointerInput(stage, moving) {
                detectTapGestures { point ->
                    val nx = point.x / size.width
                    val ny = point.y / size.height
                    if (!moving && nx in .61f..0.87f && ny in .53f..0.79f) {
                        when(stage) {
                            0 -> { target = .60f; stage = 1 }
                            2 -> { target = .60f; stage = 4 }
                        }
                    }
                }
            }) {
                val w = size.width
                val h = size.height
                val floor = h * .79f
                val station = stage in 2..6 && stage != 3
                drawRect(if (station) Color(0xFF292438) else Color(0xFF14263B))
                drawRect(Color(0xFF080E20), Offset(w*.08f,h*.08f), Size(w*.84f,h*.45f))
                if (!station) repeat(48) { i ->
                    drawCircle(Color(0xFFB4D8F4), 1f + i%3, Offset(w*(.1f+(i*37%79)/100f),h*(.1f+(i*17%39)/100f)))
                }
                if (!station) drawCircle(Color(0xFF476A9D), w*.16f, Offset(w*.72f,h*.31f))
                else {
                    drawOval(Color(0xFF523D72), Offset(w*.28f,h*.12f), Size(w*.44f,h*.39f))
                    drawOval(Color(0xFF171326), Offset(w*.34f,h*.16f), Size(w*.32f,h*.31f))
                    drawCircle(Color(0xFFB88CFF).copy(alpha=.2f+breath*.2f),w*.11f,Offset(w*.5f,h*.32f))
                }
                drawRect(Color(0xFF25394D), Offset(0f,floor), Size(w,h-floor))
                repeat(7) { i -> drawLine(Color(0xFF40536B), Offset(w*i/6f,h), Offset(w*.5f,floor), 2f) }
                val tx = w*(.76f-camera)
                drawRect(Color(0xFF52657B),Offset(tx-w*.09f,floor-h*.25f),Size(w*.18f,h*.25f))
                drawRect(if(stage==0) Color(0xFF277F9C) else Color(0xFF47E4C0),Offset(tx-w*.07f,floor-h*.23f),Size(w*.14f,h*.09f))
                val x = w*(position-camera)
                val u = minOf(w*.10f,h*.105f)
                val y = floor-u*2.7f-breath*u*.035f
                val swing = if(moving) stride*u*.48f else 0f
                val suit = Color(0xFFD4E3ED)
                val hip = Offset(x,y+u*1.25f)
                drawLine(suit,hip,Offset(x-u*.32f+swing,floor),u*.34f,StrokeCap.Round)
                drawLine(Color(0xFF9EB6C9),hip,Offset(x+u*.32f-swing,floor),u*.34f,StrokeCap.Round)
                drawRoundRect(suit,Offset(x-u*.48f,y),Size(u*.96f,u*1.4f),androidx.compose.ui.geometry.CornerRadius(u*.22f))
                drawLine(suit,Offset(x-u*.38f,y+u*.2f),Offset(x-u*.7f-swing*.5f,y+u*1.1f),u*.25f,StrokeCap.Round)
                drawLine(suit,Offset(x+u*.38f,y+u*.2f),Offset(x+u*.7f+swing*.5f,y+u*1.1f),u*.25f,StrokeCap.Round)
                drawCircle(suit,u*.53f,Offset(x,y-u*.48f))
                drawOval(Color(0xFF254D70),Offset(x-u*.42f,y-u*.78f),Size(u*.84f,u*.48f))
                drawCircle(Color(0xFF53D6DB),u*.09f,Offset(x,y+u*.42f))
            }
            Text(when(stage) {
                0 -> t("Earth is silent. Check the terminal.", "Земля молчит. Проверь терминал.")
                1 -> t("An unknown station is transmitting a signal.", "Неизвестная станция передаёт сигнал.")
                2 -> t("You have docked. Inspect the station console.", "Ты пристыковался. Осмотри пульт станции.")
                4 -> t("The signal is a distress beacon. Restore power or leave?", "Это сигнал бедствия. Восстановить питание или уйти?")
                5 -> t("Power restored. The beacon is answered.", "Питание восстановлено. Сигнал принят.")
                6 -> t("You leave safely with the beacon coordinates.", "Ты уходишь с координатами маяка.")
                else -> t("Signal recorded. You remain aboard.", "Сигнал записан. Ты остаёшься на борту.")
            }, modifier = Modifier.padding(vertical = 12.dp))
            when(stage) {
                0 -> Button(onClick = { target = .60f; stage = 1 }) { Text(t("Approach terminal","Подойти к терминалу")) }
                1 -> {
                    Button(enabled = !moving,onClick = { target = .25f; stage = 2 }) { Text(t("Follow signal","Следовать сигналу")) }
                    OutlinedButton(enabled = !moving,onClick = { stage = 3 }) { Text(t("Record signal","Записать сигнал")) }
                }
                2 -> Button(enabled = !moving, onClick = { target = .60f; stage = 4 }) { Text(t("Inspect console","Осмотреть пульт")) }
                4 -> {
                    Button(enabled = !moving, onClick = { stage = 5 }) { Text(t("Restore power","Восстановить питание")) }
                    OutlinedButton(enabled = !moving, onClick = { stage = 6 }) { Text(t("Leave station","Покинуть станцию")) }
                }
                else -> Button(onClick = { target = .25f; stage = 0 }) { Text(t("Restart","Начать заново")) }
            }
        }
    }
}

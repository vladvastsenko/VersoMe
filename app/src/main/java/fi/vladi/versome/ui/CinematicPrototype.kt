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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.dp

@Composable
fun CinematicPrototype() {
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var target by rememberSaveable { mutableFloatStateOf(0.25f) }
    var inspected by rememberSaveable { mutableStateOf(false) }
    var transitionRunning by remember { mutableStateOf(false) }
    val fade = remember { Animatable(0f) }
    var pendingStage by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(pendingStage) {
        if (pendingStage >= 0) {
            transitionRunning = true
            fade.animateTo(1f, tween(350))
            stage = pendingStage
            if (stage == 0) inspected = false
            target = .25f
            delay(180)
            fade.animateTo(0f, tween(500))
            transitionRunning = false
            pendingStage = -1
        }
    }
    val position by animateFloatAsState(target, tween(1100), label = "walk")
    val moving = kotlin.math.abs(position - target) > 0.005f
    val interacting = stage == 1 || stage == 4
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(stage, moving, transitionRunning) {
        ready = false
        if (!moving && !transitionRunning) {
            if (interacting) delay(500)
            ready = true
        }
    }
    val facing = if (moving && target < position) -1f else 1f
    val reach by animateFloatAsState(if (!moving && (stage == 1 || stage == 4)) 1f else 0f, tween(450), label = "reach")
    val clock = rememberInfiniteTransition(label = "scene")
    val breath by clock.animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Reverse), label = "breath")
    val stride by clock.animateFloat(0f, 6.283185f, infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Restart), label = "stride")
    val camera by animateFloatAsState(if (stage == 1 || stage == 4) 0.06f else 0f, tween(700), label = "camera")
    val zoom by animateFloatAsState(if (stage == 1 || stage == 4) 1.12f else 1f, tween(850), label = "zoom")
    val ru = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "ru"
    fun t(en: String, russian: String) = if (ru) russian else en
    var soundEnabled by rememberSaveable { mutableStateOf(true) }
    val audio = remember { SceneAudio() }
    DisposableEffect(audio) { onDispose { audio.close() } }
    LaunchedEffect(stage, soundEnabled) {
        if (soundEnabled) audio.cue(stage) else audio.stop()
    }
    val dialogue = when(stage) {
        0 -> t("Earth is silent. Check the terminal.", "Земля молчит. Проверь терминал.")
        1 -> t("An unknown station is transmitting a signal.", "Неизвестная станция передаёт сигнал.")
        2 -> if (inspected) t("The portal is inactive. Check the console.", "Портал неактивен. Проверь пульт.") else t("You have docked. Inspect the portal or console.", "Ты пристыковался. Осмотри портал или пульт.")
        4 -> t("The signal is a distress beacon. Restore power or leave?", "Это сигнал бедствия. Восстановить питание или уйти?")
        5 -> t("Power restored. The beacon is answered.", "Питание восстановлено. Сигнал принят.")
        6 -> t("You leave safely with the beacon coordinates.", "Ты уходишь с координатами маяка.")
        else -> t("Signal recorded. You remain aboard.", "Сигнал записан. Ты остаёшься на борту.")
    }
    var revealed by remember(dialogue) { mutableIntStateOf(0) }
    LaunchedEffect(dialogue, transitionRunning, ready) {
        if (!transitionRunning && (!interacting || ready)) {
            while (revealed < dialogue.length) {
                delay(22)
                revealed++
            }
        }
    }
    Surface(color = Color(0xFF080F20), contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("BEYOND THE SIGNAL", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { soundEnabled = !soundEnabled }) {
                    Text(if (soundEnabled) t("Sound on","Звук вкл.") else t("Sound off","Звук выкл."))
                }
            }
            Canvas(Modifier.weight(1f).fillMaxWidth().pointerInput(stage, moving, transitionRunning, zoom, camera) {
                detectTapGestures { point ->
                    val nx = (point.x / size.width - .5f) / zoom + .5f + camera
                    val ny = (point.y / size.height - .5f) / zoom + .5f
                    if (!transitionRunning && !moving && stage == 2 && nx in .30f..0.70f && ny in .12f..0.51f) {
                        inspected = true
                    }
                    if (!transitionRunning && !moving && nx in .61f..0.87f && ny in .53f..0.79f) {
                        when(stage) {
                            0 -> { target = .60f; stage = 1 }
                            2 -> { target = .60f; stage = 4 }
                        }
                    }
                }
            }) {
                val w = size.width
                val h = size.height
                withTransform({ scale(zoom, zoom, Offset(w*.5f,h*.5f)) }) {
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
                drawAstronaut(x, floor, u, breath, stride, moving, facing, reach)
                drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha=.55f)), center=Offset(w*.5f,h*.48f), radius=maxOf(w,h)*.70f))
                }
                drawRect(Color.Black.copy(alpha=fade.value))
            }
            TextButton(onClick = { revealed = dialogue.length }, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth()) {
                    Text(dialogue, color = Color.Transparent)
                    Text(dialogue.take(revealed), color = Color.White)
                }
            }
            when(stage) {
                0 -> Button(enabled = !transitionRunning && pendingStage < 0, onClick = { target = .60f; stage = 1 }) { Text(t("Approach terminal","Подойти к терминалу")) }
                1 -> {
                    Button(enabled = ready && !moving && !transitionRunning && pendingStage < 0,onClick = { pendingStage = 2 }) { Text(t("Follow signal","Следовать сигналу")) }
                    OutlinedButton(enabled = ready && !moving && !transitionRunning && pendingStage < 0,onClick = { stage = 3 }) { Text(t("Record signal","Записать сигнал")) }
                }
                2 -> {
                    Button(enabled = ready && !moving && !transitionRunning && pendingStage < 0, onClick = { target = .60f; stage = 4 }) { Text(t("Inspect console","Осмотреть пульт")) }
                    OutlinedButton(enabled = ready && !inspected, onClick = { inspected = true }) { Text(t("Inspect portal","Осмотреть портал")) }
                }
                4 -> {
                    Button(enabled = ready && !moving && !transitionRunning && pendingStage < 0, onClick = { stage = 5 }) { Text(t("Restore power","Восстановить питание")) }
                    OutlinedButton(enabled = ready && !moving && !transitionRunning && pendingStage < 0, onClick = { stage = 6 }) { Text(t("Leave station","Покинуть станцию")) }
                }
                else -> Button(enabled = !transitionRunning && pendingStage < 0, onClick = { pendingStage = 0 }) { Text(t("Restart","Начать заново")) }
            }
        }
    }
}

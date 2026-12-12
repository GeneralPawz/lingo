package io.generalpawz.lingo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

private val paper = Color(0xfffffaf0)
private val teal = Color(0xff006457)
private val navy = Color(0xff20394a)

// Endpoints are fractions of the uncropped portrait. Controls sit in the margins.
private data class Pin(val x: Float, val y: Float, val right: Boolean, val labelY: Float)
private val bodyPins = listOf(
    Pin(.428f, .103f, false, .21f), Pin(.455f, .032f, false, .04f),
    Pin(.711f, .494f, true, .53f), Pin(.221f, .548f, false, .59f),
    Pin(.51f, .079f, true, .09f), Pin(.4f, .685f, false, .76f),
    Pin(.58f, .934f, true, .92f), Pin(.653f, .39f, true, .32f)
)

@Composable
private fun Body(words: List<Word>, selected: Int, choose: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(4f / 5)) {
        Image(painterResource(R.drawable.body), null, Modifier.fillMaxSize())
        val diameter = 32.dp
        val inset = 25.dp
        val centers = bodyPins.map { pin ->
            if (pin.right) maxWidth - inset else inset
        }
        val heights = bodyPins.mapIndexed { i, pin ->
            (maxHeight * pin.labelY).coerceIn(if (i == 0) inset + 48.dp else inset, maxHeight - inset)
        }
        Canvas(Modifier.fillMaxSize()) {
            bodyPins.forEachIndexed { i, pin ->
                val origin = Offset(centers[i].toPx(), heights[i].toPx())
                val target = Offset(pin.x * size.width, pin.y * size.height)
                val color = if (selected == i) teal else navy
                drawLine(paper, origin, target, 3.dp.toPx())
                drawLine(color, origin, target, if (i == selected) 2.dp.toPx() else 1.dp.toPx())
                drawCircle(paper, 4.dp.toPx(), target)
                drawCircle(color, 2.5.dp.toPx(), target)
            }
        }
        bodyPins.indices.forEach { i ->
            Box(Modifier.offset(centers[i] - 24.dp, heights[i] - 24.dp)
                .size(48.dp).clearAndSetSemantics {
                    contentDescription = words[i].tr
                    this.selected = selected == i
                    onClick { choose(i); true }
                }.clickable { choose(i) }, contentAlignment = Alignment.Center) {
                Surface(
                    shape = CircleShape, modifier = Modifier.size(diameter),
                    color = if (i == selected) teal else paper,
                    contentColor = if (i == selected) Color.White else navy,
                    border = BorderStroke(1.5.dp, if (i == selected) teal else navy)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("${i+1}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

private val ballPositions = listOf(
    .53f to .228f, .48f to .65f, .916f to .65f, .38f to .246f, .60f to .831f
)

@Composable
private fun Table(selected: Int, targets: List<String> = emptyList(), place: (Int) -> Unit = {}) {
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(4f / 3)) {
        Image(painterResource(R.drawable.table), null, Modifier.fillMaxSize())
        val spots = listOf(.61f to .31f, .43f to .61f, .91f to .55f, .32f to .115f, .64f to .88f)
        targets.forEachIndexed { index, label ->
            val (x, y) = spots[index]
            Box(Modifier.offset((maxWidth*x-24.dp).coerceIn(0.dp, maxWidth-48.dp), maxHeight*y-24.dp)
                .size(48.dp).semantics { contentDescription = label }.clickable { place(index) },
                contentAlignment = Alignment.Center) {
                Surface(shape = CircleShape, color = navy, contentColor = Color.White) {
                    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { Text("${index+1}") }
                }
            }
        }
        if (selected < 0) return@BoxWithConstraints
        Canvas(Modifier.fillMaxSize()) {
            val (x, y) = ballPositions[selected]
            val center = Offset(size.width*x, size.height*y)
            val radius = size.width * if (selected == 3) .047f else .066f
            if (selected == 3) clipRect(bottom = size.height*.246f) {
                drawBall(center, radius, false)
            } else drawBall(center, radius, true)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBall(center: Offset, radius: Float, shadow: Boolean) {
    if (shadow) drawOval(Color(0x44371808), center + Offset(-radius*.85f, radius*.77f),
        androidx.compose.ui.geometry.Size(radius*2, radius*.35f))
    drawCircle(Brush.radialGradient(listOf(Color(0xffffad82), Color(0xffe74529), Color(0xff8e2015)),
        center - Offset(radius*.35f, radius*.45f), radius*1.5f), radius, center)
}

// The illustrated atlas uses slightly different gutters for each row.
private val rows = listOf(0, 221, 444, 666, 859, 1041, 1254)
private val columns = listOf(
    listOf(0,230,419,635,825,1055,1254), listOf(0,230,410,628,848,1040,1254),
    listOf(0,225,410,619,834,1056,1254), listOf(0,202,428,631,822,1046,1254),
    listOf(0,213,420,630,833,1045,1254), listOf(0,186,395,612,838,1050,1254)
)

@Composable
private fun Objects(row: Int, words: List<Word>, selected: Int, choose: (Int) -> Unit) {
    val bitmap = ImageBitmap.imageResource(R.drawable.atlas)
    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(3) { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(2) { column ->
                    val i = line * 2 + column
                    val active = selected == i
                    Surface(onClick = { choose(i) }, modifier = Modifier.weight(1f).aspectRatio(1.25f)
                        .semantics { contentDescription = words[i].tr; this.selected = active },
                        color = Color(0xfffdf9f0), shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(if (active) 3.dp else 1.dp, if (active) teal else Color(0xffe7dece))) {
                        Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                            val x = columns[row][i]
                            val y = rows[row]
                            val w = columns[row][i+1] - x
                            val h = rows[row+1] - y
                            val scale = minOf(size.width / w, size.height / h)
                            val dest = IntSize((w*scale).toInt(), (h*scale).toInt())
                            drawImage(bitmap, IntOffset(x,y), IntSize(w,h),
                                IntOffset((size.width.toInt()-dest.width)/2, (size.height.toInt()-dest.height)/2),
                                dest, filterQuality = FilterQuality.High)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Study.Explore() {
    var scene by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable(scene) { mutableIntStateOf(0) }
    var zoom by rememberSaveable(scene) { mutableFloatStateOf(1f) }
    val names = course.scenes.map { title(it.title) }
    val words = course.scenes[scene].words
    val word = words[selected]
    var play by rememberSaveable(scene) { mutableStateOf(false) }
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Picker(names[scene], names) { scene = it }
        val less = t("Zoom out", "Verkleinern")
        val more = t("Zoom in", "Vergrößern")
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton({ zoom = (zoom - .25f).coerceAtLeast(1f) },
                Modifier.semantics { contentDescription = less }, enabled = zoom > 1f) { Text("−", fontSize = 22.sp) }
            Text("${(zoom*100).toInt()} %")
            TextButton({ zoom = (zoom + .25f).coerceAtMost(2f) },
                Modifier.semantics { contentDescription = more }, enabled = zoom < 2f) { Text("+", fontSize = 22.sp) }
        }
    }
    FilterChip(play, { play = !play }, {
        Text(if (play) t("Back to exploring", "Zurück zum Entdecken")
            else if (scene == 1) t("Place the ball", "Ball platzieren")
            else t("Find the word", "Wort finden"))
    })
    if (play) {
        key(scene) { SceneExercise(scene, words, zoom) }
        return
    }
    Surface(shape = MaterialTheme.shapes.large, color = paper) {
        Column {
            Row(Modifier.fillMaxWidth().background(teal).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text((if (scene == 0) "${selected+1}  ·  " else "") + word.tr,
                        color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(word.meaning(german), color = Color(0xffccf6e5))
                }
                CompositionLocalProvider(LocalContentColor provides Color.White) { Audio(word.tr) }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val width = maxWidth * zoom
                key(scene, zoom) {
                    Box(Modifier.horizontalScroll(rememberScrollState())) {
                        Box(Modifier.width(width)) {
                            when (scene) {
                                0 -> Body(words, selected) { selected = it }
                                1 -> Table(selected)
                                else -> Objects(scene - 2, words, selected) { selected = it }
                            }
                        }
                    }
                }
            }
        }
    }
    if (scene == 1) {
        words.forEachIndexed { i, w ->
            FilterChip(selected == i, { selected = i }, { Text(w.tr) })
        }
    }
    Button({ save(word, if (scene == 1) "Top ${word.tr}." else "Bu ${word.tr.key()}.") },
        Modifier.fillMaxWidth()) { Text(t("Save card", "Karte speichern") + " · " + word.tr) }
}

private val destinations = listOf("üstüne", "altına", "yanına", "arkasına", "önüne")

@Composable
fun Study.SceneExercise(scene: Int, words: List<Word>, zoom: Float) {
    var order by rememberSaveable { mutableStateOf(words.indices.shuffled().toIntArray()) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var score by rememberSaveable { mutableIntStateOf(0) }
    var attempt by rememberSaveable(step) { mutableIntStateOf(-1) }
    if (step == words.size) {
        Heading(t("First try", "Beim ersten Versuch") + " · $score / ${words.size}")
        Button({ order = words.indices.shuffled().toIntArray(); score = 0; step = 0 }) {
            Text(t("Play again", "Noch einmal"))
        }
        return
    }
    val target = order[step]
    val solved = attempt == target
    val instruction = if (scene == 1) "Topu masanın ${destinations[target]} koy."
        else "Bul · " + words[target].tr
    fun choose(i: Int) {
        if (attempt == target) return
        if (attempt == -1 && i == target) score++
        attempt = i
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Label("${step+1} / ${words.size}")
            Heading(instruction)
        }
        Audio(if (scene == 1) instruction else words[target].tr)
    }
    if (attempt >= 0) {
        AnswerFeedback(solved, (if (solved) t("Correct!", "Richtig!") else t("Try again", "Versuche es erneut")) +
            "  ·  " + words[attempt].meaning(german))
    }
    if (solved) Button({ step++ }, Modifier.fillMaxWidth()) { Text(t("Next", "Weiter")) }
    Surface(shape = MaterialTheme.shapes.large, color = paper) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = maxWidth * zoom
            Box(Modifier.horizontalScroll(rememberScrollState())) {
                Box(Modifier.width(width)) {
                    when (scene) {
                        0 -> Body(words, attempt, ::choose)
                        1 -> Table(attempt, if (solved) emptyList() else words.map { it.meaning(german) }, ::choose)
                        else -> Objects(scene - 2, words, attempt, ::choose)
                    }
                }
            }
        }
    }
}

package io.generalpawz.lingo

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val forest = Color(0xff07584d)
private val mint = Color(0xffbcf5dc)
private val gold = Color(0xffffd18a)

@Composable
fun Study.GrammarLesson(read: () -> Unit) {
    val topic = course.grammar[p.unit]
    val names = course.grammar.mapIndexed { i, item ->
        val done = (0..2).all { i*3 + it in p.grammarDone }
        "${i+1}  ·  ${title(item.title)}" + if (done) "  ✓" else ""
    }
    Picker(names[p.unit], names) { if (p.unit != it) update(p.copy(unit = it)) }
    key(p.unit) {
        ExampleCard(topic)
        RulePanel(topic)
        PracticeGrammar(topic, p.nextQuestion(p.unit)) { step, correct ->
            update(p.recordGrammar(p.unit*3 + step, correct))
        }
        val next = (p.unit + 1) % course.units.size
        Link(t("See it in a story", "Im Text entdecken"), course.units[p.unit].stories[topic.story][0]) {
            update(p.copy(story = p.unit*3 + topic.story, position = topic.position))
            read()
        }
        Link(t("Next topic", "Nächstes Thema"), names[next]) { update(p.copy(unit = next)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Study.ExampleCard(topic: GrammarTopic) {
    var active by rememberSaveable { mutableIntStateOf(0) }
    val example = topic.examples[active]
    Surface(color = forest, contentColor = Color.White, shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(t("COMPARE", "VERGLEICHE"), color = mint, fontWeight = FontWeight.Bold,
                fontSize = 12.sp, letterSpacing = 1.8.sp)
            topic.examples.forEachIndexed { index, item ->
                Surface(
                    onClick = { active = index }, shape = MaterialTheme.shapes.medium,
                    color = if (index == active) Color(0xff003e37) else Color.Transparent,
                    contentColor = Color.White,
                    border = BorderStroke(1.dp, if (index == active) mint else Color(0xff548e82))
                ) {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(buildAnnotatedString {
                                append(item.before)
                                withStyle(SpanStyle(color = gold, fontWeight = FontWeight.Bold)) { append(item.focus) }
                                append(item.after)
                            }, fontSize = 21.sp, lineHeight = 27.sp)
                            Text(title(item.translation), color = mint, style = MaterialTheme.typography.bodyMedium)
                        }
                        Audio(item.sentence)
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                example.parts.forEachIndexed { i, part ->
                    Column {
                        Text(part, fontWeight = FontWeight.Bold, color = gold, fontSize = 20.sp)
                        Text(example.gloss[if (german) 1 else 0][i], color = mint, fontSize = 13.sp)
                    }
                    if (i < example.parts.lastIndex) Text("+", color = mint, fontSize = 18.sp)
                }
            }
            HorizontalDivider(color = Color(0xff548e82))
            Text(title(topic.intro), lineHeight = 23.sp)
            TextButton({ save(example.card(), example.sentence) }, contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = mint)) {
                Icon(Icons.Rounded.BookmarkAdd, null)
                Spacer(Modifier.width(6.dp))
                Text(t("Save selected example", "Ausgewähltes Beispiel speichern"))
            }
        }
    }
}

@Composable
fun Study.RulePanel(topic: GrammarTopic) {
    var open by rememberSaveable { mutableStateOf(false) }
    Panel {
        Surface(onClick = { open = !open }, color = Color.Transparent) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoStories, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t("Why it works", "Warum ist das so?"), fontWeight = FontWeight.Bold)
                    Label(t("Rules, forms and pitfalls", "Regeln, Formen und Stolperfallen"))
                }
                Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    if (open) t("Collapse", "Einklappen") else t("Expand", "Ausklappen"))
            }
        }
        if (open) {
            Text(title(topic.detail), lineHeight = 24.sp)
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    topic.forms.forEach { Text(it, fontWeight = FontWeight.Medium) }
                }
            }
            Label(t("Watch for this", "Gut zu wissen"))
            Text(title(topic.note), lineHeight = 24.sp)
        }
    }
}

@Composable
fun Study.PracticeGrammar(topic: GrammarTopic, initial: Int, record: (Int, Boolean) -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(initial) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(t("YOUR TURN", "DU BIST DRAN"))
            Spacer(Modifier.weight(1f))
            Text("${step + 1} / ${topic.questions.size}", fontWeight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            topic.questions.indices.forEach { i ->
                val color = when {
                    p.unit*3 + i in p.grammarDone -> Color(0xff28ac78)
                    step == i -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
                Spacer(Modifier.weight(1f).height(5.dp).background(color, MaterialTheme.shapes.small))
            }
        }
        key(step) {
            val q = topic.questions[step]
            val focus = LocalFocusManager.current
            var typed by rememberSaveable { mutableStateOf("") }
            var useKeyboard by rememberSaveable { mutableStateOf(false) }
            var submitted by rememberSaveable { mutableStateOf("") }
            val solved = q.accepts(submitted)
            fun submit(value: String) {
                if (solved || value.isBlank()) return
                focus.clearFocus()
                submitted = value.trim()
                record(step, q.accepts(value))
            }
            Heading(if (solved) q.sentence else q.prompt)
            Text(title(q.translation))
            if (!solved) {
                TextButton({ useKeyboard = !useKeyboard }) {
                    Text(if (useKeyboard) t("Show choices", "Antworten anzeigen") else t("Type my answer", "Selbst eintippen"))
                }
            }
            if (useKeyboard) {
                OutlinedTextField(typed, { typed = it }, singleLine = true, enabled = !solved,
                    label = { Text(t("Fill the gap", "Lücke ausfüllen")) }, modifier = Modifier.fillMaxWidth())
                if (!solved) Button({ submit(typed) }, enabled = typed.isNotBlank()) { Text(t("Check", "Prüfen")) }
            } else {
                val options = rememberSaveable { ArrayList(q.options.shuffled()) }
                options.forEach { option ->
                    AnswerOption(option, q.accepts(option).takeIf { option == submitted }, !solved) { submit(option) }
                }
            }
            if (submitted.isNotBlank()) {
                AnswerFeedback(solved, if (solved) t("Correct!", "Richtig!") else t("Try again", "Versuche es erneut"))
                Text(title(q.why))
            }
            if (solved) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Audio(q.sentence)
                    TextButton({ save(Word(q.sentence, q.translation[0], q.translation[1]), q.sentence) }) {
                        Text(t("Save sentence", "Satz speichern"))
                    }
                }
                val next = (1..2).map { (step + it) % 3 }.firstOrNull { p.unit*3 + it !in p.grammarDone }
                if (next != null) {
                    Button({ step = next }, Modifier.fillMaxWidth()) { Text(t("Next question", "Nächste Frage")) }
                } else {
                    Label(t("All three forms practised", "Alle drei Formen geübt"))
                    OutlinedButton({ step = (step + 1) % 3 }) { Text(t("Practise again", "Noch einmal üben")) }
                }
            }
        }
    }
}

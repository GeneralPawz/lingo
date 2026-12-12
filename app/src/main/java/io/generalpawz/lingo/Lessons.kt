package io.generalpawz.lingo

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign

@Composable
fun AnswerOption(label: String, result: Boolean?, enabled: Boolean, onChoose: () -> Unit) {
    val fill = when (result) {
        true -> Color(0xff97efbb)
        false -> Color(0xffffd6cf)
        null -> Color.Transparent
    }
    val ink = when (result) {
        true -> Color(0xff073f29)
        false -> Color(0xff802018)
        null -> MaterialTheme.colorScheme.onSurface
    }
    OutlinedButton(
        onClick = onChoose, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).semantics {
            selected = result != null
        },
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(if (result == null) 1.dp else 2.dp, when (result) {
            true -> Color(0xff139859)
            false -> Color(0xffd45344)
            null -> MaterialTheme.colorScheme.outline
        }),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = fill, contentColor = ink,
            disabledContainerColor = fill, disabledContentColor = ink
        )
    ) {
        if (result != null) {
            Icon(if (result) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel, null, Modifier.size(26.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, textAlign = TextAlign.Center, fontWeight = if (result != null) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
fun AnswerFeedback(correct: Boolean, message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = if (correct) Color(0xff07623f) else Color(0xff922f24),
        contentColor = Color.White
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (correct) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel, null, Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Text(message, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}


@Composable
fun Picker(label: String, choices: List<String>, select: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ open = true }) { Text("$label  ▾") }
        DropdownMenu(open, { open = false }) {
            choices.forEachIndexed { index, name ->
                DropdownMenuItem({ Text(name) }, { open = false; select(index) })
            }
        }
    }
}

@Composable
fun Study.Entry(word: Word, example: String) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Heading(word.tr)
                Text(word.meaning(german))
            }
            Audio(word.tr)
        }
        if (word.parts.isNotBlank()) {
            Label(word.parts.replace("+", " + ").replace(">", " → "))
            val base = course.words[word.root.key()]
            Text(t("Stem", "Stamm") + " · " + word.root + (base?.let { " · " + it.meaning(german) } ?: ""))
        }
        Button({ save(word, example) }) {
            Text(if (p.savedForm(word) != null) t("Save example", "Beispiel speichern")
                 else t("Save card", "Karte speichern"))
        }
    }
}

@Composable
fun Study.UnitPicker(current: Int, select: (Int) -> Unit) {
    val names = course.units.mapIndexed { i, u -> "${i+1} · ${title(u.title)}" }
    Picker(names[current], names, select)
}

@Composable
fun Study.LessonQuestion(word: Word, options: List<Word>, onResult: (Boolean) -> Unit) {
    var answer by rememberSaveable(word.tr) { mutableStateOf("") }
    Label(t("Choose the meaning", "Wähle die Bedeutung"))
    options.forEach { option ->
        AnswerOption(option.meaning(german), (option == word).takeIf { answer == option.tr },
            enabled = answer != word.tr) {
            answer = option.tr
            onResult(option == word)
        }
    }
    if (answer.isNotBlank()) {
        AnswerFeedback(answer == word.tr, if (answer == word.tr)
            t("Correct!", "Richtig!") + "  " + word.tr + " · " + word.meaning(german)
            else t("Try again", "Versuche es erneut") + " · " + word.meaning(german))
    }
}

@Composable
fun Study.Learn(reviewLesson: Boolean, read: () -> Unit) {
    var mode by rememberSaveable { mutableIntStateOf(if (reviewLesson) 1 else 0) }
    val tabs = listOf(t("Grammar", "Grammatik"), t("Lessons", "Lektionen"), t("Words", "Wörter"))
    ScrollableTabRow(selectedTabIndex = mode, containerColor = Color.Transparent, edgePadding = 0.dp) {
        tabs.forEachIndexed { index, label ->
            Tab(mode == index, { mode = index }, text = { Text(label) })
        }
    }
    if (mode == 0) {
        GrammarLesson(read)
        return
    }
    UnitPicker(p.unit) { update(p.copy(unit = it)) }
    val unit = course.units[p.unit]
    if (mode == 2) {
        Dictionary(unit)
        return
    }
    unit.lessons.forEachIndexed { i, lesson ->
        val id = p.unit * 3 + i
        key(id) {
            Panel {
                Label("${i+1}   " + title(lesson) + if (id in p.completed) "   ✓" else "")
                Text(lesson[if (german) 3 else 2])
                val word = course.lookup(lesson[4])
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(lesson[4], Modifier.weight(1f))
                    Audio(lesson[4])
                }
                val seed = rememberSaveable { kotlin.random.Random.nextInt() }
                val options = remember(id, seed) {
                    val random = kotlin.random.Random(seed)
                    (unit.words.filter { it.en != word.en && it.de != word.de }
                        .shuffled(random).take(2) + word).shuffled(random)
                }
                LessonQuestion(word, options) { correct ->
                    update(if (correct) p.copy(completed = p.completed + id, weak = p.weak - id)
                        else p.copy(weak = p.weak + id, completed = p.completed - id))
                }
                if (word.parts.isNotBlank()) Label(word.parts)
                TextButton({ save(word, lesson[4]) }) { Text(t("Save card", "Karte speichern")) }
            }
        }
    }
    Button({
        update(p.copy(story = p.unit * 3, position = 0))
        read()
    }) { Text(t("Read stories", "Texte lesen")) }
    VocabularyPractice(unit)
}

@Composable
private fun Study.Dictionary(unit: Section) {
    Heading(t("Dictionary", "Wörterbuch"))
    var query by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(query, { query = it }, label = { Text("TR · EN · DE") }, singleLine = true)
    var selected by rememberSaveable(p.unit, query) { mutableStateOf("") }
    val results = remember(query, unit) { if (query.isBlank()) unit.words else course.search(query) }
    var limit by rememberSaveable(query, unit.title.first()) { mutableIntStateOf(30) }
    if (results.isEmpty()) Text(t("No matches", "Keine Treffer"))
    results.take(limit).forEach { w ->
        Link(w.tr, w.meaning(german)) { selected = if (selected == w.tr) "" else w.tr }
        if (selected == w.tr) {
            val example = course.units.asSequence().flatMap { it.stories.asSequence() }
                .map { it[0] }.firstOrNull { (" " + it.key().replace(Regex("[.!?,]"), "") + " ").contains(" " + w.tr.key() + " ") }
            Entry(w, example.orEmpty())
            if (w.parts.isNotBlank()) {
                course.words[w.root.key()]?.let { base ->
                    Link(t("See related forms", "Verwandte Formen") + " · " + base.tr) { query = base.tr }
                }
            }
        }
    }
    if (limit < results.size) TextButton({ limit += 30 }) { Text(t("Show more", "Mehr anzeigen")) }
}

@Composable
private fun Study.VocabularyPractice(unit: Section) {
    val questions = remember(unit) {
        unit.words.filter { it.tr != it.en && it.tr != it.de }.shuffled(kotlin.random.Random(p.unit)).take(30)
    }
    var step by rememberSaveable(p.unit) { mutableIntStateOf(-1) }
    var score by rememberSaveable(p.unit) { mutableIntStateOf(0) }
    var choice by rememberSaveable(p.unit, step) { mutableStateOf("") }
    if (step < 0 || step == questions.size) {
        if (step >= 0) Label("$score / ${questions.size}")
        OutlinedButton({ score = 0; step = 0 }) {
            Text(t("Vocabulary practice", "Wortschatz üben") + " · ${questions.size}")
        }
        return
    }
    val target = questions[step]
    val reverse = step % 2 == 1
    val options = remember(unit, step) {
        val random = kotlin.random.Random(step)
        val others = unit.words.filter { it.en != target.en && it.de != target.de }
            .distinctBy { it.en }.distinctBy { it.de }.shuffled(random).take(2)
        (others + target).shuffled(random)
    }
    Panel {
        Label("${step+1} / ${questions.size}")
        Heading(if (reverse) target.meaning(german) else target.tr)
        options.forEach { option ->
            AnswerOption(if (reverse) option.tr else option.meaning(german),
                (option == target).takeIf { choice == option.tr }, enabled = choice.isEmpty()) {
                if (choice.isNotEmpty()) return@AnswerOption
                choice = option.tr
                if (option == target) score++
            }
        }
        if (choice.isNotEmpty()) {
            AnswerFeedback(choice == target.tr, (if (choice == target.tr) t("Correct!", "Richtig!")
                else t("Correct answer", "Richtige Antwort")) + "  " + target.tr + " · " + target.meaning(german))
            Audio(target.tr)
            TextButton({ save(target, target.tr) }) { Text(t("Save card", "Karte speichern")) }
            Button({ step++ }) { Text(t("Next", "Weiter")) }
        }
    }
}

@Composable
fun Study.Placement(finish: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var start by rememberSaveable { mutableIntStateOf(-1) }
    Heading(t("Find my level", "Einstufungstest"))
    if (step == course.units.size) {
        val index = if (start < 0) step - 1 else start
        Text(t("Suggested unit", "Empfohlene Lektion") + " · " + title(course.units[index].title))
        Button({ update(p.copy(unit = index)); finish() }) { Text(t("Start", "Los")) }
    } else {
        Label("${step+1} / ${course.units.size}")
        val unit = course.units[step]
        val target = course.lookup(unit.lessons[1][4])
        Heading(target.tr)
        val options = remember(step) {
            (unit.words.filter { it.en != target.en && it.de != target.de }.shuffled().take(2) + target).shuffled()
        }
        options.forEach { option ->
            Link(option.meaning(german)) {
                if (option != target && start < 0) start = step
                step++
            }
        }
        TextButton(finish) { Text(t("Skip", "Überspringen")) }
    }
}

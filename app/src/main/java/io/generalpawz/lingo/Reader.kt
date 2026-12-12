package io.generalpawz.lingo

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.*


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Study.Reader(learn: () -> Unit) {
    val index = p.story / 3
    val unit = course.units[index]
    val story = unit.stories[p.story % 3]
    UnitPicker(index) { update(p.copy(story = it * 3, position = 0)) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        unit.stories.indices.forEach { i ->
            val id = index * 3 + i
            val description = t("Story ", "Text ") + (i+1) + if (id in p.read) t(", read", ", gelesen") else ""
            FilterChip(id == p.story, { update(p.copy(story = id, position = 0)) },
                modifier = Modifier.semantics { contentDescription = description },
                label = { Text("${i+1}" + if (id in p.read) " ✓" else "") })
        }
    }
    var gloss by rememberSaveable { mutableStateOf(false) }
    var translation by rememberSaveable { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(gloss, { gloss = !gloss }, { Text(t("Word hints", "Worttipps")) })
        FilterChip(translation, { translation = !translation }, { Text(t("Translation", "Übersetzung")) })
    }
    val tokens = story[0].split(" ")
    val known = remember(p.cards) { p.knownWords() }
    var highlight by rememberSaveable { mutableStateOf(true) }
    if (known.isNotEmpty()) {
        FilterChip(highlight, { highlight = !highlight }, {
            Text(t("✓ Known words", "✓ Bekannte Wörter"))
        })
    }
    val start = p.position.coerceIn(tokens.indices)
    val boundary = Regex("(?<=[.!?]) ")
    val sentences = story[0].split(boundary)
    val translations = story[if (german) 2 else 1].split(boundary)
    val sentenceIndex = tokens.take(start).count { it.last() in ".!?" }
    val sentence = sentences[sentenceIndex]
    val lastWord = (start..tokens.lastIndex).firstOrNull { tokens[it].last() in ".!?" } ?: tokens.lastIndex
    var end by rememberSaveable(p.story, start) { mutableIntStateOf(start) }
    var extend by rememberSaveable(p.story, start) { mutableStateOf(false) }
    fun clean(s: String) = s.trim { !it.isLetter() }
    Panel {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            tokens.forEachIndexed { i, token ->
                val word = course.contextual(clean(token), p.story)
                Surface(onClick = {
                    if (extend && i in start..lastWord) {
                        end = i
                    } else {
                        end = i
                        update(p.copy(position = i))
                    }
                    extend = false
                }, modifier = Modifier.semantics { selected = i in start..end }, shape = MaterialTheme.shapes.small,
                    color = if (i in start..end) MaterialTheme.colorScheme.secondaryContainer
                            else androidx.compose.ui.graphics.Color.Transparent) {
                    Column(Modifier.defaultMinSize(48.dp, 48.dp).padding(6.dp),
                        verticalArrangement = Arrangement.Center) {
                        val familiar = highlight && word.tr.key() in known
                        Text(if (familiar) "✓ $token" else token, style = MaterialTheme.typography.titleLarge,
                            color = if (familiar && i !in start..end) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                        if (gloss) Label(word.meaning(german))
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(sentence)
                if (translation) Text(translations[sentenceIndex])
            }
            Audio(sentence)
        }
        if (start < lastWord) {
            FilterChip(extend, { extend = !extend }, {
                Text(if (extend) t("Tap the last word", "Letztes Wort antippen")
                     else t("Select phrase", "Phrase auswählen"))
            })
        }
    }
    val phrase = tokens.slice(start..end.coerceIn(start, lastWord)).joinToString(" ") { clean(it) }
    val word = if (phrase == clean(sentence) && !course.hasMeaning(phrase,p.story)) Word(phrase,
        story[1].split(boundary)[sentenceIndex], story[2].split(boundary)[sentenceIndex])
        else course.contextual(phrase, p.story)
    if (' ' in phrase && phrase != clean(sentence) && !course.hasMeaning(phrase,p.story)) {
        Label(t("Word by word", "Wort für Wort"))
    }
    Entry(word, sentence)
    Label(t("Comprehension", "Textverständnis") + " · ${p.understood.size} / 36" +
        if (p.story in p.understood) "  ✓" else "")
    key(p.story) {
        val check = course.checks[p.story]
        StoryQuiz(check, sentences[check.sentence], translations[check.sentence]) {
            update(p.copy(understood = p.understood + p.story))
        }
    }
    val last = p.story == course.units.size * 3 - 1
    Button({
        val next = if (last) p.story else p.story + 1
        update(p.copy(read = p.read + p.story, story = next, position = 0, unit = next / 3))
        if (last) learn()
    }) { Text(if (last) t("Finish", "Fertig") else t("Mark read and continue", "Gelesen und weiter")) }
    Link(t("Explore the grammar", "Grammatik entdecken"), title(course.grammar[index].title)) {
        update(p.copy(unit = index))
        learn()
    }
}

@Composable
fun Study.StoryQuiz(check: StoryCheck, evidence: String, translation: String, onCorrect: () -> Unit) {
    var choice by rememberSaveable { mutableStateOf<Boolean?>(null) }
    Panel {
        Label(t("Does this match the story?", "Passt das zum Text?"))
        Text(title(check.claim), style = MaterialTheme.typography.titleMedium)
        listOf(true, false).forEach { option ->
            AnswerOption(if (option) t("True", "Richtig") else t("False", "Falsch"),
                (option == check.correct).takeIf { choice == option }, choice != check.correct) {
                choice = option
                if (option == check.correct) onCorrect()
            }
        }
        if (choice != null) {
            val correct = choice == check.correct
            AnswerFeedback(correct, if (correct) t("Correct!", "Richtig!") else t("Read this line again", "Lies diese Stelle noch einmal"))
            Text(evidence, style = MaterialTheme.typography.titleMedium)
            Text(translation)
            Audio(evidence)
        }
    }
}

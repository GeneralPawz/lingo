package io.generalpawz.lingo

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp


import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Study.Cards(due: List<Card>) {
    var group by rememberSaveable { mutableStateOf("") }
    val groups = p.cards.map { it.group }.filter { it.isNotBlank() }.distinct().sorted()
    val selected = group.takeIf { it in groups }.orEmpty()
    val active = p.cards.filter { !it.suspended && (selected.isEmpty() || it.group == selected) }
    val queue = due.filter { selected.isEmpty() || it.group == selected }
    var extra by rememberSaveable(selected) { mutableStateOf(false) }
    var index by rememberSaveable(selected) { mutableIntStateOf(0) }
    var format by rememberSaveable { mutableStateOf(Prompt.READ) }
    val labels = Prompt.entries.map { t(it.en, it.de) }
    Heading(t("Review", "Wiederholen") + " · ${queue.size}")
    if (groups.isNotEmpty()) {
        val all = t("All groups", "Alle Gruppen")
        Picker(selected.ifEmpty { all }, listOf(all) + groups) { group = if (it == 0) "" else groups[it-1] }
    }
    if (active.isNotEmpty()) {
        Picker(labels[format.ordinal], labels) { format = Prompt.entries[it] }
        FilterChip(extra, { extra = !extra; index = 0 },
            { Text(t("Free practice", "Freies Üben")) })
    }
    val current = if (extra && active.isNotEmpty()) active[index % active.size] else queue.firstOrNull()
    if (current == null) {
        Text(t("No cards due", "Keine Karten fällig"))
    } else key(current.id, extra, index, format, german) {
        if (extra) Label(t("Your schedule stays unchanged", "Dein Zeitplan bleibt unverändert"))
        ReviewPrompt(current, format) {
            if (extra) Button({ index++ }) { Text(t("Next card", "Nächste Karte")) }
            else {
                Label(t("How well did you remember?", "Wie gut konntest du dich erinnern?"))
                val grades = listOf(t("Again", "Nochmal"), t("Hard", "Schwer"), t("Good", "Gut"), t("Easy", "Einfach"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    grades.forEachIndexed { i, label ->
                        OutlinedButton({
                            update(p.put(current.review(i + 1, System.currentTimeMillis())))
                        }) { Text(label) }
                    }
                }
            }
        }
    }

    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    OutlinedButton({ editing = "" }) { Text(t("New card", "Neue Karte")) }
    if (editing == "") CardEditor(null) { editing = null }
    var show by rememberSaveable { mutableStateOf(false) }
    OutlinedButton({ show = !show }) {
        Text(t("Collection", "Sammlung") + " · ${p.cards.size} " + if (show) "▴" else "▾")
    }
    if (!show) return
    var query by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(query, { query = it }, label = { Text(t("Word or group", "Wort oder Gruppe")) })
    p.cards.filter { card ->
        (selected.isEmpty() || selected == card.group) && (card.tr.key().contains(query.key()) ||
            listOf(card.en, card.de, card.group).any { it.contains(query, true) })
    }.forEach { card ->
        key(card.id) {
            if (editing == card.id) CardEditor(card) { editing = null }
            else Panel {
                Label(listOf(card.group, card.tr).filter { it.isNotBlank() }.joinToString(" · "))
                Text(card.answer(german))
                Text("${card.history.size} " + t("reviews", "Wiederholungen"))
                card.examples.filter { it != card.tr }.forEach { Text(it) }
                FlowRow {
                    TextButton({ editing = card.id }) { Text(t("Edit", "Bearbeiten")) }
                    TextButton({ update(p.put(card.copy(suspended = !card.suspended))) }) {
                        Text(if (card.suspended) t("Resume", "Fortsetzen") else t("Suspend", "Pausieren"))
                    }
                }
            }
        }
    }
}

@Composable
private fun Study.CardEditor(card: Card?, close: () -> Unit) {
    var tr by rememberSaveable { mutableStateOf(card?.tr.orEmpty()) }
    var en by rememberSaveable { mutableStateOf(card?.en.orEmpty()) }
    var de by rememberSaveable { mutableStateOf(card?.de.orEmpty()) }
    var group by rememberSaveable { mutableStateOf(card?.group.orEmpty()) }
    Panel {
        OutlinedTextField(tr, { tr = it }, label = { Text("Türkçe") })
        OutlinedTextField(en, { en = it }, label = { Text("English") })
        OutlinedTextField(de, { de = it }, label = { Text("Deutsch") })
        OutlinedTextField(group, { group = it }, label = { Text(t("Group", "Gruppe")) })
        Button({
            val base = card ?: Card(UUID.randomUUID().toString(), tr, en, de)
            update(p.put(base.copy(tr = tr.trim(), en = en.trim(), de = de.trim(), group = group.trim())))
            close()
        }, enabled = tr.isNotBlank() && en.isNotBlank() && de.isNotBlank()) {
            Text(t("Save", "Speichern"))
        }
        TextButton(close) { Text(t("Cancel", "Abbrechen")) }
    }
}

enum class Prompt(val en: String, val de: String) {
    READ("Translate Turkish", "Türkisch übersetzen"),
    RECALL("Recall Turkish", "Türkisch abrufen"),
    TYPE("Write in Turkish", "Türkisch schreiben"),
    LISTEN("Listen and translate", "Hören und übersetzen"),
    DICTATE("Dictation", "Diktat"),
    PICK("Pick the meaning", "Bedeutung wählen")
}

@Composable
fun Study.ReviewPrompt(card: Card, format: Prompt, after: @Composable () -> Unit) {
    var reveal by rememberSaveable { mutableStateOf(false) }
    var typed by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf("") }
    val listening = format == Prompt.LISTEN || format == Prompt.DICTATE
    val fallback = listening && !OfflineVoice.current
    val write = format == Prompt.TYPE || format == Prompt.DICTATE
    val showTurkish = format == Prompt.READ || format == Prompt.PICK
    Panel {
        if (fallback) Text(t("No offline Turkish voice. Use the translation to recall the Turkish.",
            "Keine türkische Offline-Stimme. Nutze die Übersetzung als Hinweis."))
        if (listening && !fallback) {
            val speak = Speech.current
            Button({ speak(card.tr) }, Modifier.fillMaxWidth()) { Text(t("Play Turkish", "Türkisch abspielen")) }
        } else {
            Heading(if (showTurkish) card.tr else card.answer(german))
            if (showTurkish) Audio(card.tr)
        }
        if (format == Prompt.PICK) {
            val options = rememberSaveable {
                val wrong = course.words.values.map { it.meaning(german) }.distinct()
                    .filterNot { it.equals(card.answer(german), true) }.shuffled().take(2)
                ArrayList((wrong + card.answer(german)).shuffled())
            }
            options.forEach { option ->
                AnswerOption(option, (option == card.answer(german)).takeIf { picked == option }, !reveal) {
                    picked = option
                    reveal = true
                }
            }
        } else if (!reveal) {
            if (write) OutlinedTextField(typed, { typed = it }, label = { Text("Türkçe") }, modifier = Modifier.fillMaxWidth())
            Button({ reveal = true }) {
                Text(if (write && typed.isNotBlank()) t("Check", "Prüfen") else t("Show answer", "Antwort zeigen"))
            }
        }
        if (reveal) {
            if (typed.isNotBlank() || picked.isNotEmpty()) {
                val good = if (write) typed.key() == card.tr.key() else picked == card.answer(german)
                AnswerFeedback(good, if (good) t("Correct!", "Richtig!") else t("Correct answer", "Richtige Antwort"))
                if (write) Text(t("You wrote", "Deine Antwort") + " · " + typed)
            }
            if (!showTurkish) { Heading(card.tr); Audio(card.tr) }
            if (showTurkish || listening && !fallback) Heading(card.answer(german))
            card.examples.filter { it != card.tr }.forEach { Text(it) }
            after()
        }
    }
}

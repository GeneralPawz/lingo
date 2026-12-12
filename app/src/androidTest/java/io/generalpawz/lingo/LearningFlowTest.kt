package io.generalpawz.lingo

import android.net.Uri
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.Assert.*
import java.io.File

/**
 * This suite edits state only in the isolated -PlingoQa=true package.
 * Run twice with -e language en and -e language de.
 */
class LearningFlowTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private lateinit var study: Study
    private val de = InstrumentationRegistry.getArguments().getString("language") == "de"

    @Before fun isolate() {
        Assume.assumeTrue(ui.activity.packageName == "io.generalpawz.lingo.qa")
        study = ui.runOnUiThread { ViewModelProvider(ui.activity)[Study::class.java] }
        ui.waitUntil(10000) { study.ready }
        ui.runOnIdle {
            study.choose(de)
            study.update(Progress())
        }
    }

    private fun render(scale: Float = 1f, dark: Boolean = de, content: @Composable Study.() -> Unit) {
        ui.runOnUiThread {
            ui.activity.setContent {
                val density = Density(LocalDensity.current.density, scale)
                CompositionLocalProvider(LocalDensity provides density) {
                    MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                        Surface(Modifier.width(320.dp).fillMaxHeight()) { study.content() }
                    }
                }
            }
        }
        ui.waitForIdle()
    }

    private fun node(en: String, german: String = en) = ui.onNodeWithText(study.t(en, german))
    private fun click(en: String, german: String = en) = node(en, german).performScrollTo().performClick()

    @Test fun destinationsWithLargeFonts() {
        render(1.7f) { App() }
        val screens = listOf("Learn" to "Lernen", "Read" to "Lesen", "Explore" to "Bilder",
            "Cards" to "Karten", "Home" to "Start")
        screens.forEach { (en, german) ->
            node(en, german).performScrollTo().assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp).performClick().assertIsSelected()
        }
        ui.onNodeWithContentDescription(study.t("Switch to German", "Auf Englisch wechseln"))
            .performClick()
        ui.runOnIdle { assertEquals(!de, study.german) }
    }

    @Test fun readerTogglesRangeAndResume() {
        render { App() }
        node("Read", "Lesen").performClick()
        click("Word hints", "Worttipps")
        val hint = ui.onNode(hasText(study.t("good morning", "guten Morgen")) and hasClickAction())
        hint.assertExists()
        click("Translation", "Übersetzung")
        node("Good morning!", "Guten Morgen!").assertExists()
        click("Word hints", "Worttipps")
        hint.assertDoesNotExist()
        node("Good morning!", "Guten Morgen!").assertExists()
        click("Ben")
        click("Save card", "Karte speichern")
        click("Select phrase", "Phrase auswählen")
        click("Ece.")
        click("Save card", "Karte speichern")
        ui.runOnIdle {
            assertEquals(1, study.p.position)
            assertEquals(setOf("Ben", "Ben Ece"), study.p.cards.map { it.tr }.toSet())
            assertTrue(study.p.cards.all { c -> c.examples.any { "Ben Ece." in it } })
            study.choose(!de)
        }
        click("Cards","Karten")
        click("Read","Lesen")
        ui.onNode(hasText("Ben") and hasClickAction()).assertIsSelected()
        ui.runOnIdle { assertEquals(2, study.p.cards.size) }
    }

    @Test fun allSceneTargetsAtTwoScales() {
        val scene = mutableIntStateOf(0)
        val zoom = mutableFloatStateOf(1f)
        render {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                key(scene.intValue, zoom.floatValue) {
                    SceneExercise(scene.intValue, course.scenes[scene.intValue].words, zoom.floatValue)
                }
            }
        }
        for (i in study.course.scenes.indices) {
            for (scale in listOf(1f, 1.5f)) {
                ui.runOnIdle { scene.intValue = i; zoom.floatValue = scale }
                val bounds = study.course.scenes[i].words.map { w ->
                    val label = if (i == 1) w.meaning(de) else w.tr
                    val target = ui.onNodeWithContentDescription(label)
                    target.assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                    target.getUnclippedBoundsInRoot()
                }
                for ((j, a) in bounds.withIndex()) for (b in bounds.drop(j+1)) {
                    assertTrue("Overlapping targets in scene $i at $scale: $a and $b",
                        a.right <= b.left || b.right <= a.left || a.bottom <= b.top || b.bottom <= a.top)
                }
            }
        }
    }

    @Test fun flashcardFormatsAndGroupEditing() {
        val format = mutableStateOf(Prompt.READ)
        val card = Card("sample","ışık","light","Licht")
        var accepted = 0
        render {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                key(format.value) {
                    ReviewPrompt(card, format.value) { Button({ accepted++ }) { Text("OK") } }
                }
            }
        }
        for (mode in Prompt.entries) {
            ui.runOnIdle { format.value = mode }
            when (mode) {
                Prompt.DICTATE, Prompt.TYPE -> {
                    ui.onNode(hasSetTextAction()).performTextInput("IŞIK")
                    click("Check","Prüfen")
                    node("Correct!","Richtig!").assertExists()
                }
                Prompt.PICK -> click("light","Licht")
                else -> click("Show answer","Antwort zeigen")
            }
            click("OK")
        }
        ui.runOnIdle { assertEquals(6, accepted) }
        render { App() }
        click("Cards","Karten")
        click("New card","Neue Karte")
        listOf("ışık", "light", "Licht", "A1").forEachIndexed { i, value ->
            ui.onAllNodes(hasSetTextAction())[i].performScrollTo().performTextInput(value)
        }
        click("Save","Speichern")
        ui.runOnIdle { assertEquals("A1", study.p.cards.single().group) }
        ui.onNodeWithText(study.t("Collection","Sammlung"),substring=true).performScrollTo().performClick()
        click("Suspend","Pausieren")
        ui.runOnIdle { assertTrue(study.p.cards.single().suspended) }
        click("Resume","Fortsetzen")
        click("Edit","Bearbeiten")
        ui.onNodeWithText("A1",substring=false).performTextReplacement("A2")
        click("Save","Speichern")
        ui.runOnIdle { assertEquals("A2", study.p.cards.single().group) }
    }

    @Test fun optionalPlacementAndFirstMiss() {
        var skipped = false
        render { Column(Modifier.verticalScroll(rememberScrollState())) { Placement { skipped = true } } }
        click("Skip", "Überspringen")
        ui.runOnIdle { assertTrue(skipped) }
        for ((i, unit) in study.course.units.withIndex()) {
            val answer = study.course.lookup(unit.lessons[1][4]).meaning(de)
            if (i == 2) {
                val options = ui.onAllNodes(hasClickAction() and !hasText(answer) and
                    !hasText(study.t("Skip","Überspringen")))
                options[0].performScrollTo().performClick()
            } else ui.onNode(hasText(answer) and hasClickAction()).performScrollTo().performClick()
        }
        click("Start","Los")
        ui.runOnIdle { assertEquals(2, study.p.unit) }
    }

    @Test fun saveExamplesFromGrammarLessonsAndScenes() {
        render { App() }
        click("Learn","Lernen")
        click("Save selected example","Ausgewähltes Beispiel speichern")
        ui.runOnIdle { assertEquals("Bu çay mı?", study.p.cards.single().tr) }
        click("Lessons","Lektionen")
        ui.onAllNodesWithText(study.t("Save card","Karte speichern"))[0].performScrollTo().performClick()
        ui.runOnIdle { assertEquals("çay", study.p.cards.first().tr.key()) }
        click("Explore","Bilder")
        ui.onNodeWithText(study.t("Save card","Karte speichern"), substring = true).performScrollTo().performClick()
        ui.runOnIdle {
            assertEquals(3, study.p.cards.size)
            assertTrue(study.p.cards.all { it.examples.isNotEmpty() })
        }
    }

    @Test fun realStoryLinkAndGrammarRetry() {
        render { App() }
        click("Study grammar", "Grammatik lernen")
        ui.onNode(hasText("mı") and hasClickAction()).performScrollTo().performClick()
        ui.runOnIdle { assertTrue(0 in study.p.grammarRetry) }
        click("mu")
        ui.runOnIdle { assertTrue(0 in study.p.grammarDone) }
        click("See it in a story", "Im Text entdecken")
        ui.runOnIdle {
            assertEquals(1,study.p.story)
            assertEquals(2,study.p.position)
        }
        ui.onNode(hasText("mı?") and hasClickAction()).assertIsSelected()
    }

    @Test fun fileRoundTripAndInvalidInput() {
        val file = File(ui.activity.cacheDir, "qa-progress.json")
        val uri = Uri.fromFile(file)
        val sample = Progress(unit = 5, story = 3, position = 1, grammarRetry = setOf(7))
            .put(Card("ev","ev","house","Haus").review(4,DAY))
        try {
            ui.runOnIdle { study.update(sample); study.transfer(uri,false) }
            ui.waitUntil(5000) { file.exists() && runCatching { parseBackup(file.readText()).progress == sample }.getOrDefault(false) }
            ui.runOnIdle { study.choose(!de); study.update(Progress()); study.transfer(uri,true) }
            ui.waitUntil(5000) { study.german == de && study.p == sample }
            file.writeText("{invalid")
            val job = ui.runOnIdle { study.transfer(uri,true) }
            ui.waitUntil(5000) { job.isCompleted }
            ui.runOnIdle { assertEquals(sample, study.p); assertEquals(de, study.german) }
        } finally { file.delete() }
    }
}

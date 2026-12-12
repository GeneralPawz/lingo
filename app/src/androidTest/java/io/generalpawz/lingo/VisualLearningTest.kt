package io.generalpawz.lingo

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class VisualLearningTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    // Use real course content without changing learner progress.
    private fun render(block: @Composable Study.() -> Unit): Study {
        val study = ui.runOnUiThread { ViewModelProvider(ui.activity)[Study::class.java] }
        ui.waitUntil(10000) { study.ready }
        ui.runOnUiThread {
            ui.activity.setContent {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.systemBarsPadding().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) { study.block() }
                    }
                }
            }
        }
        ui.waitForIdle()
        return study
    }

    @Test fun retryThenConfirmAndLockCorrectChoice() {
        val results = mutableListOf<Boolean>()
        val study = render {
            val words = listOf("tamam", "çay", "iyi geceler").map { course.lookup(it) }
            Panel { LessonQuestion(words[1], words) { results.add(it) } }
        }
        val wrong = ui.onNodeWithText(study.course.lookup("tamam").meaning(study.german))
        val tea = ui.onNodeWithText(study.course.lookup("çay").meaning(study.german))
        wrong.performClick().assertIsSelected()
        ui.onNodeWithText(study.t("Try again", "Versuche es erneut"), substring = true).assertExists()
        tea.performClick().assertIsSelected().assertIsNotEnabled()
        wrong.assertIsNotSelected().assertIsNotEnabled()
        ui.onNodeWithText(study.t("Correct!", "Richtig!"), substring = true).assertExists()
        assertEquals(listOf(false, true), results)
    }

    @Test fun bodyMarkersFollowSelectionAndZoom() {
        val study = render { Explore() }
        val eye = study.course.scenes.first().words[4]
        val marker = ui.onNodeWithContentDescription(eye.tr)
        marker.performClick().assertIsSelected()
        ui.onNodeWithText(eye.meaning(study.german)).assertExists()
        ui.onNodeWithText("+").performClick()
        ui.onNodeWithText("125 %").assertExists()
        marker.assertIsSelected()
    }

    @Test fun grammarExplainsAndAcceptsTypedCorrection() {
        val answers = mutableListOf<Boolean>()
        val study = render {
            PracticeGrammar(course.grammar.first(), 0) { _, good -> answers.add(good) }
        }
        ui.onNodeWithText("mi").performClick()
        ui.onNodeWithText(study.title(study.course.grammar.first().questions.first().why)).assertExists()
        ui.onNodeWithText(study.t("Type my answer", "Selbst eintippen")).performClick()
        ui.onNode(hasSetTextAction()).performTextInput("mu")
        ui.onNodeWithText(study.t("Check", "Prüfen")).performClick()
        ui.onNodeWithText("Bu su mu?").assertExists()
        assertEquals(listOf(false, true), answers)
    }

    @Test fun grammarReferenceExpandsAndCollapses() {
        val study = render { RulePanel(course.grammar[1]) }
        val title = ui.onNodeWithText(study.t("Why it works", "Warum ist das so?"))
        val form = ui.onNodeWithText("ben → öğrenciyim")
        form.assertDoesNotExist()
        title.performClick()
        form.assertExists()
        title.performClick()
        form.assertDoesNotExist()
    }

    @Test fun wrongStoryAnswerShowsEvidenceAndLetsYouRetry() {
        var correct = 0
        val study = render {
            StoryQuiz(course.checks.first(), "Ben Ece.", "Ece") { correct++ }
        }
        ui.onNodeWithText(study.t("False","Falsch")).performClick()
        ui.onNodeWithText("Ben Ece.").assertExists()
        assertEquals(0, correct)
        ui.onNodeWithText(study.t("True","Richtig")).performClick().assertIsNotEnabled()
        assertEquals(1, correct)
    }

    @Test fun missingVoiceStillAllowsDictationPracticeFromTranslation() {
        val study = render {
            ReviewPrompt(Card("çay","çay","tea","Tee"), Prompt.DICTATE) {}
        }
        ui.onNodeWithText(study.t("tea","Tee")).assertExists()
        ui.onNode(hasSetTextAction()).performTextInput("ÇAY")
        ui.onNodeWithText(study.t("Check","Prüfen")).performClick()
        ui.onNodeWithText(study.t("Correct!","Richtig!")).assertExists()
    }

    @Test fun tablePositionsAcceptTheTurkishInstruction() {
        val study = render { SceneExercise(1, course.scenes[1].words, 1f) }
        val suffixes = listOf("üstüne","altına","yanına","arkasına","önüne")
        val index = suffixes.indices.single {
            ui.onAllNodesWithText("Topu masanın ${suffixes[it]} koy.").fetchSemanticsNodes().isNotEmpty()
        }
        val word = study.course.scenes[1].words[index]
        ui.onNodeWithContentDescription(word.meaning(study.german)).performClick()
        ui.onNodeWithText(study.t("Next","Weiter")).performClick()
        ui.onNodeWithText("2 / 5").assertExists()
    }
}

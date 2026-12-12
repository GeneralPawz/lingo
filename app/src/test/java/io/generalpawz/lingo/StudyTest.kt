package io.generalpawz.lingo

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class StudyTest {
    @Test fun relatedWordFormsKeepIndependentSchedulesAcrossUpgrade() {
        val old = Card("gel", "geldim", "I came", "ich kam").review(4,DAY)
        val past = Word("geldim","I came","ich kam","gel+di+m")
        val present = Word("geliyor","is coming","kommt","gel+iyor")
        val state = Progress().put(old).saveForm(past,"Eve geldim.").saveForm(present,"Ali geliyor.")
        assertEquals(2, state.cards.size)
        assertEquals(old.memory, state.savedForm(past)?.memory)
        assertEquals(Memory(), state.savedForm(present)?.memory)
        assertEquals(state, state.saveForm(present,"Ali geliyor."))
    }
    @Test fun grammarResumesRetriesAndReadsOldBackups() {
        val old = parseBackup("""{"version":1,"german":true,"progress":{"unit":1,"completed":[3]}}""")
        val original = old.progress
        assertTrue(original.grammarDone.isEmpty())
        val retry = original.recordGrammar(4, false).copy(unit = 7)
        assertEquals(1, retry.nextGrammarUnit())
        assertEquals(1, retry.nextQuestion(1))
        val finished = retry.copy(unit = 1).recordGrammar(3,true).recordGrammar(4,true).recordGrammar(5,true)
        assertEquals(2, finished.nextGrammarUnit())
        assertEquals(setOf(3), finished.completed)
        assertTrue(finished.grammarRetry.isEmpty())
        assertEquals(finished, parseBackup(codec.encodeToString(old.copy(progress = finished))).progress)
        assertThrows(IllegalArgumentException::class.java) {
            parseBackup(codec.encodeToString(old.copy(progress = finished.recordGrammar(36,true))))
        }
    }

    @Test fun grammarChecksTurkishKeyboardInput() {
        val question = GrammarQuestion("Çocuk___ parkta.", listOf("lar","ler","lur"), emptyList(), emptyList())
        assertEquals("Çocuklar parkta.", question.sentence)
        assertTrue(question.accepts(" LAR "))
        assertFalse(question.accepts("ler"))
        val particle = question.copy(options = listOf("mı","mi","mu"))
        assertTrue(particle.accepts("MI"))
        assertFalse(particle.accepts("Mİ"))
    }

    private val card = Card("ev", "ev", "house", "Haus")

    @Test fun readerHighlightsOnlyLastGoodOrEasyReview() {
        val good = card.review(3, DAY)
        assertTrue(Progress().put(card).knownWords().isEmpty())
        assertEquals(setOf("ev"), Progress().put(good).knownWords())
        assertTrue(Progress().put(good.review(1, DAY*5)).knownWords().isEmpty())
        val state = Progress(understood = setOf(0,35)).put(good)
        assertEquals(state, parseBackup(codec.encodeToString(Backup(1,false,state))).progress)
    }

    @Test fun rejectsContradictoryBackupHistoryAndProgress() {
        val graded = card.review(4,DAY)
        listOf(Progress(understood = setOf(36)), Progress(weak=setOf(1),completed=setOf(1)),
            Progress().put(graded.copy(history = emptyList())),
            Progress().put(graded.copy(memory = Memory()))).forEach {
            assertThrows(IllegalArgumentException::class.java) {
                parseBackup(codec.encodeToString(Backup(1,true,it)))
            }
        }
    }

    @Test fun initialGradesAndLapse() {
        val graded = (1..4).map { card.review(it, DAY) }
        assertEquals(listOf(600000L, DAY, 4*DAY, 14*DAY), graded.map { it.memory.due - DAY })
        val good = graded[2]
        val lapse = good.review(1, good.memory.due)
        assertTrue(lapse.memory.stability < good.memory.stability)
        assertEquals(good.memory.due + 600000L, lapse.memory.due)
        assertEquals(listOf(3, 1), lapse.history.map { it.grade })
        assertThrows(IllegalArgumentException::class.java) { card.review(0, DAY) }
    }

    @Test fun backupPreservesBothLanguagesAndHistory() {
        val reviewed = card.review(4, DAY)
        val state = Progress(unit = 3, story = 10, position = 1, read = setOf(0,1))
            .put(card).put(reviewed)
        val backup = Backup(1, true, state)
        val restored = parseBackup(codec.encodeToString(backup))
        assertEquals(backup, restored)
        assertEquals("Haus", restored.progress.cards.single().answer(true))
        assertEquals("house", restored.progress.cards.single().answer(false))
    }

    @Test fun rejectsInvalidBackups() {
        val valid = Backup(1, false, Progress())
        listOf(valid.copy(version = 2), valid.copy(progress = Progress(story = 36)),
            valid.copy(progress = Progress(cards = listOf(card, card))),
            valid.copy(progress = Progress().put(card.copy(history = listOf(Review(DAY, 5)))))
        ).forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java) { parseBackup(codec.encodeToString(invalid)) }
        }
        assertThrows(IllegalArgumentException::class.java) { parseBackup("{") }
    }

    @Test fun turkishCaseAndInflections() {
        assertEquals("ışık", "IŞIK".key())
        assertEquals("iyi", "İYİ".key())
        assertEquals("git", Word("gidiyorum", "I go", "ich gehe", "git>gid+iyor+um").root)
    }
}

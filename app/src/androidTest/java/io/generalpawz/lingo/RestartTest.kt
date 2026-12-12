package io.generalpawz.lingo

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.Assert.*
import java.io.File

/**
 * Run write and read as separate am instrument invocations, with the target
 * process stopped in between. Never seeds the developer or production package.
 */
class RestartTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun persistedSnapshot() {
        val args = InstrumentationRegistry.getArguments()
        val phase = args.getString("phase") ?: return
        assertEquals("io.generalpawz.lingo.qa", ui.activity.packageName)
        val german = args.getString("language") == "de"
        val state = Progress(unit = 3, story = 11, position = 1, weak = setOf(3),
            grammarRetry = setOf(9), understood = setOf(0))
            .put(Card("ev","ev","house","Haus").review(4,DAY))
        val study = ui.runOnUiThread { ViewModelProvider(ui.activity)[Study::class.java] }
        ui.waitUntil(10000) { study.ready }
        if (phase == "write") {
            val file = File(ui.activity.cacheDir,"qa-restart.json")
            file.writeText(codec.encodeToString(Backup.serializer(),Backup(1,german,state)))
            val job = ui.runOnIdle { study.transfer(android.net.Uri.fromFile(file),true) }
            ui.waitUntil(10000) { job.isCompleted }
            file.delete()
            val db = androidx.room.Room.databaseBuilder(ui.activity, StudyDB::class.java, "study.db").build()
            try {
                ui.waitUntil(10000) {
                    kotlinx.coroutines.runBlocking { db.state().load() }?.let {
                        codec.decodeFromString<Progress>(it) == state
                    } == true
                }
            } finally { db.close() }
        } else assertEquals("read", phase)
        assertFalse(study.first)
        assertEquals(german, study.german)
        assertEquals(state, study.p)
        assertEquals(3, study.p.nextGrammarUnit())
        assertEquals(0, study.p.nextQuestion(3))
    }
}

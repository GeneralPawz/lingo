package io.generalpawz.lingo

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class OfflineTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun bundledCourseHasBilingualExamples() {
        val course = Course(context.assets.open("tr.json").bufferedReader().use { it.readText() })
        assertEquals(12, course.units.size)
        assertEquals(36, course.checks.size)
        assertTrue(course.units.all { it.words.distinct().size >= 50 })
        assertEquals("İyi", course.search("İYİ").first().tr)
        assertEquals("mı", course.search("MI").first().tr)
        assertTrue(course.search("Ankara'ya").any { it.tr == "Ankara’ya" })
        assertTrue(course.search("git").any { it.tr == "gidiyorum" })
        assertTrue(course.words.values.all { it.root.key() in course.words })
        assertEquals("she",course.contextual("O",4).en)
        assertEquals("Ärztin",course.contextual("doktor",12).de)
        assertEquals("wie viel",course.contextual("ne kadar",20).de)
        assertEquals("kommen",course.words.getValue(course.contextual("geliyor",16).root).de)
        assertEquals(12, course.grammar.size)
        course.grammar.forEach { topic ->
            assertEquals(2, topic.examples.size)
            assertEquals(3, topic.questions.size)
            for (example in topic.examples) {
                assertEquals(example.focus.replace(" ", ""), example.parts.joinToString(""))
                assertEquals(example.parts.size, example.gloss[0].size)
                assertEquals(example.parts.size, example.gloss[1].size)
                assertTrue(example.card().en.isNotBlank() && example.card().de.isNotBlank())
            }
        }
        assertEquals(8, course.scenes.size)
        assertEquals("goodbye (to someone staying)", course.lookup("Hoşça kal").en)
        assertEquals("guten Abend", course.lookup("İYİ AKŞAMLAR").de)
        assertEquals("git", course.lookup("gidiyorum").root)
        course.units.forEach { unit ->
            unit.lessons.forEach { lesson ->
                val word = course.lookup(lesson[4])
                assertTrue(word.en.isNotBlank() && word.de.isNotBlank())
            }
        }
        assertThrows(IllegalArgumentException::class.java) { Course("""{"version":2}""") }
    }

    @Test fun reviewSurvivesReopeningDatabase() = runBlocking {
        val name = "test-${UUID.randomUUID()}.db"
        fun open() = Room.databaseBuilder(context, StudyDB::class.java, name).build()
        val progress = Progress(story = 4, position = 1).put(
            Card("çay", "çay", "tea", "Tee", listOf("Çay mı?")).review(3, DAY)
        )
        try {
            val first = open()
            try {
                first.state().save(Snapshot(content = codec.encodeToString(progress)))
            } finally { first.close() }
            val second = open()
            try {
                val json = requireNotNull(second.state().load())
                assertEquals(progress, codec.decodeFromString<Progress>(json))
            } finally { second.close() }
        } finally { context.deleteDatabase(name) }
    }
}

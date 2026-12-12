package io.generalpawz.lingo

import android.app.Application
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.*
import kotlinx.serialization.json.Json

@Serializable
data class Review(val at: Long, val grade: Int)
@Serializable
data class Card(val id: String, val tr: String, val en: String, val de: String,
                val examples: List<String> = emptyList(), val group: String = "",
                val suspended: Boolean = false, val memory: Memory = Memory(),
                val history: List<Review> = emptyList()) {
    fun answer(german: Boolean) = if (german) de else en
    fun review(g: Int, now: Long) = copy(memory=memory.grade(g,now), history=history+Review(now,g))
}
@Serializable
data class Progress(val cards: List<Card> = emptyList(), val unit: Int = 0, val story: Int = 0,
                    val position: Int = 0, val completed: Set<Int> = emptySet(),
                    val weak: Set<Int> = emptySet(), val read: Set<Int> = emptySet(),
                    val grammarDone: Set<Int> = emptySet(), val grammarRetry: Set<Int> = emptySet(),
                    val understood: Set<Int> = emptySet()) {
    fun knownWords() = cards.filter { (it.history.lastOrNull()?.grade ?: 0) >= 3 }
        .map { it.tr.key() }.toSet()
    // Older versions keyed cards by stem. Keep the existing ID and schedule
    // when the learner saves that same form again, but separate other forms.
    fun savedForm(word: Word) = cards.firstOrNull {
        (it.id == word.root || it.id.startsWith("tr:")) && it.tr.key() == word.tr.key()
    }
    fun saveForm(word: Word, context: String): Progress {
        val example = listOf(word.tr, context).filter { it.isNotBlank() }.distinct().joinToString(" · ")
        val card = savedForm(word) ?: Card("tr:" + java.util.UUID.randomUUID(), word.tr, word.en, word.de)
        return put(card.copy(examples = (card.examples + example).distinct()))
    }
    fun recordGrammar(id: Int, correct: Boolean) = if (correct)
        copy(grammarDone = grammarDone + id, grammarRetry = grammarRetry - id)
    else copy(grammarRetry = grammarRetry + id, grammarDone = grammarDone - id)
    fun put(card: Card) = copy(cards=listOf(card)+cards.filterNot { it.id==card.id })
}
@Serializable
data class Backup(val version: Int, val german: Boolean, val progress: Progress)
val codec = Json { encodeDefaults = true }
fun parseBackup(text: String): Backup {
    val b = codec.decodeFromString<Backup>(text)
    with(b.progress) {
        require(b.version == 1 && unit in 0..11 && story in 0..35 && position>=0)
        require((completed+weak+read+grammarDone+grammarRetry+understood).all { it in 0..35 })
        require(grammarDone.intersect(grammarRetry).isEmpty() && completed.intersect(weak).isEmpty())
        require(cards.distinctBy { it.id }.size==cards.size)
        cards.forEach {
            require(it.id.isNotBlank() && it.tr.isNotBlank() && it.en.isNotBlank() && it.de.isNotBlank())
            require(it.memory.stability in 0.0..36500.0 && it.memory.difficulty in 0.0..10.0)
            require(it.memory.last>=0 && it.memory.due>=0 && it.history.all { h -> h.grade in 1..4 && h.at>=0 })
            if (it.history.isEmpty()) require(it.memory == Memory())
            else {
                require(it.memory.stability > 0 && it.memory.difficulty >= 1)
                require(it.memory.last == it.history.last().at && it.memory.due >= it.memory.last)
            }
        }
    }
    return b
}
@Entity data class Snapshot(@PrimaryKey val id: Int = 1, val content: String)
@Dao interface StateDao {
    @Query("SELECT content FROM Snapshot WHERE id=1") suspend fun load(): String?
    @Upsert suspend fun save(snapshot: Snapshot)
}
@Database(entities=[Snapshot::class], version=1)
abstract class StudyDB: RoomDatabase() { abstract fun state(): StateDao }
private val Context.settings by preferencesDataStore("settings")
class Study(private val app: Application): AndroidViewModel(app) {
    private val dao = Room.databaseBuilder(app, StudyDB::class.java,"study.db").build().state()
    private val language = booleanPreferencesKey("german")
    lateinit var course: Course
    var ready by mutableStateOf(false)
    var german by mutableStateOf(false)
        private set
    var first by mutableStateOf(false)
    var p by mutableStateOf(Progress())
        private set
    private val lock = Mutex()
    init {
        viewModelScope.launch {
            course = withContext(Dispatchers.IO) { Course(app.assets.open("tr.json").bufferedReader().use { it.readText() }) }
            val saved = app.settings.data.first()[language]
            first = saved==null
            german = saved ?: (java.util.Locale.getDefault().language=="de")
            dao.load()?.let { p=codec.decodeFromString<Progress>(it) }
            ready=true
        }
    }
    fun t(en: String,de: String) = if(german) de else en
    fun title(pair: List<String>) = pair[if(german) 1 else 0]
    fun say(en: String,de: String) = Toast.makeText(app,t(en,de),Toast.LENGTH_SHORT).show()
    fun choose(de: Boolean) {
        german=de
        first=false
        viewModelScope.launch { app.settings.edit { it[language]=de } }
    }
    fun update(next: Progress) {
        p=next
        viewModelScope.launch {
            lock.withLock {
                val current=p
                dao.save(Snapshot(content=withContext(Dispatchers.Default) { codec.encodeToString(current) }))
            }
        }
    }
    fun save(w: Word, context: String) {
        update(p.saveForm(w, context))
        say("Saved to cards","Gespeichert")
    }
    fun transfer(uri: Uri, restore: Boolean): Job =
        viewModelScope.launch {
            val current=Backup(1,german,p)
            try {
                val result=withContext(Dispatchers.IO) {
                    if(restore) {
                        val input=requireNotNull(app.contentResolver.openInputStream(uri))
                        input.bufferedReader().use { parseBackup(it.readText()) }.also {
                            val state = it.progress
                            val story = course.units[state.story/3].stories[state.story%3][0]
                            require(state.position in story.split(" ").indices)
                        }
                    } else {
                        requireNotNull(app.contentResolver.openOutputStream(uri,"wt")).bufferedWriter()
                            .use { it.write(codec.encodeToString(current)) }
                        null
                    }
                }
                result?.let { update(it.progress); choose(it.german) }
                say("Done","Fertig")
            } catch(e: Exception) { say("Could not process file","Dateifehler") }
        }
}

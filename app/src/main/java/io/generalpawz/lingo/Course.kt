package io.generalpawz.lingo

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

val turkish = Locale.forLanguageTag("tr-TR")
fun String.key() = trim().replace('\'', '’').lowercase(turkish)
@kotlinx.serialization.Serializable
data class StoryCheck(val correct: Boolean, val sentence: Int, val claim: List<String>)
fun JSONArray.strings() = List(length()) { getString(it) }
fun <T> JSONArray.rows(read: (JSONObject) -> T) = List(length()) { read(getJSONObject(it)) }
data class Word(val tr: String, val en: String, val de: String, val parts: String = "") {
    val root get() = parts.substringBefore("+").substringBefore(">").ifBlank { tr.key() }
    fun meaning(german: Boolean) = if (german) de else en
}
data class Section(val title: List<String>, val words: List<Word>,
                   val lessons: List<List<String>>, val stories: List<List<String>>)
class Course(source: String) {
    private val data = JSONObject(source).also { require(it.getInt("version") == 1) }
    val grammar = codec.decodeFromString<List<GrammarTopic>>(data.getJSONArray("grammar").toString())
    val checks = codec.decodeFromString<List<StoryCheck>>(data.getJSONArray("checks").toString())
    private val context = codec.decodeFromString<List<Map<String,List<String>>>>(data.getJSONArray("context").toString())
    fun contextual(text: String, story: Int): Word {
        val base = lookup(text)
        val pair = context[story][text.key()] ?: return base
        return base.copy(en = pair.first(), de = pair.last())
    }
    fun hasMeaning(text: String, story: Int) = text.key() in words || text.key() in context[story]
    val words = data.getJSONObject("words").let { map ->
        map.keys().asSequence().associateWith { key ->
            val w = map.getJSONArray(key).strings()
            Word(w[0], w[1], w[2], w[3])
        }
    }
    private fun section(o: JSONObject): Section {
        fun lines(key: String) = o.optJSONArray(key)?.let { a ->
            List(a.length()) { a.getJSONArray(it).strings() }
        }.orEmpty()
        return Section(o.getJSONArray("title").strings(),
            o.getJSONArray("words").strings().map { words.getValue(it) },
            lines("lessons"), lines("stories"))
    }
    val units = data.getJSONArray("units").rows(::section)
    val scenes = data.getJSONArray("scenes").rows(::section)
    fun search(query: String): List<Word> {
        val term = query.key()
        return words.values.filter {
            term in it.tr.key() || term in it.root.key() ||
                it.en.contains(query.trim(), true) || it.de.contains(query.trim(), true)
        }.sortedBy { when {
            it.tr.key() == term -> 0
            it.tr.key().startsWith(term) -> 1
            else -> 2
        } }
    }
    fun lookup(text: String) = words[text.key()] ?: text.split(" ").map {
        words[it.key()] ?: Word(it,it,it)
    }.let { tokens -> Word(text, tokens.joinToString(" ") { it.en }, tokens.joinToString(" ") { it.de }) }
}

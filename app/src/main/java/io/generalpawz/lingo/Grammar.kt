package io.generalpawz.lingo

import kotlinx.serialization.Serializable

@Serializable
data class GrammarTopic(
    val story: Int, val position: Int,
    val title: List<String>, val intro: List<String>, val examples: List<WorkedExample>,
    val detail: List<String>, val forms: List<String>, val note: List<String>,
    val questions: List<GrammarQuestion>
)

@Serializable
data class WorkedExample(
    val before: String, val focus: String, val after: String, val translation: List<String>,
    val parts: List<String>, val gloss: List<List<String>>
) {
    val sentence get() = before + focus + after
    fun card() = Word(sentence, translation[0], translation[1])
}

@Serializable
data class GrammarQuestion(
    val prompt: String, val options: List<String>, val translation: List<String>, val why: List<String>
) {
    val answer get() = options.first()
    val sentence get() = prompt.replace("___", answer)
    fun accepts(input: String) = input.key() == answer.key()
}

fun Progress.nextQuestion(unitIndex: Int): Int {
    val start = unitIndex * 3
    return (0..2).firstOrNull { start + it in grammarRetry }
        ?: (0..2).firstOrNull { start + it !in grammarDone } ?: 0
}

fun Progress.nextGrammarUnit(): Int {
    grammarRetry.firstOrNull()?.let { return it / 3 }
    return (0..11).map { (unit + it) % 12 }.firstOrNull { index ->
        (0..2).any { 3 * index + it !in grammarDone }
    } ?: unit
}

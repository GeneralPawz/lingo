package io.generalpawz.lingo

import kotlin.math.*

const val DAY = 86400000L
@kotlinx.serialization.Serializable
data class Memory(val stability: Double = 0.0, val difficulty: Double = 0.0,
                  val last: Long = 0, val due: Long = 0)

// FSRS-4.5, default weights, target retention 90%, with a ten-minute relearning step.
// https://github.com/open-spaced-repetition/awesome-fsrs/wiki/The-Algorithm
fun Memory.grade(g: Int, now: Long): Memory {
    require(g in 1..4)
    val first = stability == 0.0
    val d = if (first) 5.1618 - 1.2298 * (g - 3)
        else 0.031 * 5.1618 + 0.969 * (difficulty - 0.8975 * (g - 3))
    val s = stability
    val elapsed = (now - last).coerceAtLeast(0).toDouble() / DAY
    val r = if (first) 0.0 else (1 + 19.0 / 81 * elapsed / s).pow(-0.5)
    val next = when {
        first -> listOf(0.4872,1.4003,3.7145,13.8206)[g-1]
        g == 1 -> min(s, 2.1072 * difficulty.pow(-0.0793) *
            ((s + 1).pow(0.3246) - 1) * exp(1.587 * (1-r)))
        else -> s * (1 + exp(1.6474) * (11 - difficulty) * s.pow(-0.1367) *
            expm1(1.0461 * (1-r)) * when(g) { 2 -> 0.2272; 4 -> 2.8755; else -> 1.0 })
    }.coerceIn(0.01,36500.0)
    return Memory(next,d.coerceIn(1.0,10.0),now,
        now + if (g==1) 600000L else DAY * next.roundToLong().coerceAtLeast(1))
}

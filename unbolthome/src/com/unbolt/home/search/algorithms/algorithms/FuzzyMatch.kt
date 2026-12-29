/*
 * Copyright 2021-2026, Unbolt Home
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.unbolt.home.search.algorithms

import kotlin.math.max

/**
 * Small, dependency-free fuzzy matching used by app search.
 *
 * This replaces `me.xdrop:fuzzywuzzy` (GPL-2.0-only), which cannot be combined
 * with this Apache-2.0 application. The scoring is deliberately simple:
 * normalised Levenshtein similarity plus a prefix bonus, expressed 0..100.
 */
object FuzzyMatch {
    /** Similarity of two strings, 0..100. */
    fun ratio(a: String, b: String): Int {
        if (a == b) return 100
        if (a.isEmpty() || b.isEmpty()) return 0

        val maxLen = max(a.length, b.length)
        val distance = levenshtein(a, b)
        val similarity = ((maxLen - distance) * 100) / maxLen

        // Reward a shared prefix so "you" ranks "YouTube" above "Yuka".
        var prefix = 0
        val limit = minOf(a.length, b.length)
        while (prefix < limit && a[prefix] == b[prefix]) prefix++
        val bonus = if (prefix == 0) 0 else (prefix * 10) / limit

        // fuzzywuzzy's WeightedRatio also tried the shorter string against a
        // window of the longer one. Without that, "cam" -> "Camera" fell below
        // the 65 cutoff even though it is an obvious prefix match.
        val partial = partialRatio(a, b)
        return maxOf(similarity + bonus, (partial * 9) / 10).coerceAtMost(99)
    }

    /** Best similarity of the shorter string against any same-length window. */
    private fun partialRatio(a: String, b: String): Int {
        val (short, long) = if (a.length <= b.length) a to b else b to a
        if (short.isEmpty()) return 0
        if (short.length == long.length) {
            return ((long.length - levenshtein(short, long)) * 100) / long.length
        }
        var best = 0
        for (start in 0..(long.length - short.length)) {
            val window = long.substring(start, start + short.length)
            val score = ((short.length - levenshtein(short, window)) * 100) / short.length
            if (score > best) best = score
            if (best == 100) break
        }
        return best
    }

    private fun levenshtein(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                val substitution = previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, substitution)
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[b.length]
    }

    /**
     * Score every choice against [query], drop anything below [cutoff] and
     * return the remainder, best first.
     */
    fun <T> extractSorted(
        query: String,
        choices: List<T>,
        key: (T) -> String,
        cutoff: Int = 65,
    ): List<Pair<T, Int>> = choices
        .map { it to ratio(key(it).lowercase(), query.lowercase()) }
        .filter { it.second >= cutoff }
        .sortedByDescending { it.second }
}

package com.marketwear.shared.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BipolarGaugeMathOracleTest {

    private fun loadOracleJson(): String {
        val candidates = listOf(
            "docs/specs/bipolar-gauge.oracle.json",
            "../docs/specs/bipolar-gauge.oracle.json",
            "../../docs/specs/bipolar-gauge.oracle.json",
            "../../../docs/specs/bipolar-gauge.oracle.json"
        )
        val file = candidates.map(::File).firstOrNull { it.exists() }
            ?: error("Could not locate docs/specs/bipolar-gauge.oracle.json from ${File(".").absolutePath}")
        return file.readText()
    }

    private fun parsePairs(json: String, key: String): List<Pair<Int, Int>> {
        val sectionRegex = Regex(""""$key"\s*:\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL)
        val section = sectionRegex.find(json)?.groupValues?.get(1)
            ?: error("Missing section '$key' in Lean 4 oracle JSON")
        val pairRegex = Regex("""\{\s*"input"\s*:\s*(-?\d+)\s*,\s*"expected"\s*:\s*(-?\d+)\s*}""")
        return pairRegex.findAll(section).map { match ->
            match.groupValues[1].toInt() to match.groupValues[2].toInt()
        }.toList()
    }

    @Test
    fun kotlinClampProgressUnitsMatchesLean4Oracle() {
        val json = loadOracleJson()
        val pairs = parsePairs(json, "clampProgressUnits")
        assertTrue(pairs.isNotEmpty(), "Expected non-empty clampProgressUnits oracle vectors")
        for ((input, expected) in pairs) {
            assertEquals(
                expected,
                BipolarGaugeMath.clampProgressUnits(input),
                "Kotlin BipolarGaugeMath.clampProgressUnits($input) diverged from Lean 4 oracle"
            )
        }
    }

    @Test
    fun kotlinClassifySentimentCodeMatchesLean4Oracle() {
        val json = loadOracleJson()
        val pairs = parsePairs(json, "classifySentimentCode")
        assertTrue(pairs.isNotEmpty(), "Expected non-empty classifySentimentCode oracle vectors")
        for ((input, expected) in pairs) {
            assertEquals(
                expected,
                BipolarGaugeMath.classifySentimentCode(input),
                "Kotlin BipolarGaugeMath.classifySentimentCode($input) diverged from Lean 4 oracle"
            )
        }
    }
}

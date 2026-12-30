package com.example.domain

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure Kotlin helpers for RGB/HSL color conversion and multi-style ASCII text art.
 * Safe for local JVM unit testing without Android dependencies.
 */
object ColorAndAsciiUtils {

    /**
     * Converts RGB [0..255] to HSL: Triple(hueDeg [0..360), satPct [0..100], lightPct [0..100]).
     */
    fun rgbToHsl(r: Int, g: Int, b: Int): Triple<Int, Int, Int> {
        val rf = r.coerceIn(0, 255) / 255f
        val gf = g.coerceIn(0, 255) / 255f
        val bf = b.coerceIn(0, 255) / 255f

        val maxC = maxOf(rf, gf, bf)
        val minC = minOf(rf, gf, bf)
        val delta = maxC - minC

        val l = (maxC + minC) / 2f
        val s = if (delta == 0f) 0f else delta / (1f - abs(2f * l - 1f))
        val h = when {
            delta == 0f -> 0f
            maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
            maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        return Triple(
            h.roundToInt() % 360,
            (s * 100f).roundToInt().coerceIn(0, 100),
            (l * 100f).roundToInt().coerceIn(0, 100)
        )
    }

    /**
     * Parses a #RRGGBB or RRGGBB hex string into an ARGB int, or null if invalid.
     */
    fun parseHexColor(hex: String): Int? {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6) return null
        val rgb = clean.toLongOrNull(16) ?: return null
        return (0xFF000000L or rgb).toInt()
    }

    val ASCII_STYLES = listOf("Block Font", "Banner Box", "Bubble", "Shadow")

    fun renderBlockAscii(rawInput: String, style: String): String {
        val clean = rawInput.trim().ifBlank { "NEXUS" }
        return when (style) {
            "Banner Box" -> {
                val t = clean.take(24).uppercase()
                val line = "═".repeat(t.length + 2)
                "╔$line╗\n║ $t ║\n╚$line╝"
            }
            "Bubble" -> {
                clean.take(28).uppercase().map { ch ->
                    when (ch) {
                        in 'A'..'Z' -> ('Ⓐ'.code + (ch - 'A')).toChar()
                        '0' -> '⓪'
                        in '1'..'9' -> ('①'.code + (ch - '1')).toChar()
                        else -> ch
                    }
                }.joinToString("")
            }
            "Shadow" -> {
                val t = clean.take(24).uppercase()
                val top = "┌${"─".repeat(t.length + 2)}┐"
                val mid = "│ $t │░"
                val bot = "└${"─".repeat(t.length + 2)}┘░"
                val shd = " ${"░".repeat(t.length + 4)}"
                "$top\n$mid\n$bot\n$shd"
            }
            else -> renderFiveRowBlock(clean.take(8).uppercase())
        }
    }

    private fun renderFiveRowBlock(text: String): String {
        val rows = Array(5) { StringBuilder() }
        text.forEachIndexed { idx, ch ->
            val glyph = GLYPHS_5X5[ch] ?: GLYPHS_5X5['?']!!
            for (r in 0..4) {
                if (idx > 0) rows[r].append(" ")
                rows[r].append(glyph[r])
            }
        }
        return rows.joinToString("\n") { it.toString() }
    }

    private val GLYPHS_5X5: Map<Char, List<String>> = mapOf(
        'A' to listOf(" ### ", "#   #", "#####", "#   #", "#   #"),
        'B' to listOf("#### ", "#   #", "#### ", "#   #", "#### "),
        'C' to listOf(" ####", "#    ", "#    ", "#    ", " ####"),
        'D' to listOf("#### ", "#   #", "#   #", "#   #", "#### "),
        'E' to listOf("#####", "#    ", "#### ", "#    ", "#####"),
        'F' to listOf("#####", "#    ", "#### ", "#    ", "#    "),
        'G' to listOf(" ####", "#    ", "#  ##", "#   #", " ####"),
        'H' to listOf("#   #", "#   #", "#####", "#   #", "#   #"),
        'I' to listOf("#####", "  #  ", "  #  ", "  #  ", "#####"),
        'J' to listOf("  ###", "   # ", "   # ", "#  # ", " ##  "),
        'K' to listOf("#   #", "#  # ", "###  ", "#  # ", "#   #"),
        'L' to listOf("#    ", "#    ", "#    ", "#    ", "#####"),
        'M' to listOf("#   #", "## ##", "# # #", "#   #", "#   #"),
        'N' to listOf("#   #", "##  #", "# # #", "#  ##", "#   #"),
        'O' to listOf(" ### ", "#   #", "#   #", "#   #", " ### "),
        'P' to listOf("#### ", "#   #", "#### ", "#    ", "#    "),
        'Q' to listOf(" ### ", "#   #", "# # #", "#  # ", " ## #"),
        'R' to listOf("#### ", "#   #", "#### ", "#  # ", "#   #"),
        'S' to listOf(" ####", "#    ", " ### ", "    #", "#### "),
        'T' to listOf("#####", "  #  ", "  #  ", "  #  ", "  #  "),
        'U' to listOf("#   #", "#   #", "#   #", "#   #", " ### "),
        'V' to listOf("#   #", "#   #", "#   #", " # # ", "  #  "),
        'W' to listOf("#   #", "#   #", "# # #", "## ##", "#   #"),
        'X' to listOf("#   #", " # # ", "  #  ", " # # ", "#   #"),
        'Y' to listOf("#   #", " # # ", "  #  ", "  #  ", "  #  "),
        'Z' to listOf("#####", "   # ", "  #  ", " #   ", "#####"),
        '0' to listOf(" ### ", "#  ##", "# # #", "##  #", " ### "),
        '1' to listOf("  #  ", " ##  ", "  #  ", "  #  ", "#####"),
        '2' to listOf(" ### ", "#   #", "  ## ", " #   ", "#####"),
        '3' to listOf("#### ", "    #", " ### ", "    #", "#### "),
        '4' to listOf("#   #", "#   #", "#####", "    #", "    #"),
        '5' to listOf("#####", "#    ", "#### ", "    #", "#### "),
        '6' to listOf(" ### ", "#    ", "#### ", "#   #", " ### "),
        '7' to listOf("#####", "   # ", "  #  ", " #   ", " #   "),
        '8' to listOf(" ### ", "#   #", " ### ", "#   #", " ### "),
        '9' to listOf(" ### ", "#   #", " ####", "    #", " ### "),
        ' ' to listOf("   ", "   ", "   ", "   ", "   "),
        '?' to listOf(" ### ", "   # ", "  #  ", "     ", "  #  ")
    )
}

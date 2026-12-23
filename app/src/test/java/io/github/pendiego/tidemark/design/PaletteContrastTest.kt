package io.github.pendiego.tidemark.design

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.pow

/** WCAG 2.2 contrast for the palette pairs: 4.5:1 for text, 3:1 for graphics and control borders. */
class PaletteContrastTest {
    private fun colors(file: String): Map<String, String> =
        Regex("""<color name="(\w+)">#([0-9A-Fa-f]{6})</color>""")
            .findAll(File("../brand/src/main/res/values/$file").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    private val light = colors("colors.xml")
    private val dark = colors("palette_dark.xml").mapKeys { it.key.removePrefix("dark_") }

    private fun luminance(hex: String): Double {
        val (r, g, b) = hex.chunked(2).map { channel ->
            val c = channel.toInt(16) / 255.0
            if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun contrast(a: String, b: String): Double {
        val (low, high) = listOf(luminance(a), luminance(b)).sorted()
        return (high + 0.05) / (low + 0.05)
    }

    private fun failures(palette: Map<String, String>, min: Double, inks: List<String>, grounds: List<String>) =
        inks.flatMap { ink ->
            grounds.mapNotNull { ground ->
                val ratio = contrast(palette.getValue(ink), palette.getValue(ground))
                if (ratio >= min) null else "$ink on $ground = %.2f, needs $min".format(ratio)
            }
        }

    private fun phone(palette: Map<String, String>): List<String> {
        val grounds = listOf("bg", "surface_cream", "surface_warm")
        return failures(palette, 4.5, listOf("ink", "ink2", "muted_ink", "danger_ink", "status_ink"), grounds) +
            failures(palette, 4.5, listOf("accent_active"), listOf("bg", "surface_cream")) +
            failures(palette, 4.5, listOf("on_accent"), listOf("accent")) +
            failures(palette, 4.5, listOf("surface_cream"), listOf("ink", "ink2", "danger_ink")) +
            failures(palette, 3.0, listOf("accent", "danger_ink", "ink2"), listOf("bg", "surface_warm")) +
            failures(palette, 3.0, listOf("control_border"), listOf("bg", "surface_cream"))
    }

    private fun assertNone(failures: List<String>) = assertTrue(failures.joinToString("\n"), failures.isEmpty())

    @Test fun lightPalette() = assertNone(phone(light))

    @Test fun darkPalette() = assertNone(phone(dark))

    @Test fun watchOnBlack() {
        val palette = dark + ("black" to "000000")
        assertNone(
            failures(palette, 4.5, listOf("ink", "ink2", "muted_ink", "accent", "danger_ink"), listOf("black")) +
                failures(palette, 3.0, listOf("control_border"), listOf("black")),
        )
    }
}

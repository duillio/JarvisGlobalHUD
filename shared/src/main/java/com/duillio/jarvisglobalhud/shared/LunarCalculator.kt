package com.duillio.jarvisglobalhud.shared

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Deterministic astronomical lunar phase calculation (Meeus synodic approximation).
 * Works 100% offline on both Wear OS and Android companion apps.
 */
object LunarCalculator {
    private const val SYNODIC_MONTH = 29.530588853
    // Known new moon epoch: 2000-01-06 18:14 UTC
    private const val KNOWN_NEW_MOON_EPOCH_MS = 947182440000L
    private const val MS_PER_DAY = 86_400_000.0

    fun calculate(epochMs: Long): MoonSnapshot {
        val daysSinceKnown = (epochMs - KNOWN_NEW_MOON_EPOCH_MS) / MS_PER_DAY
        val cycles = daysSinceKnown / SYNODIC_MONTH
        val phaseFraction = cycles - floor(cycles) // 0.0 .. 1.0
        val ageDays = phaseFraction * SYNODIC_MONTH
        val illumination = ((1.0 - cos(2.0 * PI * phaseFraction)) / 2.0 * 100.0).roundToInt().coerceIn(0, 100)

        val (name, symbol) = when {
            phaseFraction < 0.03 || phaseFraction >= 0.97 -> "Lua Nova" to "●"
            phaseFraction < 0.22 -> "Crescente" to "🌒"
            phaseFraction < 0.28 -> "Quarto Cresc." to "🌓"
            phaseFraction < 0.47 -> "Gibosa Cresc." to "🌔"
            phaseFraction < 0.53 -> "Lua Cheia" to "🌕"
            phaseFraction < 0.72 -> "Gibosa Ming." to "🌖"
            phaseFraction < 0.78 -> "Quarto Ming." to "🌗"
            else -> "Minguante" to "🌘"
        }

        return MoonSnapshot(
            phaseNamePtBr = name,
            illuminationPercent = illumination,
            ageDays = (ageDays * 10.0).roundToInt() / 10.0,
            symbol = symbol
        )
    }
}

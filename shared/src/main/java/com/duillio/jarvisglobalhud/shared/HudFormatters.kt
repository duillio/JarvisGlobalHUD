package com.duillio.jarvisglobalhud.shared

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object HudFormatters {
    private val ptBrLocale = Locale("pt", "BR")
    private val ptBrSymbols = DecimalFormatSymbols(ptBrLocale)

    private val intFormat = DecimalFormat("#,##0", ptBrSymbols)
    private val dec2Format = DecimalFormat("#,##0.00", ptBrSymbols)
    private val dec1Format = DecimalFormat("#,##0.0", ptBrSymbols)
    private val timeHmFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun formatUsdPrice(price: Double): String {
        return if (price >= 1000.0) {
            "US$ ${intFormat.format(price)}"
        } else {
            "US$ ${dec2Format.format(price)}"
        }
    }

    fun formatCompactUsd(price: Double): String {
        return if (price >= 1000.0) {
            "$${intFormat.format(price)}"
        } else {
            "$${dec2Format.format(price)}"
        }
    }

    fun formatBrlRate(rate: Double): String = "R$ ${dec2Format.format(rate)}"

    fun formatBrlCompact(rate: Double): String = dec2Format.format(rate)

    fun formatChangePercent(pct: Double): String {
        val sign = if (pct >= 0.0) "+" else ""
        val arrow = if (pct >= 0.0) "▲" else "▼"
        return "$sign${dec2Format.format(pct)}% $arrow"
    }

    fun formatTemperature(tempC: Double): String = "${tempC.toInt()}°C"

    fun formatTime(epochMs: Long, zoneId: String = "America/Sao_Paulo"): String {
        if (epochMs <= 0L) return "--:--"
        return Instant.ofEpochMilli(epochMs)
            .atZone(ZoneId.of(zoneId))
            .format(timeHmFormatter)
    }

    fun weatherCodeToPtBr(code: Int): String = when (code) {
        0 -> "Céu limpo"
        1, 2 -> "Parc. nublado"
        3 -> "Nublado"
        45, 48 -> "Nevoeiro"
        51, 53, 55 -> "Garoa"
        61, 63, 65 -> "Chuva"
        66, 67 -> "Chuva gelada"
        71, 73, 75, 77 -> "Neve"
        80, 81, 82 -> "Pancadas"
        95, 96, 99 -> "Tempestade"
        else -> "Variável"
    }

    fun isStormWeatherCode(code: Int): Boolean = code in setOf(95, 96, 99)
}

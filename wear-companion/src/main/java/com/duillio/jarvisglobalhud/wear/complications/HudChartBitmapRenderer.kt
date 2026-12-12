package com.duillio.jarvisglobalhud.wear.complications

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.duillio.jarvisglobalhud.shared.ChartMode
import com.duillio.jarvisglobalhud.shared.HudTelemetrySnapshot

/**
 * Renders live telemetry bitmaps for SMALL_IMAGE complications (BTC sparkline & lower bar chart).
 * Strictly avoids presenting fake financial series when real data is unavailable.
 */
object HudChartBitmapRenderer {

    fun renderBtcSparkline(history: List<Double>, positive: Boolean): Bitmap {
        val w = 144
        val h = 60
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, 0, 229, 255)
            strokeWidth = 1f
        }
        canvas.drawLine(0f, h * 0.33f, w.toFloat(), h * 0.33f, gridPaint)
        canvas.drawLine(0f, h * 0.66f, w.toFloat(), h * 0.66f, gridPaint)

        if (history.size < 2) {
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(140, 142, 154, 168)
                textSize = 14f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("AGUARD. DADOS", w / 2f, h / 2f + 5f, emptyPaint)
            return bmp
        }

        val min = history.min()
        val max = history.max()
        val span = (max - min).takeIf { it > 1e-9 } ?: 1.0
        val lineColor = if (positive) Color.rgb(46, 229, 107) else Color.rgb(255, 59, 48)

        val path = Path()
        val pad = 6f
        history.forEachIndexed { i, v ->
            val x = pad + (i.toFloat() / (history.size - 1)) * (w - pad * 2)
            val norm = ((v - min) / span).toFloat()
            val y = (h - pad) - norm * (h - pad * 2)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(85, Color.red(lineColor), Color.green(lineColor), Color.blue(lineColor))
            style = Paint.Style.STROKE
            strokeWidth = 6f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lineColor
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(path, glowPaint)
        canvas.drawPath(path, strokePaint)
        return bmp
    }

    fun renderDynamicBarChart(snapshot: HudTelemetrySnapshot, mode: ChartMode): Bitmap {
        val w = 220
        val h = 36
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val rawSeries: List<Double> = when (mode) {
            ChartMode.BTC_VOLUME -> snapshot.btc?.volumeSeries?.takeLast(16).orEmpty()
            ChartMode.BTC_PRICE -> snapshot.btc?.history24h?.takeLast(16).orEmpty()
            ChartMode.STEPS_HISTORY -> snapshot.stepsHistory.takeLast(16).map { it.toDouble() }
            ChartMode.DECORATIVE -> listOf(
                0.20, 0.28, 0.42, 0.56, 0.72, 0.90, 0.54, 0.44,
                0.60, 0.48, 0.58, 0.76, 0.95, 0.64, 0.36, 0.22
            )
        }

        if (rawSeries.isEmpty()) {
            // Honest empty state for financial/steps modes when offline without cached series
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, 0, 229, 255)
                textSize = 11f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("SINCRONIZE PARA GRÁFICO REAL", w / 2f, h / 2f + 4f, p)
            return bmp
        }

        val min = rawSeries.min()
        val max = rawSeries.max()
        val span = (max - min).takeIf { it > 1e-9 } ?: 1.0

        val palette = intArrayOf(
            0xFF00B4D8.toInt(), 0xFF00C8FF.toInt(), 0xFF00E5FF.toInt(), 0xFF00F5D4.toInt(),
            0xFF38E4FF.toInt(), 0xFFFFB703.toInt(), 0xFFFF9E1B.toInt(), 0xFFFF8500.toInt(),
            0xFFFF7B00.toInt(), 0xFFFF6B00.toInt(), 0xFFFF5400.toInt(), 0xFFFF3D3D.toInt(),
            0xFFFF2A2A.toInt(), 0xFFFF2E4D.toInt(), 0xFFE63946.toInt(), 0xFFC1121F.toInt()
        )

        val count = rawSeries.size
        val gap = 4f
        val barW = ((w - 12f) - gap * (count - 1)) / count
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        rawSeries.forEachIndexed { i, value ->
            val frac = if (mode == ChartMode.DECORATIVE) {
                value.toFloat().coerceIn(0.15f, 1f)
            } else {
                (0.18f + 0.82f * ((value - min) / span).toFloat()).coerceIn(0.18f, 1f)
            }
            val barH = frac * (h - 4f)
            val left = 6f + i * (barW + gap)
            val top = h - barH - 2f
            val color = palette[(i * palette.size / count).coerceIn(0, palette.lastIndex)]
            paint.color = color
            canvas.drawRoundRect(RectF(left, top, left + barW, h - 2f), 2f, 2f, paint)
        }
        return bmp
    }
}

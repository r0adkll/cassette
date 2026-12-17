package com.r0adkll.cassette.common.compose.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.r0adkll.cassette.common.compose.theme.CassetteTheme

/** A battery reading on a time axis: [x] from 0 (the range's start) to 1 (now), [level] 0 to 1. */
data class ChartPoint(val x: Float, val level: Float)

/**
 * A component's history on a time axis (decision 0030): the battery line over a filled area, a
 * dashed line at [lowThreshold] and a dot at each charge, with [bands] (rides, as fractions of the
 * axis) shaded behind it. [bars] (actuations per day or week, 0 to 1, oldest first) run underneath
 * on the same axis, the last one lit, with [barsLabel] above them; null leaves them out. [axis]
 * labels the start, middle and end.
 */
@Composable
fun ActivityChart(
  points: List<ChartPoint>,
  bands: List<ClosedFloatingPointRange<Float>>,
  bars: List<Float>?,
  barsLabel: String?,
  axis: List<String>,
  modifier: Modifier = Modifier,
  lowThreshold: Float = 0.2f,
  chargeJump: Float = 0.3f,
) {
  val colors = CassetteTheme.colors
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
      val inset = 6.dp.toPx()
      val w = size.width - inset * 2
      val h = size.height - inset * 2
      val shade = colors.text.copy(alpha = if (colors.isDark) 0.09f else 0.07f)
      for (band in bands) {
        val from = inset + w * band.start.coerceIn(0f, 1f)
        val width = (w * (band.endInclusive - band.start)).coerceAtLeast(2.dp.toPx())
        drawRect(shade, Offset(from, 0f), Size(width, size.height))
      }

      val lowY = inset + h * (1f - lowThreshold)
      drawLine(
        colors.muted,
        Offset(0f, lowY),
        Offset(size.width, lowY),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())),
      )
      if (points.size < 2) return@Canvas
      fun point(p: ChartPoint) =
        Offset(inset + w * p.x.coerceIn(0f, 1f), inset + h * (1f - p.level.coerceIn(0f, 1f)))

      val line =
        Path().apply {
          moveTo(point(points.first()).x, point(points.first()).y)
          for (p in points.drop(1)) lineTo(point(p).x, point(p).y)
        }
      val area =
        Path().apply {
          addPath(line)
          lineTo(point(points.last()).x, size.height)
          lineTo(point(points.first()).x, size.height)
          close()
        }
      drawPath(area, colors.text.copy(alpha = if (colors.isDark) 0.10f else 0.08f))
      drawPath(
        line,
        colors.text,
        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
      )
      for (i in 1 until points.size) {
        if (points[i].level - points[i - 1].level > chargeJump) {
          drawCircle(colors.panel, radius = 8.dp.toPx(), center = point(points[i]))
          drawCircle(colors.good, radius = 5.5.dp.toPx(), center = point(points[i]))
        }
      }
      drawCircle(colors.text, radius = 5.5.dp.toPx(), center = point(points.last()))
    }
    if (bars != null) {
      barsLabel?.let {
        Text(
          it.uppercase(),
          style = CassetteTheme.type.status,
          color = colors.muted,
          textAlign = TextAlign.End,
          modifier = Modifier.fillMaxWidth(),
        )
      }
      BarStrip(bars, lit = bars.lastIndex, height = 48.dp, inset = 6.dp)
    }
    AxisLabels(axis)
  }
}

/**
 * Bars along a strip, 0 to 1 each: up to [lit], which is drawn in the text colour, past bars are
 * muted and empty ones a short dash; later ones (the rest of a month) are dots. [inset] lines the
 * strip up with a chart above it.
 */
@Composable
fun BarStrip(
  values: List<Float>,
  lit: Int,
  modifier: Modifier = Modifier,
  height: Dp = 40.dp,
  inset: Dp = 0.dp,
) {
  val colors = CassetteTheme.colors
  Canvas(modifier.fillMaxWidth().height(height)) {
    if (values.isEmpty()) return@Canvas
    val left = inset.toPx()
    val slot = (size.width - left * 2) / values.size
    val barWidth = (slot * 0.62f).coerceAtMost(14.dp.toPx())
    val radius = CornerRadius(2.dp.toPx())
    val minBar = 3.dp.toPx()
    values.forEachIndexed { i, value ->
      val centre = left + slot * (i + 0.5f)
      when {
        i > lit ->
          drawCircle(
            colors.line,
            radius = 1.5.dp.toPx(),
            center = Offset(centre, size.height - 2.dp.toPx()),
          )
        value <= 0f ->
          drawRect(
            colors.line,
            Offset(centre - barWidth / 2, size.height - 2.dp.toPx()),
            Size(barWidth, 2.dp.toPx()),
          )
        else -> {
          val barHeight = (size.height * value.coerceAtMost(1f)).coerceAtLeast(minBar)
          drawRoundRect(
            if (i == lit) colors.text else colors.muted.copy(alpha = 0.7f),
            Offset(centre - barWidth / 2, size.height - barHeight),
            Size(barWidth, barHeight),
            radius,
          )
        }
      }
    }
  }
}

/** Start, middle and end labels under a chart or a [BarStrip]. */
@Composable
fun AxisLabels(labels: List<String>, modifier: Modifier = Modifier) {
  if (labels.isEmpty()) return
  Row(modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
    labels.forEachIndexed { i, label ->
      Text(
        label.uppercase(),
        style = CassetteTheme.type.status,
        color = CassetteTheme.colors.muted,
        textAlign =
          when (i) {
            0 -> TextAlign.Start
            labels.lastIndex -> TextAlign.End
            else -> TextAlign.Center
          },
        modifier = Modifier.weight(1f),
      )
    }
  }
}

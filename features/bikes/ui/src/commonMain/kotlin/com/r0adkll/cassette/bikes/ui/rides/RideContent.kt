package com.r0adkll.cassette.bikes.ui.rides

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.r0adkll.cassette.common.compose.components.CodeBadge
import com.r0adkll.cassette.common.compose.components.Kicker
import com.r0adkll.cassette.common.compose.components.Panel
import com.r0adkll.cassette.common.compose.icons.LucideIcons
import com.r0adkll.cassette.common.compose.theme.CassetteTheme
import com.r0adkll.cassette.common.compose.theme.StatusTone

/** The ride's name and when it was. */
@Composable
internal fun RideHeader(model: RideDetailModel, modifier: Modifier = Modifier) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(model.title, style = CassetteTheme.type.title, color = CassetteTheme.colors.text)
    Text(model.date, style = CassetteTheme.type.body, color = CassetteTheme.colors.muted)
  }
}

/** Time, shifts and battery in one panel, divided. */
@Composable
internal fun RideStats(stats: List<RideStat>, modifier: Modifier = Modifier) {
  val colors = CassetteTheme.colors
  val type = CassetteTheme.type
  Panel(modifier) {
    Row(Modifier.height(IntrinsicSize.Max).padding(vertical = 4.dp)) {
      stats.forEachIndexed { i, stat ->
        if (i > 0)
          Box(
            Modifier.padding(horizontal = 12.dp).width(1.dp).fillMaxHeight().background(colors.line)
          )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(stat.label.uppercase(), style = type.status, color = colors.muted)
          Text(stat.value, style = type.numeral, color = colors.text, maxLines = 1)
          stat.detail?.let { Text(it, style = type.bodySmall, color = colors.muted) }
        }
      }
    }
  }
}

/** Why an awake stretch isn't a ride (from Diagnostics). */
@Composable
internal fun NotARide(text: String, modifier: Modifier = Modifier) {
  Panel(modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Icon(
        LucideIcons.CircleHelp,
        contentDescription = null,
        tint = CassetteTheme.colors.text,
        modifier = Modifier.padding(top = 2.dp).size(18.dp),
      )
      Text(text, style = CassetteTheme.type.body, color = CassetteTheme.colors.text)
    }
  }
}

/** When the bike was heard: its span, with the longest quiet stretch cut out of it. */
@Composable
internal fun HeardPanel(heard: HeardModel, modifier: Modifier = Modifier) {
  val colors = CassetteTheme.colors
  val type = CassetteTheme.type
  Panel(modifier) {
    Kicker("Heard", Modifier.padding(top = 2.dp))
    Canvas(Modifier.fillMaxWidth().height(28.dp)) {
      val radius = CornerRadius(4.dp.toPx())
      val gap = heard.gap
      val fill = colors.muted.copy(alpha = if (colors.isDark) 0.55f else 0.45f)
      if (gap == null) {
        drawRoundRect(fill, cornerRadius = radius)
      } else {
        val from = size.width * gap.start
        val to = size.width * gap.endInclusive
        if (from > 0f) drawRoundRect(fill, size = Size(from, size.height), cornerRadius = radius)
        if (to < size.width)
          drawRoundRect(
            fill,
            topLeft = Offset(to, 0f),
            size = Size(size.width - to, size.height),
            cornerRadius = radius,
          )
        drawRoundRect(
          colors.muted,
          topLeft = Offset(from, 0f),
          size = Size((to - from).coerceAtLeast(2.dp.toPx()), size.height),
          cornerRadius = radius,
          style =
            Stroke(
              width = 1.5.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
            ),
        )
      }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
      Text(heard.start, style = type.status, color = colors.muted)
      Text(
        heard.end,
        style = type.status,
        color = colors.muted,
        textAlign = TextAlign.End,
        modifier = Modifier.fillMaxWidth(),
      )
      val gap = heard.gap
      if (gap != null && heard.gapLabel != null && gap.start in 0.15f..0.85f)
        Text(
          heard.gapLabel,
          style = type.status,
          color = colors.muted,
          modifier = Modifier.offset(x = maxWidth * gap.start),
        )
    }
    Text(heard.caption, style = type.bodySmall, color = colors.muted)
  }
}

/** Each component's count and battery across the ride. */
@Composable
internal fun RideComponents(components: List<RideComponentModel>, modifier: Modifier = Modifier) {
  val colors = CassetteTheme.colors
  val type = CassetteTheme.type
  Panel(modifier) {
    Kicker("Components", Modifier.padding(top = 2.dp))
    components.forEachIndexed { i, row ->
      if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
      Column(
        Modifier.padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CodeBadge(row.code)
          Column(Modifier.weight(1f)) {
            Text(row.name, style = type.itemTitle, color = colors.text)
            Text(row.detail, style = type.bodySmall, color = colors.muted)
          }
          Text(
            row.value,
            style = type.numeral.copy(fontSize = type.numeral.fontSize * 0.75f),
            color = colors.text,
          )
        }
        UsedLevelBar(row.level, row.levelBefore, row.tone)
      }
    }
  }
}

/** A level bar that shows what the ride used: the part between [before] and [level], faded. */
@Composable
private fun UsedLevelBar(level: Float, before: Float?, tone: StatusTone) {
  val colors = CassetteTheme.colors
  val shape = RoundedCornerShape(2.dp)
  Box(Modifier.fillMaxWidth().height(4.dp).clip(shape).background(colors.track)) {
    if (before != null && before > level)
      Box(
        Modifier.fillMaxWidth(before.coerceIn(0.04f, 1f))
          .height(4.dp)
          .clip(shape)
          .background(colors.status(tone).copy(alpha = 0.4f))
      )
    if (tone != StatusTone.Unknown)
      Box(
        Modifier.fillMaxWidth(level.coerceIn(0.04f, 1f))
          .height(4.dp)
          .clip(shape)
          .background(colors.status(tone))
      )
  }
}

/** What Cassette can and can't know about a ride (decision 0030). */
@Composable
internal fun HowCassetteKnows(modifier: Modifier = Modifier) {
  val colors = CassetteTheme.colors
  Panel(modifier) {
    Row(
      Modifier.padding(top = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        LucideIcons.Info,
        contentDescription = null,
        tint = colors.text,
        modifier = Modifier.size(18.dp),
      )
      Text("How Cassette knows", style = CassetteTheme.type.itemTitle, color = colors.text)
    }
    Text(
      "There's no GPS, distance or speed here. Cassette counts a ride when the bike stays awake " +
        "for 10 minutes or more and shifts or drops at least 10 times, or the power meter turns. " +
        "Start and end are when it woke and went quiet. Shifts are the components' own counts, " +
        "read as the ride starts and again when the bike next wakes; until then a ride says " +
        "\"at least\".",
      style = CassetteTheme.type.bodySmall,
      color = colors.muted,
      modifier = Modifier.padding(bottom = 4.dp),
    )
  }
}

/** The raw reads behind a ride live in Diagnostics (decision 0005). */
@Composable
internal fun DiagnosticsLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
  Row(
    modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Kicker("Raw reads in Diagnostics", Modifier.weight(1f))
    Icon(
      LucideIcons.ChevronRight,
      contentDescription = null,
      tint = CassetteTheme.colors.muted,
      modifier = Modifier.size(18.dp),
    )
  }
}

/** The whole ride, top to bottom: the phone's column and the Rides list's detail pane. */
@Composable
internal fun RideBody(model: RideDetailModel, onDiagnostics: () -> Unit) {
  RideHeader(model)
  model.notARide?.let { NotARide(it) }
  RideStats(model.stats)
  HeardPanel(model.heard)
  RideComponents(model.components)
  HowCassetteKnows()
  DiagnosticsLink(onDiagnostics)
}

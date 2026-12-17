package com.r0adkll.cassette.bikes.ui.rides

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.r0adkll.cassette.common.compose.components.AxisLabels
import com.r0adkll.cassette.common.compose.components.BarStrip
import com.r0adkll.cassette.common.compose.components.Kicker
import com.r0adkll.cassette.common.compose.components.Panel
import com.r0adkll.cassette.common.compose.icons.LucideIcons
import com.r0adkll.cassette.common.compose.theme.CassetteTheme

/**
 * The bike screen's Rides panel (decision 0030), under Refresh: the last ride, a strip of this
 * month's riding by day, and the month's totals. Tapping it opens the Rides list.
 */
@Composable
fun RidesPanel(model: RidesPanelModel, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val colors = CassetteTheme.colors
  val type = CassetteTheme.type
  Panel(modifier.semantics { role = Role.Button }, onClick = onClick) {
    Header(model.count)
    Row(verticalAlignment = Alignment.CenterVertically) {
      LastRide(model, Modifier.weight(1f))
      model.lastLength?.let {
        Spacer(Modifier.width(12.dp))
        Text(it, style = type.numeral, color = colors.text)
      }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      BarStrip(model.days, lit = model.today, height = 36.dp)
      AxisLabels(model.axis)
    }
    Text(model.summary, style = type.bodySmall, color = colors.muted)
  }
}

/**
 * The dashboard's full-width Rides tile: the last ride on the left, the month's strip in the middle
 * and its totals on the right.
 */
@Composable
fun WideRidesPanel(model: RidesPanelModel, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val colors = CassetteTheme.colors
  val type = CassetteTheme.type
  Panel(modifier.semantics { role = Role.Button }, onClick = onClick) {
    Header("All rides")
    Row(
      verticalAlignment = Alignment.Bottom,
      horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
      Column(Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LastRide(model)
        model.lastLength?.let { Text(it, style = type.numeral, color = colors.text) }
      }
      Column(Modifier.weight(1.6f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BarStrip(model.days, lit = model.today, height = 44.dp)
        AxisLabels(model.axis)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        model.totals.forEach { stat ->
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stat.label.uppercase(), style = type.status, color = colors.muted)
            Text(
              stat.value,
              style = type.numeral.copy(fontSize = type.numeral.fontSize * 0.75f),
              color = colors.text,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun Header(trailing: String) {
  val colors = CassetteTheme.colors
  Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    Kicker("Rides", Modifier.weight(1f))
    Text(trailing.uppercase(), style = CassetteTheme.type.status, color = colors.muted)
    Icon(
      LucideIcons.ChevronRight,
      contentDescription = null,
      tint = colors.muted,
      modifier = Modifier.padding(start = 2.dp).size(14.dp),
    )
  }
}

@Composable
private fun LastRide(model: RidesPanelModel, modifier: Modifier = Modifier) {
  val colors = CassetteTheme.colors
  val type = CassetteTheme.type
  Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    model.lastTitle?.let { Text(it, style = type.itemTitle, color = colors.text) }
    Text(model.lastDetail, style = type.bodySmall, color = colors.muted)
  }
}

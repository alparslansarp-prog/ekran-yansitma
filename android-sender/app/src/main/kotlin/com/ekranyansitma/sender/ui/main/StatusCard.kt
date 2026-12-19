package com.ekranyansitma.sender.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ekranyansitma.protocol.ControlMessage.PlaybackMode
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.capture.AudioStatus
import com.ekranyansitma.sender.capture.CaptureState
import com.ekranyansitma.sender.capture.StatusTexts
import com.ekranyansitma.sender.stream.LinkStatus

/**
 * Yansitmanin durumu: hangi TV, baglanti, ses; durduysa nedeni ve sonraki adim.
 *
 * "Durdur", degisken uzunluktaki metnin USTUNDE ve tek satirlik basligin altindadir: baglanti metni
 * degisince dugme yer degistirip dokunmayi kacirtmasin
 * (docs/test-sonuclari/2026-12-12-faz4-adim7-yeniden-baglanma.md).
 *
 * @param onReconnect son TV'ye yeniden baglanilabiliyorsa; degilse `null`.
 * @param onRepair eslesmesi silinen TV agda gorunuyorsa yeniden eslesme; degilse `null`.
 */
@Composable
internal fun StatusCard(
  state: CaptureState,
  link: LinkStatus?,
  mode: PlaybackMode,
  onStop: () -> Unit,
  onReconnect: (() -> Unit)?,
  onRepair: (() -> Unit)?,
) {
  val context = LocalContext.current
  when (state) {
    CaptureState.Idle -> Unit
    is CaptureState.Running -> Panel(state.receiver, warning = link?.screensaver == true || (link?.connected == false && link.problem != null)) {
      Button(onClick = onStop, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.capture_stop)) }
      link?.let { Text(StatusTexts.link(context, it), style = MaterialTheme.typography.bodyLarge) }
      Text(
        stringResource(if (mode == PlaybackMode.FILM) R.string.mode_current_film else R.string.mode_current_low_latency),
        style = MaterialTheme.typography.titleMedium,
      )
      // Baglanti yokken "ses gonderiliyor" denmez; sesin neden kapali oldugu ise her zaman gosterilir
      if (link?.connected == true || state.audio != AudioStatus.ON) {
        Text(StatusTexts.audio(context, state.audio), style = MaterialTheme.typography.bodyMedium)
      }
    }
    is CaptureState.Replaced -> Panel(stringResource(R.string.stopped_title), warning = true) {
      Text(stringResource(R.string.capture_state_replaced, state.by), style = MaterialTheme.typography.bodyLarge)
      ReconnectButton(onReconnect)
    }
    is CaptureState.Stopped -> Panel(stringResource(R.string.stopped_title), warning = true) {
      Text(StatusTexts.stopped(context, state.reason, state.receiver, state.detail), style = MaterialTheme.typography.bodyLarge)
      if (onRepair != null) {
        Button(onClick = onRepair, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.repair)) }
      } else {
        ReconnectButton(onReconnect)
      }
    }
  }
}

@Composable
private fun ReconnectButton(onReconnect: (() -> Unit)?) {
  if (onReconnect == null) return
  Button(onClick = onReconnect, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.capture_reconnect)) }
}

@Composable
private fun Panel(title: String, warning: Boolean, content: @Composable () -> Unit) {
  val scheme = MaterialTheme.colorScheme
  val colors = if (warning) {
    CardDefaults.cardColors(scheme.errorContainer, scheme.onErrorContainer)
  } else {
    CardDefaults.cardColors(scheme.secondaryContainer, scheme.onSecondaryContainer)
  }
  Card(Modifier.fillMaxWidth(), colors = colors) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
      content()
    }
  }
}

package com.ekranyansitma.sender.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ekranyansitma.protocol.ControlMessage.PlaybackMode
import com.ekranyansitma.protocol.pairing.PairingRecords
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.capture.CaptureSession
import com.ekranyansitma.sender.discovery.FoundReceiver
import com.ekranyansitma.sender.discovery.ReceiverList
import com.ekranyansitma.sender.stream.Transport
import kotlinx.coroutines.delay

// Ana ekranin bolumleri: TV listesi, oynatma modu ve (yalnizca debug) elle adres.

/**
 * Agdaki TV'ler; her satirda tek dugme: eslesmisse "Baglan", degilse "Esles".
 *
 * @param hidden agda gorunmeyen ama eslesmis son TV (modem, TV yayinlarini engelliyor olabilir).
 */
@Composable
internal fun ReceiverSection(
  found: List<FoundReceiver>,
  records: PairingRecords,
  hidden: LastReceiver?,
  searchError: Int?,
  onConnect: (FoundReceiver) -> Unit,
  onConnectHidden: (LastReceiver) -> Unit,
  onPair: (FoundReceiver) -> Unit,
  onScanQr: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(stringResource(R.string.receivers_title), style = MaterialTheme.typography.titleMedium)
    found.forEach { receiver ->
      val name = receiver.info.name
      when {
        !receiver.info.compatible -> ReceiverRow(name, stringResource(R.string.receivers_incompatible)) {}
        ReceiverList.isKnown(receiver, records) -> ReceiverRow(name, stringResource(R.string.receivers_item_known)) {
          Button(onClick = { onConnect(receiver) }) { Text(stringResource(R.string.connect)) }
        }
        else -> ReceiverRow(name, stringResource(R.string.receivers_item_new)) {
          OutlinedButton(onClick = { onPair(receiver) }) { Text(stringResource(R.string.pin_submit)) }
        }
      }
    }
    hidden?.let {
      ReceiverRow(it.name, stringResource(R.string.receivers_item_hidden)) {
        OutlinedButton(onClick = { onConnectHidden(it) }) { Text(stringResource(R.string.connect)) }
      }
    }
    if (found.isEmpty()) SearchStatus(searchError)
    OutlinedButton(onClick = onScanQr) { Text(stringResource(R.string.qr_scan)) }
  }
}

@Composable
private fun SearchStatus(searchError: Int?) {
  var slow by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    delay(SEARCH_HINT_AFTER_MS)
    slow = true
  }
  Text(
    when {
      searchError != null -> stringResource(R.string.receivers_failed, searchError)
      slow -> stringResource(R.string.receivers_none)
      else -> stringResource(R.string.receivers_searching)
    },
    style = MaterialTheme.typography.bodyMedium,
  )
}

@Composable
private fun ReceiverRow(name: String, detail: String, action: @Composable () -> Unit) {
  Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(detail, style = MaterialTheme.typography.bodySmall)
    }
    action()
  }
}

/** Oynatma modu; yansitma sirasinda da degistirilebilir, TV hemen uygular. */
@Composable
internal fun ModeSection(selected: PlaybackMode, onSelect: (PlaybackMode) -> Unit) {
  Column(Modifier.selectableGroup()) {
    Text(stringResource(R.string.mode_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.mode_change_hint), style = MaterialTheme.typography.bodySmall)
    listOf(
      PlaybackMode.FILM to R.string.mode_film,
      PlaybackMode.LOW_LATENCY to R.string.mode_low_latency,
    ).forEach { (mode, label) ->
      Row(
        Modifier
          .fillMaxWidth()
          .selectable(selected = selected == mode, onClick = { onSelect(mode) }, role = Role.RadioButton)
          .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        RadioButton(selected = selected == mode, onClick = null)
        Column(Modifier.padding(start = 8.dp)) {
          Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
          if (mode == PlaybackMode.LOW_LATENCY) {
            Text(stringResource(R.string.mode_low_latency_note), style = MaterialTheme.typography.bodySmall)
          }
        }
      }
    }
  }
}

/** Yalnizca debug derlemesinde: elle adres (sifresiz olcum yolu) ve kodlayici istatistikleri. */
@Composable
internal fun DebugSection(running: Boolean, initialTarget: String, onConnect: (String) -> Unit) {
  var target by rememberSaveable { mutableStateOf(initialTarget) }
  var stats by remember { mutableStateOf(CaptureSession.stats.snapshot()) }
  LaunchedEffect(running) {
    while (running) {
      stats = CaptureSession.stats.snapshot()
      delay(1_000)
    }
  }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(R.string.transport_name, Transport.NAME), style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(
      value = target,
      onValueChange = { target = it },
      label = { Text(stringResource(R.string.target_label)) },
      singleLine = true,
      enabled = !running,
    )
    OutlinedButton(onClick = { onConnect(target.trim()) }, enabled = !running) { Text(stringResource(R.string.debug_start)) }
    Text(
      stringResource(
        R.string.capture_stats,
        stats.frames, stats.keyframes, stats.configs, stats.averageFps, stats.averageBitrate / 1_000_000,
      ),
      style = MaterialTheme.typography.bodySmall,
    )
  }
}

private const val SEARCH_HINT_AFTER_MS = 10_000L

package com.ekranyansitma.sender.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ekranyansitma.protocol.pairing.PairingRecords
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.capture.CaptureSession
import com.ekranyansitma.sender.discovery.FoundReceiver
import com.ekranyansitma.sender.discovery.ReceiverList
import com.ekranyansitma.sender.stream.Transport
import com.ekranyansitma.sender.ui.theme.Brand
import kotlinx.coroutines.delay

// Ana ekranin bolumleri: TV listesi, oynatma modu ve (yalnizca debug) elle adres.

/** One cikan TV disindaki agdaki TV'ler; her satirda tek dugme: eslesmisse "Baglan", degilse "Esles". */
@Composable
internal fun OtherReceivers(
  receivers: List<FoundReceiver>,
  records: PairingRecords,
  onConnect: (FoundReceiver) -> Unit,
  onPair: (FoundReceiver) -> Unit,
) {
  if (receivers.isEmpty()) return
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    SectionTitle(stringResource(R.string.receivers_title))
    receivers.forEach { receiver ->
      val name = receiver.info.name
      when {
        !receiver.info.compatible -> ReceiverRow(name, stringResource(R.string.receivers_incompatible)) {}
        ReceiverList.isKnown(receiver, records) -> ReceiverRow(name, stringResource(R.string.receivers_item_known)) {
          Button(onClick = { onConnect(receiver) }) { Text(stringResource(R.string.connect)) }
        }
        else -> ReceiverRow(name, stringResource(R.string.receivers_item_new)) {
          OutlineAction(stringResource(R.string.pin_submit), onClick = { onPair(receiver) })
        }
      }
    }
  }
}

/**
 * "Baska bir TV ekle": yan yana "QR tara" ve "PIN ile esles"; agda TV yoksa arama durumu.
 *
 * @param showQr ilk acilista `false`: buyuk ana dugme zaten "QR tara", burada yalniz "PIN ile esles" kalir.
 */
@Composable
internal fun AddTvSection(showQr: Boolean, searching: Boolean, searchError: Int?, onScanQr: () -> Unit, onPin: () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (showQr) SectionTitle(stringResource(R.string.home_add_tv))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      if (showQr) OutlineAction(stringResource(R.string.qr_scan), onScanQr, Modifier.weight(1f))
      OutlineAction(stringResource(R.string.home_pair_with_pin), onPin, Modifier.weight(1f))
    }
    if (searching) SearchStatus(searchError)
  }
}

/** Eslesmis TV bir sure agda gorunmezse: son bilinen adresle baglanmayi deneme dugmesi. */
@Composable
internal fun TryAnyway(onClick: () -> Unit) {
  var shown by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    delay(TRY_ANYWAY_AFTER_MS)
    shown = true
  }
  if (shown) {
    OutlineAction(stringResource(R.string.home_try_anyway), onClick)
    Text(stringResource(R.string.home_try_anyway_help), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
  }
}

/** "PIN ile esles": agda birden cok yeni TV varsa (veya hic yoksa) hangisiyle eslesilecegi sorulur. */
@Composable
internal fun PinTargetDialog(receivers: List<FoundReceiver>, onPick: (FoundReceiver) -> Unit, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.home_pair_with_pin)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (receivers.isEmpty()) Text(stringResource(R.string.home_pin_no_tv))
        receivers.forEach { receiver ->
          ReceiverRow(receiver.info.name, stringResource(R.string.receivers_item_new)) {
            OutlineAction(stringResource(R.string.pin_submit), onClick = { onPick(receiver) })
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.pin_cancel)) } },
  )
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
    color = Brand.SecondaryOnLight,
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
      Text(detail, color = Brand.SecondaryOnLight, style = MaterialTheme.typography.bodySmall)
    }
    action()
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
private const val TRY_ANYWAY_AFTER_MS = 8_000L

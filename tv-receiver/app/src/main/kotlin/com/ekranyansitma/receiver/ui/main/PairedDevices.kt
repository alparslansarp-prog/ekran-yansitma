package com.ekranyansitma.receiver.ui.main

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ekranyansitma.protocol.pairing.PairingRecords.PairedDevice
import com.ekranyansitma.receiver.R
import com.ekranyansitma.receiver.ui.theme.Brand
import com.ekranyansitma.receiver.ui.theme.Grotesk
import java.util.Date

/**
 * Eslesmis telefon ve tabletlerin listesi; kumandayla (D-pad) silinir. Bekleme ekraninin ustune acilan tam
 * ekran paneldir (ayri bir sayfa olsa bekleme ekrani kapanir, sunucu da onunla kapanirdi). QR'i da orter.
 */
@Composable
internal fun PairedDevicesPanel(devices: List<PairedDevice>, onDelete: (PairedDevice) -> Unit, onClose: () -> Unit) {
  var pending by remember { mutableStateOf<PairedDevice?>(null) }
  BackHandler { if (pending != null) pending = null else onClose() }

  Box(Modifier.fillMaxSize().background(Brand.Navy).padding(horizontal = 48.dp, vertical = 40.dp), contentAlignment = Alignment.TopCenter) {
    val asked = pending
    if (asked == null) {
      DeviceList(devices, onAskDelete = { pending = it }, onClose = onClose)
    } else {
      ConfirmDelete(asked, onConfirm = { pending = null; onDelete(asked) }, onCancel = { pending = null })
    }
  }
}

@Composable
private fun DeviceList(devices: List<PairedDevice>, onAskDelete: (PairedDevice) -> Unit, onClose: () -> Unit) {
  val focus = remember { FocusRequester() }
  // Liste degisince (acilis, silme) odak ilk dugmeye gider; dugme yerlestikten sonra istenir
  LaunchedEffect(devices.map { it.fingerprint }) {
    withFrameNanos {}
    runCatching { focus.requestFocus() }
  }
  Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(stringResource(R.string.receiver_paired_title), color = Color.White, style = MaterialTheme.typography.headlineMedium, fontFamily = Grotesk)
    if (devices.isEmpty()) Text(stringResource(R.string.receiver_paired_empty), color = Color.White)
    LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      items(devices, key = { it.fingerprint }) { device ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(device.name, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(deviceDetail(device), color = Brand.SecondaryOnNavy)
          }
          TvButton(
            stringResource(R.string.receiver_paired_delete),
            onClick = { onAskDelete(device) },
            modifier = if (device == devices.first()) Modifier.focusRequester(focus) else Modifier,
          )
        }
      }
    }
    TvButton(
      stringResource(R.string.receiver_paired_close),
      onClick = onClose,
      modifier = if (devices.isEmpty()) Modifier.focusRequester(focus) else Modifier,
    )
  }
}

/** Yanlislikla silmeye karsi onay; odak "Vazgec"te baslar. */
@Composable
private fun ConfirmDelete(device: PairedDevice, onConfirm: () -> Unit, onCancel: () -> Unit) {
  val focus = remember { FocusRequester() }
  LaunchedEffect(Unit) {
    withFrameNanos {}
    runCatching { focus.requestFocus() }
  }
  Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Text(
      stringResource(R.string.receiver_paired_confirm, device.name),
      color = Color.White,
      style = MaterialTheme.typography.headlineSmall,
    )
    Text(stringResource(R.string.receiver_paired_confirm_detail), color = Brand.SecondaryOnNavy)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      TvButton(stringResource(R.string.receiver_paired_cancel), onClick = onCancel, modifier = Modifier.focusRequester(focus))
      TvButton(stringResource(R.string.receiver_paired_delete), onClick = onConfirm)
    }
  }
}

@Composable
private fun deviceDetail(device: PairedDevice): String {
  val format = DateFormat.getMediumDateFormat(androidx.compose.ui.platform.LocalContext.current)
  val last = device.lastConnectedMs
  return if (last != null) {
    stringResource(R.string.receiver_paired_last, format.format(Date(last)))
  } else {
    stringResource(R.string.receiver_paired_since, format.format(Date(device.pairedAtMs)))
  }
}

/**
 * Kumanda icin dugme (lacivert zeminde): beyaz cerceveli; odaktayken turkuaz zemin, lacivert yazi ve
 * biraz buyur, uzaktan secilebilsin.
 */
@Composable
internal fun TvButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  var focused by remember { mutableStateOf(false) }
  val shape = RoundedCornerShape(14.dp)
  Text(
    text,
    color = if (focused) Brand.Navy else Brand.White,
    style = MaterialTheme.typography.titleMedium,
    modifier = modifier
      .onFocusChanged { focused = it.isFocused }
      .scale(if (focused) 1.06f else 1f)
      .background(if (focused) Brand.Turquoise else Color.Transparent, shape)
      .border(2.dp, if (focused) Brand.Turquoise else Brand.White, shape)
      .clickable(onClick = onClick)
      .padding(horizontal = 24.dp, vertical = 12.dp),
  )
}

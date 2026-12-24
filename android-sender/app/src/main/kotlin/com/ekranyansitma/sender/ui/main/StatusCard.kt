package com.ekranyansitma.sender.ui.main

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ekranyansitma.protocol.ControlMessage.PlaybackMode
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.capture.AudioStatus
import com.ekranyansitma.sender.capture.CaptureState
import com.ekranyansitma.sender.capture.StatusTexts
import com.ekranyansitma.sender.capture.StopReason
import com.ekranyansitma.sender.stream.LinkStatus
import com.ekranyansitma.sender.ui.theme.Brand

/**
 * Yansitma surerken ust alanda, "Durdur" dugmesinin ALTINDA: baglanti, mod ve ses durumu. Dugme, degisken
 * uzunluktaki metnin ustundedir: metin degisince dugme yer degistirip dokunmayi kacirtmasin
 * (docs/test-sonuclari/2026-12-12-faz4-adim7-yeniden-baglanma.md).
 */
@Composable
internal fun RunningStatus(state: CaptureState.Running, link: LinkStatus?, mode: PlaybackMode) {
  val context = LocalContext.current
  Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    link?.let {
      // Sorun varsa (TV'ye ulasilamiyor, ekran koruyucu) metin beyaz kutuda ve uyari renginde: turkuazda kaybolmasin
      val warning = it.screensaver || (!it.connected && it.problem != null)
      val text = StatusTexts.link(context, it)
      Text(
        text,
        color = if (warning) Brand.Warning else Brand.Navy,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.SemiBold,
        // Oneri listesi (madde isaretli satirlar) ortalaninca daginik duruyor; liste varsa sola hizali
        textAlign = if ('\n' in text) TextAlign.Start else TextAlign.Center,
        modifier = if (warning) Modifier.background(Brand.White, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 12.dp) else Modifier,
      )
    }
    Text(
      stringResource(if (mode == PlaybackMode.FILM) R.string.mode_current_film else R.string.mode_current_low_latency),
      color = Brand.Navy,
      style = MaterialTheme.typography.bodyMedium,
    )
    // Baglanti yokken "ses gonderiliyor" denmez; sesin neden kapali oldugu ise her zaman gosterilir
    if (link?.connected == true || state.audio != AudioStatus.ON) {
      Text(StatusTexts.audio(context, state.audio), color = Brand.Navy, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
    if (state.audio == AudioStatus.NO_PERMISSION) {
      OutlineAction(stringResource(R.string.audio_open_settings), onClick = { openAppSettings(context) })
    }
  }
}

/**
 * Yansitma kullanici istemeden durduysa nedeni ve sonraki adim (alt alanin basinda, uyari renginde).
 *
 * @param onReconnect son TV'ye yeniden baglanilabiliyorsa; degilse `null`.
 * @param onRepair eslesmesi silinen TV agda gorunuyorsa yeniden eslesme; degilse `null`.
 */
@Composable
internal fun StatusCard(state: CaptureState, onReconnect: (() -> Unit)?, onRepair: (() -> Unit)?) {
  val context = LocalContext.current
  when (state) {
    CaptureState.Idle, is CaptureState.Running -> Unit
    is CaptureState.Replaced -> Panel(stringResource(R.string.stopped_title)) {
      Text(stringResource(R.string.capture_state_replaced, state.by), style = MaterialTheme.typography.bodyLarge)
      ReconnectButton(onReconnect)
    }
    is CaptureState.Stopped -> Panel(stringResource(R.string.stopped_title)) {
      Text(StatusTexts.stopped(context, state.reason, state.receiver, state.detail), style = MaterialTheme.typography.bodyLarge)
      if (onRepair != null) {
        Button(onClick = onRepair, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.repair)) }
      } else {
        ReconnectButton(onReconnect, if (state.reason == StopReason.TV_NOT_RESPONDING) R.string.capture_retry else R.string.capture_reconnect)
      }
    }
  }
}

/** Telefonun bu uygulamaya ait ayar sayfasi (izinler oradan verilir). */
private fun openAppSettings(context: Context) {
  val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
  runCatching { context.startActivity(intent) }
}

@Composable
private fun ReconnectButton(onReconnect: (() -> Unit)?, label: Int = R.string.capture_reconnect) {
  if (onReconnect == null) return
  Button(onClick = onReconnect, modifier = Modifier.fillMaxWidth()) { Text(stringResource(label)) }
}

@Composable
private fun Panel(title: String, content: @Composable () -> Unit) {
  val scheme = MaterialTheme.colorScheme
  Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(scheme.errorContainer, scheme.onErrorContainer)) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
      content()
    }
  }
}

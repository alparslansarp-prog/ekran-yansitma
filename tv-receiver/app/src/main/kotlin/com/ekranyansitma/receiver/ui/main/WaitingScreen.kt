package com.ekranyansitma.receiver.ui.main

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ekranyansitma.protocol.pairing.PinGate
import com.ekranyansitma.receiver.R
import com.ekranyansitma.receiver.stream.SecureReceiver
import com.ekranyansitma.receiver.ui.theme.Brand
import com.ekranyansitma.receiver.ui.theme.Grotesk
import com.ekranyansitma.receiver.ui.theme.Inter
import com.ekranyansitma.receiver.ui.theme.TABULAR_FIGURES
import kotlinx.coroutines.delay

/**
 * Bekleme ekrani ("C · Turkuaz vurgu"): solda turkuaz panelde QR, sagda lacivert panelde uc adim.
 *
 * PIN istenince PIN, QR'in YERINDE ayni kutuda gosterilir; hicbir seyin ustune binmez. PIN yolu kilitliyken
 * QR kutuda kalir (QR yolu aciktir), geri sayim kutunun icinde QR'in altindadir.
 *
 * TV guvenli alani: icerik kenarlardan %5 iceride (960x540 dp'de yanlarda 48, ust-altta 27 dp; kalite
 * maddesi TV-OV); panel zeminleri kenara kadar uzanir.
 *
 * @param tvName telefonun listesinde gorunen ad; yayin henuz yoksa `null`.
 * @param warnings ag adresi yok, yayin basarisiz gibi kullanicinin bilmesi gereken durumlar.
 * @param techInfo yalnizca debug derlemesinde gosterilen satirlar.
 */
@Composable
internal fun WaitingScreen(
  qrText: String?,
  pinPrompt: SecureReceiver.PinPrompt?,
  pinLockedUntil: Long?,
  tvName: String?,
  warnings: List<String>,
  techInfo: List<String>,
  pairedButton: @Composable () -> Unit,
) {
  Row(Modifier.fillMaxSize()) {
    Box(
      Modifier.weight(LEFT_WEIGHT).fillMaxHeight().background(Brand.Turquoise).padding(start = 48.dp, end = 24.dp, top = 27.dp, bottom = 27.dp),
    ) {
      Row(Modifier.align(Alignment.TopStart), verticalAlignment = Alignment.CenterVertically) {
        // Acik (turkuaz) zemin icin isaret; kenar boslugu eski basligin hizasini korur
        Image(painterResource(R.drawable.ic_feyluno_mark_on_light), contentDescription = null, modifier = Modifier.padding(start = 14.dp, end = 12.dp, top = 13.dp, bottom = 13.dp).size(30.dp))
        Text(stringResource(R.string.app_name), color = Brand.Navy, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 24.sp)
      }
      PairingBox(qrText, pinPrompt, pinLockedUntil, Modifier.align(Alignment.Center).padding(top = 40.dp))
    }
    Column(
      Modifier.weight(1f - LEFT_WEIGHT).fillMaxHeight().background(Brand.Navy).padding(start = 40.dp, end = 48.dp, top = 27.dp, bottom = 27.dp),
    ) {
      Text(
        stringResource(R.string.waiting_title),
        color = Brand.White,
        fontFamily = Grotesk,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        modifier = Modifier.padding(top = 24.dp),
      )
      Column(Modifier.padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Step(1, stringResource(R.string.waiting_step_1))
        Step(2, stringResource(R.string.waiting_step_2))
        // PIN gosterilirken ucuncu adim PIN'i anlatir; PIN kaybolunca eski metne doner
        Step(3, stringResource(if (pinPrompt != null) R.string.waiting_step_3_pin else R.string.waiting_step_3))
      }
      // PIN zaten ekrandayken "PIN, kodun yerinde gorunur" notu gereksiz
      if (pinPrompt == null) {
        Text(stringResource(R.string.waiting_pin_note), color = Brand.SecondaryOnNavy, fontSize = 14.sp, modifier = Modifier.padding(top = 20.dp))
      }
      if (tvName != null) {
        Text(stringResource(R.string.waiting_tv_name, tvName), color = Brand.SecondaryOnNavy, fontSize = 14.sp, modifier = Modifier.padding(top = if (pinPrompt == null) 6.dp else 20.dp))
      }
      warnings.forEach { Text(it, color = Brand.Turquoise, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp)) }
      techInfo.forEach { Text(it, color = Brand.SecondaryOnNavy, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
      Spacer(Modifier.weight(1f))
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        pairedButton()
        Spacer(Modifier.weight(1f))
        // TV'de tarayici olmayabilir: adres yazili gosterilir
        Text(stringResource(R.string.waiting_privacy), color = Brand.SecondaryOnNavy, fontSize = 14.sp)
      }
    }
  }
}

@Composable
private fun Step(number: Int, text: String) {
  Row(verticalAlignment = Alignment.Top) {
    Text("$number", color = Brand.Turquoise, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 30.sp, modifier = Modifier.width(36.dp))
    Text(text, color = Brand.White, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium)
  }
}

/** Beyaz kutu: QR (5 dk'da bir yenilenir) ya da eslesme PIN'i; ustunde ve altinda birer satir aciklama. */
@Composable
private fun PairingBox(qrText: String?, pinPrompt: SecureReceiver.PinPrompt?, pinLockedUntil: Long?, modifier: Modifier = Modifier) {
  val lockSeconds = if (pinPrompt == null) lockSecondsLeft(pinLockedUntil) else 0
  Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    if (pinPrompt != null) {
      Text(
        stringResource(R.string.receiver_pin_request, pinPrompt.deviceName),
        color = Brand.Navy,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(bottom = 12.dp),
      )
    }
    Column(
      Modifier.size(BOX_DP.dp).background(Brand.White, RoundedCornerShape(24.dp)),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      when {
        pinPrompt != null -> {
          // Odadan okunabilsin diye buyuk
          Text(
            pinPrompt.pin.chunked(3).joinToString(" "),
            color = Brand.Navy,
            fontFamily = Inter,
            fontWeight = FontWeight.Bold,
            fontSize = 56.sp,
            style = TextStyle(fontFeatureSettings = TABULAR_FIGURES),
          )
          if (pinPrompt.attemptsLeft < PinGate.MAX_ATTEMPTS) {
            Text(
              stringResource(R.string.receiver_pin_attempts, pinPrompt.attemptsLeft),
              color = Brand.Warning,
              fontSize = 16.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(top = 8.dp),
            )
          }
        }
        qrText != null -> {
          val qrSize = if (lockSeconds > 0) BOX_DP - 64 else BOX_DP - 24
          QrCode(qrText, stringResource(R.string.receiver_qr_description), Modifier.size(qrSize.dp))
          if (lockSeconds > 0) {
            Text(
              stringResource(R.string.waiting_pin_locked, lockSeconds),
              color = Brand.Warning,
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
              style = TextStyle(fontFeatureSettings = TABULAR_FIGURES),
            )
          }
        }
      }
    }
    Text(
      when {
        pinPrompt != null -> stringResource(R.string.receiver_pin_instruction)
        lockSeconds > 0 -> stringResource(R.string.waiting_pin_locked_detail)
        else -> stringResource(R.string.waiting_scan)
      },
      color = Brand.Navy,
      fontSize = 18.sp,
      fontWeight = FontWeight.SemiBold,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 12.dp),
    )
  }
}

/** Cok fazla yanlis PIN (v1.0.10): PIN yolu kilitliyken kalan saniye; sure dolunca 0. */
@Composable
private fun lockSecondsLeft(untilMs: Long?): Int {
  if (untilMs == null) return 0
  var secondsLeft by remember(untilMs) { mutableStateOf(secondsUntil(untilMs)) }
  LaunchedEffect(untilMs) {
    while (secondsLeft > 0) {
      delay(1_000)
      secondsLeft = secondsUntil(untilMs)
    }
  }
  return secondsLeft
}

private fun secondsUntil(untilMs: Long): Int = ((untilMs - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0).toInt()

private const val LEFT_WEIGHT = 0.39f
private const val BOX_DP = 290

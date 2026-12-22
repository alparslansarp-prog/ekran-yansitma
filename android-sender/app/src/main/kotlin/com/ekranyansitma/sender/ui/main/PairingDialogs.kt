package com.ekranyansitma.sender.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ekranyansitma.protocol.pairing.QrPayload
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.pairing.PinPairingController
import com.ekranyansitma.sender.pairing.QrPairingController
import com.ekranyansitma.sender.ui.qr.QrScanner
import com.ekranyansitma.sender.ui.theme.Brand
import com.ekranyansitma.sender.ui.theme.Inter
import com.ekranyansitma.sender.ui.theme.TABULAR_FIGURES
import kotlinx.coroutines.delay

// Eslesme pencereleri: PIN, QR tarama, baglantiyla gelen eslesmenin onayi ve sonuclar.

/** Kamera izni reddedildi veya kamera acilamadi: QR olmadan PIN ile eslesme anlatilir. */
internal sealed interface CameraProblem {
  data object Denied : CameraProblem

  data class Unavailable(val message: String) : CameraProblem
}

@Composable
internal fun CameraProblemDialog(problem: CameraProblem, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(stringResource(if (problem is CameraProblem.Denied) R.string.qr_camera_denied_title else R.string.qr_camera_unavailable_title))
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (problem is CameraProblem.Unavailable) Text(problem.message)
        Text(stringResource(R.string.qr_use_pin))
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.pin_ok)) } },
  )
}

/**
 * Baglantiyla gelen eslesme icin onay. Ad ve adres baglantidan gelir (guvenilmez): kontrol karakterleri
 * atilir, kisaltilir. Onaydan sonra yalnizca eslesilir; yansitma kendiliginden baslamaz.
 */
@Composable
internal fun LinkConfirmDialog(payload: QrPayload, onConfirm: () -> Unit, onDismiss: () -> Unit) {
  val name = payload.name?.filterNot { it.isISOControl() }?.trim()?.take(MAX_LINK_NAME_CHARS)?.ifEmpty { null } ?: payload.host
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.link_confirm_title, name)) },
    text = { Text(stringResource(R.string.link_confirm_text, payload.host)) },
    confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.pin_submit)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.pin_cancel)) } },
  )
}

/**
 * PIN girisi: alti kutucuk, rakam klavyesi pencere acilinca kendiliginden gelir. Tek bir gorunmez metin alani
 * vardir; kutucuklar onun susudur (yapistirma ve silme dogal calisir).
 */
@Composable
private fun PinBoxes(pin: String, onChange: (String) -> Unit) {
  val focus = remember { FocusRequester() }
  val keyboard = LocalSoftwareKeyboardController.current
  val label = stringResource(R.string.pin_label)
  LaunchedEffect(Unit) {
    // Pencere yerlesmeden istenen odak klavyeyi acmiyor
    delay(KEYBOARD_DELAY_MS)
    runCatching { focus.requestFocus() }
    keyboard?.show()
  }
  BasicTextField(
    value = pin,
    onValueChange = onChange,
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
    cursorBrush = SolidColor(Color.Transparent),
    textStyle = TextStyle(color = Color.Transparent),
    modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = label },
    decorationBox = {
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(PIN_LENGTH) { index ->
          val shape = RoundedCornerShape(10.dp)
          // Siradaki kutucuk kalin cerceveyle belli olur
          val next = index == pin.length
          Box(
            Modifier
              .weight(1f)
              .height(52.dp)
              .background(if (index < pin.length) Brand.Segment else Brand.White, shape)
              .border(if (next) 3.dp else 2.dp, if (index <= pin.length) Brand.Navy else Brand.SecondaryOnNavy, shape),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              pin.getOrNull(index)?.toString().orEmpty(),
              color = Brand.Navy,
              fontFamily = Inter,
              fontWeight = FontWeight.SemiBold,
              fontSize = 24.sp,
              style = TextStyle(fontFeatureSettings = TABULAR_FIGURES),
            )
          }
        }
      }
    },
  )
}

/**
 * Android'in ekran paylasimi penceresinden once tek cumlelik yonlendirme (Android 14+: pencere varsayilan
 * olarak "Tek bir uygulamayi paylas" ile acilir).
 */
@Composable
internal fun ShareHintDialog(onContinue: () -> Unit, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.share_hint_title)) },
    text = { Text(stringResource(R.string.share_hint_text)) },
    confirmButton = { TextButton(onClick = onContinue) { Text(stringResource(R.string.audio_disclosure_continue)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.pin_cancel)) } },
  )
}

/** Tam ekran kamera onizlemesi; ilk okunan QR metni [onResult]'a gider. */
@Composable
internal fun QrScanDialog(onResult: (String) -> Unit, onError: (String) -> Unit, onDismiss: () -> Unit) {
  Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
      QrScanner(onResult = onResult, onError = onError, modifier = Modifier.fillMaxSize())
      // Hedef cercevesi yalniz yol gosterir; kod goruntunun her yerinde okunur
      Box(Modifier.align(Alignment.Center).size(240.dp).border(3.dp, Brand.Turquoise, RoundedCornerShape(24.dp)))
      Text(
        stringResource(R.string.qr_scan_instruction),
        color = Brand.White,
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .align(Alignment.TopCenter)
          .safeDrawingPadding()
          .padding(16.dp)
          .background(Brand.Navy, RoundedCornerShape(14.dp))
          .padding(horizontal = 20.dp, vertical = 14.dp),
      )
      // Kamera goruntusunun ustunde: turkuaz zemin, lacivert yazi
      Text(
        stringResource(R.string.pin_cancel),
        color = Brand.Navy,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .safeDrawingPadding()
          .padding(24.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(Brand.Turquoise)
          .clickable(role = Role.Button, onClick = onDismiss)
          .padding(horizontal = 40.dp, vertical = 14.dp),
      )
    }
  }
}

/** QR eslesmesinin sonucu; [state] Idle iken gosterilmez. */
@Composable
internal fun QrResultDialog(state: QrPairingController.State, onRescan: () -> Unit, onDismiss: () -> Unit) {
  if (state == QrPairingController.State.Idle) return
  val failed = state as? QrPairingController.State.Failed
  // Yeniden taramanin ise yarayacagi hatalar: yanlis/eski QR
  val canRescan = failed != null && failed.error in setOf(
    QrPairingController.Error.NOT_OURS,
    QrPairingController.Error.UNREADABLE,
    QrPairingController.Error.EXPIRED,
  )
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        when (state) {
          is QrPairingController.State.Connecting -> stringResource(R.string.pin_title, state.name)
          is QrPairingController.State.Done -> stringResource(R.string.pair_done_title)
          else -> stringResource(R.string.qr_failed_title)
        },
      )
    },
    text = {
      Text(
        when (state) {
          is QrPairingController.State.Connecting -> stringResource(R.string.pin_connecting)
          is QrPairingController.State.Done -> stringResource(R.string.pin_paired)
          is QrPairingController.State.Failed -> qrFailureText(state)
          QrPairingController.State.Idle -> ""
        },
      )
    },
    confirmButton = {
      if (canRescan) {
        TextButton(onClick = onRescan) { Text(stringResource(R.string.qr_rescan)) }
      } else if (state !is QrPairingController.State.Connecting) {
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.pin_ok)) }
      }
    },
    dismissButton = {
      if (canRescan || state is QrPairingController.State.Connecting) {
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.pin_cancel)) }
      }
    },
  )
}

@Composable
private fun qrFailureText(state: QrPairingController.State.Failed): String = when (state.error) {
  QrPairingController.Error.NOT_OURS -> stringResource(R.string.qr_error_not_ours)
  QrPairingController.Error.UNREADABLE -> stringResource(R.string.qr_error_unreadable)
  QrPairingController.Error.EXPIRED -> stringResource(R.string.qr_error_expired)
  QrPairingController.Error.WRONG_TV -> stringResource(R.string.qr_error_wrong_tv)
  QrPairingController.Error.NETWORK -> stringResource(R.string.pin_error_network, state.detail.orEmpty())
  QrPairingController.Error.REJECTED -> stringResource(R.string.pin_error_invalid, state.detail.orEmpty())
  QrPairingController.Error.STORE -> stringResource(R.string.pin_error_store, state.detail.orEmpty())
}

/** PIN eslesmesi penceresi; [state] Idle iken gosterilmez. */
@Composable
internal fun PinDialog(state: PinPairingController.State, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
  val name = when (state) {
    PinPairingController.State.Idle -> return
    is PinPairingController.State.Connecting -> state.name
    is PinPairingController.State.EnterPin -> state.name
    is PinPairingController.State.Checking -> state.name
    is PinPairingController.State.Paired -> state.name
    is PinPairingController.State.Failed -> state.name
  }
  // Ekran koruyucu uyarisi kalkinca yazilan PIN silinmesin: yalniz asama veya onceki sonuc degisince sifirlanir
  var pin by remember(state.javaClass, (state as? PinPairingController.State.EnterPin)?.notice) { mutableStateOf("") }
  val finished = state is PinPairingController.State.Paired || state is PinPairingController.State.Failed
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (state is PinPairingController.State.Paired) stringResource(R.string.pair_done_title) else stringResource(R.string.pin_title, name)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (state) {
          is PinPairingController.State.Connecting -> Text(stringResource(R.string.pin_connecting))
          is PinPairingController.State.Checking -> Text(stringResource(R.string.pin_checking))
          is PinPairingController.State.Paired -> Text(stringResource(R.string.pin_paired))
          is PinPairingController.State.Failed -> Text(failureText(state))
          is PinPairingController.State.EnterPin -> {
            state.notice?.let { Text(noticeText(it), color = Brand.Warning, fontWeight = FontWeight.SemiBold) }
            if (state.screensaver) {
              Text(stringResource(R.string.pin_tv_screensaver), color = Brand.Warning, fontWeight = FontWeight.SemiBold)
            }
            Text(stringResource(R.string.pin_instruction))
            PinBoxes(
              pin,
              onChange = { typed ->
                val clean = typed.filter(Char::isDigit).take(PIN_LENGTH)
                // Altinci hane girilince kendiliginden denenir; "Esles" dugmesi de durur
                val completed = clean.length == PIN_LENGTH && pin.length < PIN_LENGTH
                pin = clean
                if (completed) onSubmit(clean)
              },
            )
          }
          PinPairingController.State.Idle -> Unit
        }
      }
    },
    confirmButton = {
      when {
        finished -> TextButton(onClick = onDismiss) { Text(stringResource(R.string.pin_ok)) }
        state is PinPairingController.State.EnterPin ->
          TextButton(onClick = { onSubmit(pin) }, enabled = pin.length == PIN_LENGTH) { Text(stringResource(R.string.pin_submit)) }
        else -> Unit
      }
    },
    dismissButton = {
      if (!finished) TextButton(onClick = onDismiss) { Text(stringResource(R.string.pin_cancel)) }
    },
  )
}

@Composable
private fun noticeText(notice: PinPairingController.Notice): String = when (notice) {
  is PinPairingController.Notice.WrongPin -> stringResource(R.string.pin_wrong, notice.attemptsLeft)
  PinPairingController.Notice.Renewed -> stringResource(R.string.pin_renewed)
  PinPairingController.Notice.TimedOut -> stringResource(R.string.pin_timed_out)
}

@Composable
private fun failureText(state: PinPairingController.State.Failed): String = when (state.error) {
  PinPairingController.Error.NETWORK -> stringResource(R.string.pin_error_network, state.detail.orEmpty())
  PinPairingController.Error.BUSY -> stringResource(R.string.pin_error_busy)
  PinPairingController.Error.ALREADY_PAIRED -> stringResource(R.string.pin_error_already_paired)
  PinPairingController.Error.NOT_VERIFIED -> stringResource(R.string.pin_error_not_verified)
  PinPairingController.Error.INVALID -> stringResource(R.string.pin_error_invalid, state.detail.orEmpty())
  PinPairingController.Error.STORE -> stringResource(R.string.pin_error_store, state.detail.orEmpty())
  PinPairingController.Error.LOCKED_AFTER_WRONG -> stringResource(R.string.pin_error_locked_after_wrong, state.retryAfterSec ?: 0)
  PinPairingController.Error.LOCKED -> stringResource(R.string.pin_error_locked, state.retryAfterSec ?: 0)
}

private const val PIN_LENGTH = 6
private const val KEYBOARD_DELAY_MS = 150L
private const val MAX_LINK_NAME_CHARS = 40

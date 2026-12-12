package com.ekranyansitma.sender.ui.main

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ekranyansitma.protocol.ControlMessage.PlaybackMode
import com.ekranyansitma.protocol.Discovery
import com.ekranyansitma.protocol.Protocol
import com.ekranyansitma.protocol.pairing.PairingRecords
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.capture.CaptureSession
import com.ekranyansitma.sender.capture.CaptureState
import com.ekranyansitma.sender.capture.ScreenCaptureService
import com.ekranyansitma.sender.discovery.FoundReceiver
import com.ekranyansitma.sender.discovery.ReceiverBrowser
import com.ekranyansitma.sender.discovery.ReceiverList
import com.ekranyansitma.protocol.pairing.QrPayload
import com.ekranyansitma.sender.pairing.PairingLinks
import com.ekranyansitma.sender.pairing.PairingStore
import com.ekranyansitma.sender.pairing.PinPairingClient
import com.ekranyansitma.sender.pairing.PinPairingController
import com.ekranyansitma.sender.pairing.QrPairingClient
import com.ekranyansitma.sender.pairing.QrPairingController
import com.ekranyansitma.sender.security.DeviceIdentity
import com.ekranyansitma.sender.stream.DeviceName
import com.ekranyansitma.sender.stream.StreamSender
import com.ekranyansitma.sender.stream.Transport
import com.ekranyansitma.sender.ui.qr.QrScanner
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/** Gecici test ekrani: ekran yakalamayi baslatir/durdurur ve kodlayici istatistiklerini gosterir. */
@Composable
fun MainScreen(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val state by CaptureSession.state.collectAsStateWithLifecycle()
  var stats by remember { mutableStateOf(CaptureSession.stats.snapshot()) }

  LaunchedEffect(state) {
    while (state is CaptureState.Running) {
      stats = CaptureSession.stats.snapshot()
      delay(1_000)
    }
    stats = CaptureSession.stats.snapshot()
  }

  val link by CaptureSession.link.collectAsStateWithLifecycle()
  val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
  var target by rememberSaveable { mutableStateOf(prefs.getString(PREF_TARGET, "").orEmpty()) }
  val playbackMode by CaptureSession.playbackMode.collectAsStateWithLifecycle()
  // Agdaki TV'ler yalnizca ekran ondeyken aranir (pil); yansitma surerken liste gizli
  val browser = remember { ReceiverBrowser(context.applicationContext) }
  LifecycleStartEffect(browser) {
    browser.start()
    onStopOrDispose { browser.stop() }
  }
  val found by browser.receivers.collectAsStateWithLifecycle()
  // Daha once dogrulanmis baglantiyla kaydedilen TV'ler: secilince parmak izi buradan gelir
  val pairingStore = remember { PairingStore.get(context.applicationContext) }
  val records by pairingStore.records.collectAsStateWithLifecycle(initialValue = PairingRecords())
  var selected by remember { mutableStateOf<FoundReceiver?>(null) }
  val browseState by browser.state.collectAsStateWithLifecycle()
  // Kayitli olmayan TV'ye dokununca PIN eslesmesi (FAZ 4 adim 5); basarida TV kaydedilir
  val pinPairing = remember {
    PinPairingController(
      opener = PinPairingClient({ DeviceIdentity.getOrCreate() }, DeviceName.get(context)),
      onPaired = { receiver, fingerprint -> runBlocking { pairingStore.pair(receiver.info.name, fingerprint, receiver.info.id) } },
    )
  }
  DisposableEffect(pinPairing) { onDispose { pinPairing.cancel() } }
  val pinState by pinPairing.state.collectAsStateWithLifecycle()
  var pairingWith by remember { mutableStateOf<FoundReceiver?>(null) }
  LaunchedEffect(pinState) {
    val receiver = pairingWith
    if (pinState is PinPairingController.State.Paired && receiver != null) {
      target = ReceiverList.targetFor(receiver, target, pairingStore.current())
      selected = receiver
      prefs.edit { putString(PREF_TARGET, target) }
    }
  }
  // QR ile eslesme (FAZ 4 adim 6): kamera izni YALNIZCA "QR tara"ya basilinca istenir; reddedilirse PIN yolu
  val qrPairing = remember {
    QrPairingController(
      client = QrPairingClient({ DeviceIdentity.getOrCreate() }, DeviceName.get(context)),
      onPaired = { tv -> runBlocking { pairingStore.pair(tv.name, tv.fingerprint, tv.id) } },
    )
  }
  val qrState by qrPairing.state.collectAsStateWithLifecycle()
  var scanning by remember { mutableStateOf(false) }
  var cameraProblem by remember { mutableStateOf<CameraProblem?>(null) }
  val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) scanning = true else cameraProblem = CameraProblem.Denied
  }
  fun scanQr() {
    qrPairing.reset()
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
      scanning = true
    } else {
      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }
  // Telefonun kendi kamerasiyla okunan QR (ekranyansit://pair baglantisi): once onay, sonra eslesme
  val pendingLink by PairingLinks.pending.collectAsStateWithLifecycle()
  val linkPayload = remember(pendingLink) { pendingLink?.let(QrPayload::parse) }
  LaunchedEffect(pendingLink) {
    val text = pendingLink ?: return@LaunchedEffect
    // Bicimi bozuk baglanti hic baglanmadan hata olarak gosterilir (QrPairingController agla konusmaz)
    if (linkPayload == null) {
      PairingLinks.consume()
      qrPairing.start(text)
    }
  }

  LaunchedEffect(qrState) {
    val done = qrState as? QrPairingController.State.Done ?: return@LaunchedEffect
    val tv = done.paired
    target = tv.target
    selected = FoundReceiver(serviceName = "", info = Discovery.Receiver(tv.name, tv.id, Protocol.VERSION), host = tv.host, port = tv.port)
    prefs.edit { putString(PREF_TARGET, target) }
  }

  LaunchedEffect(Unit) {
    // Kayitli secimi geri yukle (varsayilan Film)
    prefs.getString(PREF_MODE, null)?.let { saved ->
      PlaybackMode.entries.firstOrNull { it.name == saved }?.let { CaptureSession.setPlaybackMode(it) }
    }
  }

  val projectionManager = remember { context.getSystemService(MediaProjectionManager::class.java) }
  val projectionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
    val data = result.data
    if (result.resultCode == Activity.RESULT_OK && data != null) {
      prefs.edit { putString(PREF_TARGET, target.trim()) }
      // Hedef elle baska adrese degistirildiyse secilen TV'nin adi/kimligi kullanilmaz
      val chosen = selected?.takeIf { target.trim().startsWith("${it.host}:${it.port}#") }
      ScreenCaptureService.start(context, result.resultCode, data, target, chosen?.info?.name, chosen?.info?.id)
    }
  }
  // Izinler reddedilse de yakalama calisir: bildirim izni yoksa "Durdur" bildirimi gorunmez,
  // ses izni (RECORD_AUDIO) yoksa yalnizca goruntu gonderilir
  val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
    projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
  }

  fun startCapture() {
    val wanted = buildList {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
      add(Manifest.permission.RECORD_AUDIO)
    }
    val missing = wanted.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
    if (missing.isNotEmpty()) {
      permissionLauncher.launch(missing.toTypedArray())
    } else {
      projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }
  }

  Column(
    modifier = modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)

    val statusText = when (val s = state) {
      CaptureState.Idle -> stringResource(R.string.capture_state_idle)
      is CaptureState.Failed -> stringResource(R.string.capture_state_failed, s.message)
      is CaptureState.Replaced -> stringResource(R.string.capture_state_replaced, s.by)
      is CaptureState.Running -> stringResource(
        R.string.capture_state_running,
        s.codecName, s.config.width, s.config.height, s.config.fps, s.config.bitrate / 1_000_000.0,
      ) + "\n" + s.audio
    }
    Text(statusText, style = MaterialTheme.typography.bodyLarge)

    val running = state is CaptureState.Running
    Text(stringResource(R.string.transport_name, Transport.NAME), style = MaterialTheme.typography.bodyMedium)
    if (Transport.AVAILABLE && !running) {
      OutlinedButton(onClick = ::scanQr) { Text(stringResource(R.string.qr_scan)) }
      Text(stringResource(R.string.receivers_title), style = MaterialTheme.typography.titleMedium)
      if (found.isEmpty()) {
        val status = when (val b = browseState) {
          is ReceiverBrowser.State.Failed -> stringResource(R.string.receivers_failed, b.errorCode)
          else -> stringResource(R.string.receivers_searching)
        }
        Text(status, style = MaterialTheme.typography.bodyMedium)
      }
      found.forEach { receiver ->
        val known = ReceiverList.isKnown(receiver, records)
        Text(
          receiverLabel(receiver, known),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = receiver.info.compatible) {
              if (known) {
                target = ReceiverList.targetFor(receiver, target, records)
                selected = receiver
              } else {
                pairingWith = receiver
                pinPairing.start(receiver)
              }
            }
            .padding(vertical = 8.dp),
        )
      }
    }
    if (Transport.AVAILABLE) {
      OutlinedTextField(
        value = target,
        onValueChange = { target = it },
        label = { Text(stringResource(R.string.target_label)) },
        placeholder = { Text("192.168.1.20") },
        singleLine = true,
        enabled = !running,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
      )
    }
    // Yansitma sirasinda da degistirilebilir; alici hemen uygular
    Column(Modifier.selectableGroup()) {
      Text(stringResource(R.string.mode_title), style = MaterialTheme.typography.titleMedium)
      listOf(
        PlaybackMode.FILM to R.string.mode_film,
        PlaybackMode.LOW_LATENCY to R.string.mode_low_latency,
      ).forEach { (mode, label) ->
        Row(
          Modifier
            .selectable(
              selected = playbackMode == mode,
              onClick = {
                prefs.edit { putString(PREF_MODE, mode.name) }
                CaptureSession.setPlaybackMode(mode)
              },
              role = Role.RadioButton,
            )
            .padding(vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RadioButton(selected = playbackMode == mode, onClick = null)
          Text(stringResource(label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
        }
      }
    }
    // Dugme degisken uzunluktaki baglanti metninin USTUNDE: metin degisince "Durdur" yer degistirmesin
    // (docs/test-sonuclari/2026-12-12-faz4-adim7-yeniden-baglanma.md, "Durdur" incelemesi)
    Button(onClick = { if (running) ScreenCaptureService.stop(context) else startCapture() }) {
      Text(
        stringResource(
          when {
            running -> R.string.capture_stop
            state is CaptureState.Replaced -> R.string.capture_reconnect
            else -> R.string.capture_start
          },
        ),
      )
    }
    link?.let { Text(linkText(it), style = MaterialTheme.typography.bodyLarge) }

    Text(
      stringResource(
        R.string.capture_stats,
        stats.frames, stats.keyframes, stats.configs, stats.averageFps, stats.averageBitrate / 1_000_000,
      ),
      style = MaterialTheme.typography.bodyLarge,
    )
  }

  if (scanning) {
    QrScanDialog(
      onResult = { text ->
        scanning = false
        qrPairing.start(text)
      },
      onError = { message ->
        scanning = false
        cameraProblem = CameraProblem.Unavailable(message)
      },
      onDismiss = { scanning = false },
    )
  }
  val confirmLink = pendingLink
  if (confirmLink != null && linkPayload != null) {
    LinkConfirmDialog(
      payload = linkPayload,
      onConfirm = {
        PairingLinks.consume()
        qrPairing.start(confirmLink)
      },
      onDismiss = { PairingLinks.consume() },
    )
  }
  cameraProblem?.let { problem -> CameraProblemDialog(problem, onDismiss = { cameraProblem = null }) }
  QrResultDialog(
    state = qrState,
    onRescan = ::scanQr,
    onDismiss = { qrPairing.reset() },
  )

  pairingWith?.let { receiver ->
    PinDialog(
      state = pinState,
      onSubmit = { pin -> pinPairing.submit(receiver, pin) },
      onDismiss = {
        pinPairing.cancel()
        pairingWith = null
      },
    )
  }
}

/** Kamera izni reddedildi veya kamera acilamadi: QR olmadan PIN ile eslesme anlatilir. */
private sealed interface CameraProblem {
  data object Denied : CameraProblem

  data class Unavailable(val message: String) : CameraProblem
}

@Composable
private fun CameraProblemDialog(problem: CameraProblem, onDismiss: () -> Unit) {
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
private fun LinkConfirmDialog(payload: QrPayload, onConfirm: () -> Unit, onDismiss: () -> Unit) {
  val name = payload.name?.filterNot { it.isISOControl() }?.trim()?.take(MAX_LINK_NAME_CHARS)?.ifEmpty { null } ?: payload.host
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.link_confirm_title, name)) },
    text = { Text(stringResource(R.string.link_confirm_text, payload.host)) },
    confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.pin_submit)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.pin_cancel)) } },
  )
}

/** Tam ekran kamera onizlemesi; ilk okunan QR metni [onResult]'a gider. */
@Composable
private fun QrScanDialog(onResult: (String) -> Unit, onError: (String) -> Unit, onDismiss: () -> Unit) {
  Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
      QrScanner(onResult = onResult, onError = onError, modifier = Modifier.fillMaxSize())
      Text(
        stringResource(R.string.qr_scan_instruction),
        color = Color.White,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.align(Alignment.TopCenter).safeDrawingPadding().background(Color(0x99000000)).padding(16.dp),
      )
      Button(onClick = onDismiss, modifier = Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(24.dp)) {
        Text(stringResource(R.string.pin_cancel))
      }
    }
  }
}

/** QR eslesmesinin sonucu; [state] Idle iken gosterilmez. */
@Composable
private fun QrResultDialog(state: QrPairingController.State, onRescan: () -> Unit, onDismiss: () -> Unit) {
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
          is QrPairingController.State.Done -> stringResource(R.string.pin_title, state.paired.name)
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
private fun PinDialog(state: PinPairingController.State, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
  val name = when (state) {
    PinPairingController.State.Idle -> return
    is PinPairingController.State.Connecting -> state.name
    is PinPairingController.State.EnterPin -> state.name
    is PinPairingController.State.Checking -> state.name
    is PinPairingController.State.Paired -> state.name
    is PinPairingController.State.Failed -> state.name
  }
  var pin by remember(state) { mutableStateOf("") }
  val finished = state is PinPairingController.State.Paired || state is PinPairingController.State.Failed
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.pin_title, name)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (state) {
          is PinPairingController.State.Connecting -> Text(stringResource(R.string.pin_connecting))
          is PinPairingController.State.Checking -> Text(stringResource(R.string.pin_checking))
          is PinPairingController.State.Paired -> Text(stringResource(R.string.pin_paired))
          is PinPairingController.State.Failed -> Text(failureText(state))
          is PinPairingController.State.EnterPin -> {
            state.notice?.let { Text(noticeText(it), color = MaterialTheme.colorScheme.error) }
            Text(stringResource(R.string.pin_instruction))
            OutlinedTextField(
              value = pin,
              onValueChange = { typed -> pin = typed.filter(Char::isDigit).take(PIN_LENGTH) },
              label = { Text(stringResource(R.string.pin_label)) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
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
}

@Composable
private fun receiverLabel(receiver: FoundReceiver, known: Boolean): String =
  if (receiver.info.compatible && known) {
    stringResource(R.string.receivers_item_known, receiver.info.name, receiver.host)
  } else if (receiver.info.compatible) {
    stringResource(R.string.receivers_item_new, receiver.info.name, receiver.host)
  } else {
    stringResource(R.string.receivers_incompatible, receiver.info.name)
  }

@Composable
private fun linkText(link: StreamSender.State): String = when (link) {
  StreamSender.State.Connecting -> stringResource(R.string.link_connecting)
  StreamSender.State.Connected -> stringResource(R.string.link_connected)
  is StreamSender.State.Failed -> stringResource(R.string.link_failed, link.reason.orEmpty())
  is StreamSender.State.Replaced -> stringResource(R.string.capture_state_replaced, link.by)
}

private const val PIN_LENGTH = 6
private const val MAX_LINK_NAME_CHARS = 40
private const val PREFS_NAME = "sender"
private const val PREF_TARGET = "target"
private const val PREF_MODE = "playback_mode"

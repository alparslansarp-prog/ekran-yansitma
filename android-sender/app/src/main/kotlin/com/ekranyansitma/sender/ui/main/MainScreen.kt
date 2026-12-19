package com.ekranyansitma.sender.ui.main

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ekranyansitma.protocol.ControlMessage.PlaybackMode
import com.ekranyansitma.protocol.pairing.PairingRecords
import com.ekranyansitma.protocol.pairing.QrPayload
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.capture.CaptureSession
import com.ekranyansitma.sender.capture.CaptureState
import com.ekranyansitma.sender.capture.ScreenCaptureService
import com.ekranyansitma.sender.capture.StopReason
import com.ekranyansitma.sender.discovery.FoundReceiver
import com.ekranyansitma.sender.discovery.ReceiverBrowser
import com.ekranyansitma.sender.discovery.ReceiverList
import com.ekranyansitma.sender.pairing.PairingLinks
import com.ekranyansitma.sender.pairing.PairingStore
import com.ekranyansitma.sender.pairing.PinPairingClient
import com.ekranyansitma.sender.pairing.PinPairingController
import com.ekranyansitma.sender.pairing.QrPairingClient
import com.ekranyansitma.sender.pairing.QrPairingController
import com.ekranyansitma.sender.security.DeviceIdentity
import com.ekranyansitma.sender.stream.DeviceName
import com.ekranyansitma.sender.stream.Transport
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/** Ana ekran: yansitma durumu, agdaki TV'ler (Baglan / Esles), oynatma modu. */
@Composable
fun MainScreen(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
  val state by CaptureSession.state.collectAsStateWithLifecycle()
  val link by CaptureSession.link.collectAsStateWithLifecycle()
  val playbackMode by CaptureSession.playbackMode.collectAsStateWithLifecycle()
  val running = state is CaptureState.Running

  // Agdaki TV'ler yalnizca ekran ondeyken aranir (pil); yansitma surerken liste gizli
  val browser = remember { ReceiverBrowser(context.applicationContext) }
  LifecycleStartEffect(browser) {
    browser.start()
    onStopOrDispose { browser.stop() }
  }
  val found by browser.receivers.collectAsStateWithLifecycle()
  val browseState by browser.state.collectAsStateWithLifecycle()

  val pairingStore = remember { PairingStore.get(context.applicationContext) }
  val records by pairingStore.records.collectAsStateWithLifecycle(initialValue = PairingRecords())
  var last by remember { mutableStateOf(LastReceiver.load(prefs)) }
  fun keepLast(receiver: LastReceiver) {
    receiver.save(prefs)
    last = receiver
  }

  // PIN eslesmesi: kayitli olmayan TV'de "Esles"e basilinca
  val deviceName = remember { DeviceName.get(context) } // ayarlardan donunce ekran yeniden kurulur ve okunur
  val pinPairing = remember {
    PinPairingController(
      opener = PinPairingClient({ DeviceIdentity.getOrCreate() }, deviceName),
      onPaired = { receiver, fingerprint -> runBlocking { pairingStore.pair(receiver.info.name, fingerprint, receiver.info.id) } },
    )
  }
  DisposableEffect(pinPairing) { onDispose { pinPairing.cancel() } }
  val pinState by pinPairing.state.collectAsStateWithLifecycle()
  var pairingWith by remember { mutableStateOf<FoundReceiver?>(null) }
  fun startPinPairing(receiver: FoundReceiver) {
    pairingWith = receiver
    pinPairing.start(receiver)
  }
  LaunchedEffect(pinState) {
    val receiver = pairingWith
    // Ekran koruyucu uyarisi acikken TV'ye 2 sn'de bir sorulur; tusa basilinca uyari kalkar
    if ((pinState as? PinPairingController.State.EnterPin)?.screensaver == true && receiver != null) {
      while (true) {
        delay(SCREENSAVER_POLL_MS)
        pinPairing.refreshScreensaver(receiver)
      }
    }
    if (pinState is PinPairingController.State.Paired && receiver != null) {
      keepLast(receiver.toLast(pairingStore.current()))
    }
  }

  // QR ile eslesme: kamera izni YALNIZCA "QR tara"ya basilinca istenir; reddedilirse PIN yolu
  val qrPairing = remember {
    QrPairingController(
      client = QrPairingClient({ DeviceIdentity.getOrCreate() }, deviceName),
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
  // Telefonun kendi kamerasiyla okunan QR (feyluno://pair baglantisi): once onay, sonra eslesme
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
    val tv = (qrState as? QrPairingController.State.Done)?.paired ?: return@LaunchedEffect
    keepLast(LastReceiver(tv.target, tv.name, tv.id))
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
    // Hedef, sistem penceresi acilmadan once kaydedildi; ekran bu arada yeniden kurulmus olabilir
    val receiver = LastReceiver.load(prefs)
    if (result.resultCode == Activity.RESULT_OK && data != null && receiver != null) {
      ScreenCaptureService.start(context, result.resultCode, data, receiver.target, receiver.name, receiver.id)
    }
  }
  // Izinler reddedilse de yansitma calisir: bildirim izni yoksa "Durdur" bildirimi gorunmez,
  // ses izni (RECORD_AUDIO) yoksa yalnizca goruntu gonderilir
  val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
    projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
  }
  // Ses izni penceresinden once kisa aciklama gosterilir; bekleyen izinler "Devam"da istenir
  var audioDisclosure by rememberSaveable { mutableStateOf(false) }
  fun wantedPermissions() = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    add(Manifest.permission.RECORD_AUDIO)
  }.filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
  fun requestOrStart() {
    val missing = wantedPermissions()
    if (missing.isNotEmpty()) {
      if (Manifest.permission.RECORD_AUDIO in missing) prefs.edit { putBoolean(PREF_AUDIO_ASKED, true) }
      permissionLauncher.launch(missing.toTypedArray())
    } else {
      projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }
  }
  fun connect(receiver: LastReceiver) {
    keepLast(receiver)
    val disclose = needsAudioDisclosure(
      granted = Manifest.permission.RECORD_AUDIO !in wantedPermissions(),
      askedBefore = prefs.getBoolean(PREF_AUDIO_ASKED, false),
      showRationale = (context as? Activity)?.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) == true,
    )
    if (disclose) audioDisclosure = true else requestOrStart()
  }

  // Son TV hala eslesmisse yeniden baglanilabilir; agda goruluyorsa guncel adresi kullanilir
  val lastPaired = last?.takeIf { records.isPaired(it.fingerprint) }
  val lastId = last?.id ?: lastPaired?.let { records.find(it.fingerprint)?.id }
  val lastFound = lastId?.let { id -> found.firstOrNull { it.info.id == id } }
  val reconnect: (() -> Unit)? = lastPaired?.let { { connect(lastFound?.toLast(records) ?: it) } }
  val unpairedByTv = (state as? CaptureState.Stopped)?.reason == StopReason.NOT_PAIRED
  val repair: (() -> Unit)? = lastFound?.takeIf { unpairedByTv && lastPaired == null }?.let { { startPinPairing(it) } }

  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Text(
        stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings_title)) }
    }

    // "Yeniden eslesin" mesaji, yeniden eslesince gecersizdir
    val shownState = if (unpairedByTv && lastPaired != null) CaptureState.Idle else state
    StatusCard(shownState, link, playbackMode, onStop = { ScreenCaptureService.stop(context) }, onReconnect = reconnect, onRepair = repair)

    if (!running) {
      ReceiverSection(
        found = found,
        records = records,
        hidden = lastPaired?.takeIf { lastFound == null },
        searchError = (browseState as? ReceiverBrowser.State.Failed)?.errorCode,
        onConnect = { connect(it.toLast(records)) },
        onConnectHidden = { connect(it) },
        onPair = ::startPinPairing,
        onScanQr = ::scanQr,
      )
    }
    ModeSection(playbackMode) { mode ->
      prefs.edit { putString(PREF_MODE, mode.name) }
      CaptureSession.setPlaybackMode(mode)
    }
    Text(stringResource(R.string.limits_text), style = MaterialTheme.typography.bodySmall)

    if (Transport.DEBUG_TOOLS) {
      DebugSection(running, initialTarget = last?.target.orEmpty()) { target ->
        connect(LastReceiver(target, target.substringBefore('#'), id = null))
      }
    }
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
  if (audioDisclosure) {
    AudioDisclosureDialog(
      onContinue = {
        audioDisclosure = false
        requestOrStart()
      },
      onDismiss = { audioDisclosure = false },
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

/** Agda bulunan TV'nin baglanti bilgisi: adres kesiften, parmak izi eslesme kaydindan. */
private fun FoundReceiver.toLast(records: PairingRecords) =
  LastReceiver(ReceiverList.targetFor(this, records), info.name, info.id)

private const val SCREENSAVER_POLL_MS = 2_000L
private const val PREFS_NAME = "sender"
private const val PREF_MODE = "playback_mode"
private const val PREF_AUDIO_ASKED = "audio_permission_asked"

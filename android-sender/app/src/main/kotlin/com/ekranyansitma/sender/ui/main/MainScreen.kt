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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.ekranyansitma.sender.ui.theme.Brand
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
      // Kullanici pencereyi bir kez gecti: yonlendirme artik gosterilmez
      prefs.edit { putBoolean(PREF_SHARE_HINT_DONE, true) }
      ScreenCaptureService.start(context, result.resultCode, data, receiver.target, receiver.name, receiver.id)
    }
  }
  // Izinler reddedilse de yansitma calisir: bildirim izni yoksa "Durdur" bildirimi gorunmez,
  // ses izni (RECORD_AUDIO) yoksa yalnizca goruntu gonderilir
  // Android'in paylasim penceresinden once tek cumlelik yonlendirme: ilk basarili baslatmaya kadar
  var shareHint by rememberSaveable { mutableStateOf(false) }
  fun askProjection() {
    if (needsShareHint(Build.VERSION.SDK_INT, prefs.getBoolean(PREF_SHARE_HINT_DONE, false))) {
      shareHint = true
    } else {
      projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }
  }
  val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
    askProjection()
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
      askProjection()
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

  // Ust alanda one cikan TV; digerleri alttaki listede
  val target = HomeTarget.pick(found, records, lastId, hidden = lastPaired?.takeIf { lastFound == null })
  val others = found.filterNot { it == (target as? HomeTarget.Ready)?.receiver }
  val newReceivers = found.filter { it.info.compatible && !ReceiverList.isKnown(it, records) }
  var choosingPinTarget by remember { mutableStateOf(false) }
  // "Yeniden eslesin" mesaji, yeniden eslesince gecersizdir
  val shownState = if (unpairedByTv && lastPaired != null) CaptureState.Idle else state

  // Sayfa zemini beyaz; ust alan turkuaz. Alt alanin yuvarlak koselerinin arkasi da turkuaz kalsin diye
  // alt alan turkuaz bir kutunun icindedir.
  // Gezinme cubugu icerigin ustune binmesin: kaydirma alani cubugun ustunde biter
  Column(modifier.fillMaxSize().background(Brand.White).navigationBarsPadding().verticalScroll(rememberScrollState())) {
    Column(
      Modifier.fillMaxWidth().background(Brand.Turquoise).statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      HomeTopBar(onOpenSettings)
      val runningState = state as? CaptureState.Running
      when {
        runningState != null -> {
          // Baglanti yokken (TV kapali, Wi-Fi kopuk, ilk baglanti) baslik uyariyla celismesin
          val label = if (linkWaiting(link)) R.string.home_label_waiting else R.string.home_label_running
          HomeHeading(stringResource(label), runningState.receiver, status = null)
          HomeMainButton(stringResource(R.string.capture_stop), R.drawable.ic_stop, onClick = { ScreenCaptureService.stop(context) })
          RunningStatus(runningState, link, playbackMode)
        }
        target is HomeTarget.Ready -> {
          // Ekran koruyucu bilgisi yalniz ipucu (bayat kalabilir): uyari gosterilir, "Yansit" etkin kalir
          val status = if (target.receiver.info.screensaver) R.string.link_tv_screensaver else R.string.home_status_ready
          HomeHeading(stringResource(R.string.home_label_ready), target.receiver.info.name, stringResource(status))
          HomeMainButton(stringResource(R.string.home_mirror), R.drawable.ic_tv, onClick = { connect(target.receiver.toLast(records)) })
        }
        target is HomeTarget.Hidden -> {
          HomeHeading(stringResource(R.string.home_label_paired), target.receiver.name, stringResource(R.string.receivers_item_hidden))
          // TV agda yok: dugme soluk ve "TV araniyor"; TV bulununca hedef Ready olur ve dugme etkinlesir
          HomeMainButton(stringResource(R.string.home_searching), R.drawable.ic_tv, onClick = {}, enabled = false)
          // Kesif calismayan aglarda (QR ile eslesilen TV listede hic gorunmez) son bilinen adres denenebilsin
          TryAnyway(onClick = { connect(target.receiver) })
        }
        else -> {
          HomeSteps()
          HomeMainButton(stringResource(R.string.qr_scan), R.drawable.ic_qr, onClick = ::scanQr)
        }
      }
    }
    Box(Modifier.fillMaxWidth().background(Brand.Turquoise)) {
      Column(
        Modifier
          .fillMaxWidth()
          .background(Brand.White, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
          .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
      ) {
        if (!running) StatusCard(shownState, onReconnect = reconnect, onRepair = repair)
        // Eslesmis TV yokken mod secimi anlamsiz: ilk acilista TV listesi ve "PIN ile esles" kaydirmadan gorunsun
        if (running || records.devices.isNotEmpty()) {
          ModeSegment(playbackMode) { mode ->
            prefs.edit { putString(PREF_MODE, mode.name) }
            CaptureSession.setPlaybackMode(mode)
          }
        }
        if (!running) {
          OtherReceivers(
            receivers = others,
            records = records,
            onConnect = { connect(it.toLast(records)) },
            onPair = ::startPinPairing,
          )
          AddTvSection(
            showQr = target != HomeTarget.None,
            // Eslesmis TV agda yokken durum ust alanda yaziyor; uzun metin yinelenmez
            searching = found.isEmpty() && target !is HomeTarget.Hidden,
            searchError = (browseState as? ReceiverBrowser.State.Failed)?.errorCode,
            onScanQr = ::scanQr,
            onPin = { newReceivers.singleOrNull()?.let(::startPinPairing) ?: run { choosingPinTarget = true } },
          )
        }
        Text(stringResource(R.string.home_limits), color = Brand.SecondaryOnLight, fontSize = 12.sp, lineHeight = 16.sp)

        if (Transport.DEBUG_TOOLS) {
          DebugSection(running, initialTarget = last?.target.orEmpty()) { target ->
            connect(LastReceiver(target, target.substringBefore('#'), id = null))
          }
        }
      }
    }
  }

  if (choosingPinTarget) {
    PinTargetDialog(
      receivers = newReceivers,
      onPick = {
        choosingPinTarget = false
        startPinPairing(it)
      },
      onDismiss = { choosingPinTarget = false },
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
  if (audioDisclosure) {
    AudioDisclosureDialog(
      onContinue = {
        audioDisclosure = false
        requestOrStart()
      },
      onDismiss = { audioDisclosure = false },
    )
  }
  if (shareHint) {
    ShareHintDialog(
      onContinue = {
        shareHint = false
        projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
      },
      onDismiss = { shareHint = false },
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
private const val PREF_SHARE_HINT_DONE = "share_hint_done"

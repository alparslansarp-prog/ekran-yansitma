package com.ekranyansitma.receiver.ui.main

import com.ekranyansitma.protocol.ControlMessage.PlaybackMode
import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ekranyansitma.protocol.pairing.PinGate
import com.ekranyansitma.receiver.R
import com.ekranyansitma.receiver.discovery.DiscoveryAdvertiser
import com.ekranyansitma.receiver.pairing.PairingStore
import com.ekranyansitma.receiver.stream.BackgroundShutdown
import com.ekranyansitma.receiver.stream.ReceiverController
import com.ekranyansitma.receiver.stream.StreamReceiver
import com.ekranyansitma.receiver.stream.Screensaver
import com.ekranyansitma.receiver.stream.SecureReceiver
import com.ekranyansitma.receiver.stream.TdlsCleaner
import com.ekranyansitma.receiver.stream.Transport
import com.ekranyansitma.receiver.stream.WifiLatencyLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Alici ekrani: gelen goruntuyu en-boy oranini koruyarak tam ekran gosterir. */
@Composable
fun MainScreen(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val controller = remember { ReceiverController() }
  val state by controller.state.collectAsStateWithLifecycle()
  val notice by controller.notice.collectAsStateWithLifecycle()
  val modeNotice by controller.modeNotice.collectAsStateWithLifecycle()
  val hint = remember { Transport.connectionHint(context) }
  // Yalnizca TLS portu duyurulur (debug'daki sifresiz port kesifte gorunmez)
  val advertiser = remember { DiscoveryAdvertiser(context.applicationContext, SecureReceiver.PORT) }
  val discovery by advertiser.state.collectAsStateWithLifecycle()

  // Ekran yalnizca yansitma surerken acik tutulur (TV kalite maddesi TV-BY: bostayken ekran koruyucu engellenmez).
  // Yansitirken tutmak sart: ekran koruyucu goruntunun ustunu kapatir (Grundig Google TV'de olculdu).
  // Bayrak pencereye dogrudan verilir: View.keepScreenOn, ekran koruyucudayken baslayan bir yansitma bitince
  // pencerede takili kaliyordu (19 Aralik 2026, Grundig Google TV).
  val window = (context as? Activity)?.window
  val streaming = state.peer != null
  DisposableEffect(window, streaming) {
    if (streaming) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
  }

  val tdls = remember { TdlsCleaner(context) }
  val wifiLock = remember { WifiLatencyLock(context) }
  val pinPrompt by SecureReceiver.pinPrompt.collectAsStateWithLifecycle()
  val pinLockedUntil by SecureReceiver.pinLockedUntil.collectAsStateWithLifecycle()

  // Sunucu ve yayin on plandayken acik; arka planda 60 sn kalinca kapanir, one donunce yeniden acilir
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(controller, lifecycleOwner) {
    var receiver: StreamReceiver? = null
    val main = Handler(Looper.getMainLooper())
    val screensaver = Screensaver(context) { receiver?.setScreensaver(it) }.apply { start() }
    val services = BackgroundShutdown(
      BackgroundShutdown.DELAY_MS,
      scheduler = { delayMs, action ->
        val r = Runnable(action)
        main.postDelayed(r, delayMs)
        ({ main.removeCallbacks(r) })
      },
      start = {
        Log.i(TAG, "Sunucu ve yayin aciliyor")
        wifiLock.acquire()
        val r = Transport.createReceiver(context.applicationContext, controller)
        receiver = r
        controller.keyframeRequester = { r?.requestKeyframe() }
        controller.onPeerGone = tdls::onPeerGone
        r?.setScreensaver(screensaver.active)
        r?.start()
        advertiser.start()
      },
      stop = {
        Log.i(TAG, "Sunucu ve yayin kapatiliyor")
        advertiser.stop()
        controller.keyframeRequester = {}
        receiver?.stop()
        receiver = null
        wifiLock.release()
      },
      keepAlive = { screensaver.active },
    )
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> {
          controller.setInBackground(false)
          services.onForeground()
        }
        Lifecycle.Event.ON_STOP -> {
          Log.i(TAG, "Arka plana gecildi; ${BackgroundShutdown.DELAY_MS / 1000} sn sonra sunucu kapanacak")
          controller.setInBackground(true)
          services.onBackground()
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      services.dispose()
      screensaver.stop()
      controller.release()
    }
  }

  // QR yalnizca bekleme ekraninda; anahtar kullanilinca veya 5 dk dolunca metin degisir, saniyede bir bakilir
  var qrText by remember { mutableStateOf<String?>(null) }
  LaunchedEffect(state.peer) {
    while (state.peer == null) {
      qrText = SecureReceiver.qrText(context)
      delay(1_000)
    }
  }

  // Eslesmis telefonlar paneli yalnizca bekleme ekraninda; yansitma veya PIN eslesmesi baslayinca kapanir
  val pairingStore = remember { PairingStore.get(context) }
  val records by pairingStore.records.collectAsStateWithLifecycle(initialValue = null)
  var showPaired by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  LaunchedEffect(state.peer, pinPrompt) { if (state.peer != null || pinPrompt != null) showPaired = false }
  val pairedButtonFocus = remember { FocusRequester() }
  LaunchedEffect(state.peer, showPaired) {
    if (state.peer == null && !showPaired) {
      withFrameNanos {}
      runCatching { pairedButtonFocus.requestFocus() }
    }
  }

  var fps by remember { mutableIntStateOf(0) }
  LaunchedEffect(state.peer) {
    var last = controller.renderedFrames
    while (state.peer != null) {
      delay(1_000)
      val now = controller.renderedFrames
      fps = (now - last).toInt()
      last = now
    }
  }

  Box(modifier.fillMaxSize().background(Color.Black)) {
    val aspect = if (state.videoWidth > 0 && state.videoHeight > 0) {
      state.videoWidth.toFloat() / state.videoHeight
    } else {
      DEFAULT_ASPECT
    }
    AndroidView(
      factory = { ctx ->
        SurfaceView(ctx).apply {
          holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) {
              controller.attachSurface(holder.surface)
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

            override fun surfaceDestroyed(holder: SurfaceHolder) {
              controller.detachSurface()
            }
          })
        }
      },
      modifier = Modifier.align(Alignment.Center).aspectRatio(aspect),
    )

    val peer = state.peer
    // Baglanti bitince SurfaceView son kareyi tutar; donuk eski goruntu gostermemek icin ortulur
    if (peer == null) Box(Modifier.fillMaxSize().background(Color.Black))
    // TV guvenli alani: kenarlardan %5 (960x540 dp'de yanlarda 48, ust-altta 27 dp; kalite maddesi TV-OV)
    Column(Modifier.safeDrawingPadding().padding(horizontal = 48.dp, vertical = 28.dp)) {
      if (peer == null) {
        Text(stringResource(R.string.receiver_title), color = Color.White, style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.receiver_transport, Transport.NAME), color = Color.White)
        // Adres satiri yalniz debug'da; ag yoksa uyari her derlemede gorunur
        if (hint == null || Transport.SHOW_TECH_INFO) {
          Text(
            if (hint != null) stringResource(R.string.receiver_address, hint) else stringResource(R.string.receiver_no_address),
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
          )
        }
        discoveryText(discovery)?.let { Text(it, color = Color.White) }
        state.lastError?.let { Text(stringResource(R.string.receiver_last_error, it), color = Color(0xFFFF8A80)) }
        TvButton(
          stringResource(R.string.receiver_paired_button, records?.devices?.size ?: 0),
          onClick = { showPaired = true },
          modifier = Modifier.padding(top = 16.dp).focusRequester(pairedButtonFocus),
        )
        // TV'de tarayici olmayabilir: adres yazili gosterilir
        Text(stringResource(R.string.receiver_privacy), color = Color(0xFFB0B0B0), modifier = Modifier.padding(top = 16.dp))
      } else if (Transport.SHOW_TECH_INFO) {
        val median = state.latencyMedianMs
        val p95 = state.latencyP95Ms
        val latencyText = if (median != null && p95 != null) {
          stringResource(R.string.receiver_latency, median, p95)
        } else {
          stringResource(R.string.receiver_latency_pending)
        } + (state.audioLatencyMedianMs?.let { " • " + stringResource(R.string.receiver_audio_latency, it) } ?: "") +
          (state.playbackMode?.let {
            " • " + stringResource(if (it == PlaybackMode.FILM) R.string.receiver_mode_film else R.string.receiver_mode_low_latency)
          } ?: "")
        Text(
          stringResource(R.string.receiver_streaming, peer, state.videoWidth, state.videoHeight, fps) + " • " + latencyText,
          color = Color.White,
          modifier = Modifier.background(Color(0x80000000)).padding(8.dp),
        )
      }
    }
    if (peer != null && state.videoError) {
      Text(
        stringResource(R.string.receiver_video_error),
        color = Color.White,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.align(Alignment.Center).padding(horizontal = 96.dp),
      )
    }
    val qr = qrText
    if (peer == null && qr != null) QrPanel(qr, Modifier.align(Alignment.BottomEnd).safeDrawingPadding().padding(32.dp))
    pinPrompt?.let { PinPanel(it, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(32.dp)) }
    if (pinPrompt == null) {
      // Sol altta ve dar: sag alttaki QR panelinin ustune binmesin (QR yolu kilitliyken de acik)
      pinLockedUntil?.let {
        PinLockPanel(it, Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(32.dp).widthIn(max = 480.dp))
      }
    }
    if (showPaired && peer == null) {
      PairedDevicesPanel(
        devices = records?.devices.orEmpty(),
        onDelete = { device -> scope.launch { pairingStore.unpair(device.fingerprint) } },
        onClose = { showPaired = false },
      )
    }
    Column(
      Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      ConnectedNotice(notice, Modifier)
      PlaybackModeNotice(modeNotice.takeIf { peer != null }, Modifier.padding(top = 8.dp))
    }
  }
}

/** Kullanici yansitmayi baslatinca (veya devralinca) kisa sure "[ad] baglandi" gosterir. */
@Composable
private fun ConnectedNotice(notice: ReceiverController.Notice?, modifier: Modifier = Modifier) {
  var visible by remember { mutableStateOf<ReceiverController.Notice?>(null) }
  LaunchedEffect(notice?.id) {
    if (notice == null) return@LaunchedEffect
    visible = notice
    delay(NOTICE_MS)
    visible = null
  }
  val shown = visible ?: return
  // Ad gondericiden gelir: tek satir, en fazla 40 karakter
  val name = shown.deviceName.replace(Regex("\\s+"), " ").trim().take(MAX_NAME_CHARS)
  Text(
    stringResource(R.string.receiver_connected_notice, name),
    color = Color.White,
    style = MaterialTheme.typography.titleLarge,
    modifier = modifier.background(Color(0xE0202020)).padding(horizontal = 24.dp, vertical = 12.dp),
  )
}

/** Oynatma modu: baglaninca ve mod degisince [NOTICE_MS] boyunca. */
@Composable
private fun PlaybackModeNotice(notice: ReceiverController.ModeNotice?, modifier: Modifier = Modifier) {
  var visible by remember { mutableStateOf<ReceiverController.ModeNotice?>(null) }
  LaunchedEffect(notice?.id) {
    visible = notice
    delay(NOTICE_MS)
    visible = null
  }
  val shown = visible ?: return
  Text(
    stringResource(if (shown.mode == PlaybackMode.FILM) R.string.receiver_notice_film else R.string.receiver_notice_low_latency),
    color = Color.White,
    style = MaterialTheme.typography.titleLarge,
    modifier = modifier.background(Color(0xE0202020)).padding(horizontal = 24.dp, vertical = 12.dp),
  )
}

/** Eslesme QR'i (bolum 3.2): telefonda "QR tara" ile okunur; tek kullanimlik, 5 dk gecerli. */
@Composable
private fun QrPanel(text: String, modifier: Modifier = Modifier) {
  Column(
    modifier.background(Color(0xE0202020)).padding(20.dp).widthIn(max = 300.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(stringResource(R.string.receiver_qr_title), color = Color.White, style = MaterialTheme.typography.titleLarge)
    QrCode(text, stringResource(R.string.receiver_qr_description), Modifier.padding(vertical = 12.dp).size(200.dp))
    Text(stringResource(R.string.receiver_qr_instruction), color = Color.White, textAlign = TextAlign.Center)
    Text(
      stringResource(R.string.receiver_qr_pin_hint),
      color = Color(0xFFB0B0B0),
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 4.dp),
    )
  }
}

/** Eslesme PIN'i: odadan okunabilsin diye buyuk; yalnizca bir gonderici PIN beklerken gorunur. */
@Composable
private fun PinPanel(prompt: SecureReceiver.PinPrompt, modifier: Modifier = Modifier) {
  Column(
    modifier.background(Color(0xE0202020)).padding(horizontal = 48.dp, vertical = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(stringResource(R.string.receiver_pin_request, prompt.deviceName), color = Color.White, style = MaterialTheme.typography.titleLarge)
    Text(
      prompt.pin.chunked(3).joinToString(" "),
      color = Color.White,
      style = MaterialTheme.typography.displayLarge,
      modifier = Modifier.padding(vertical = 8.dp),
    )
    Text(stringResource(R.string.receiver_pin_instruction), color = Color.White)
    if (prompt.attemptsLeft < PinGate.MAX_ATTEMPTS) {
      Text(stringResource(R.string.receiver_pin_attempts, prompt.attemptsLeft), color = Color(0xFFFFCC80))
    }
  }
}

/** Cok fazla yanlis PIN (v1.0.10): PIN yolu kilitliyken geri sayim; sure dolunca kaybolur. QR yolu acik. */
@Composable
private fun PinLockPanel(untilMs: Long, modifier: Modifier = Modifier) {
  var secondsLeft by remember(untilMs) { mutableStateOf(secondsUntil(untilMs)) }
  LaunchedEffect(untilMs) {
    while (secondsLeft > 0) {
      delay(1_000)
      secondsLeft = secondsUntil(untilMs)
    }
  }
  if (secondsLeft <= 0) return
  Column(
    modifier.background(Color(0xE0202020)).padding(horizontal = 48.dp, vertical = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      stringResource(R.string.receiver_pin_locked),
      color = Color(0xFFFFCC80),
      style = MaterialTheme.typography.titleLarge,
      textAlign = TextAlign.Center,
    )
    Text(
      stringResource(R.string.receiver_pin_locked_detail, secondsLeft),
      color = Color.White,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 8.dp),
    )
  }
}

private fun secondsUntil(untilMs: Long): Int = ((untilMs - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0).toInt()

@Composable
private fun discoveryText(state: DiscoveryAdvertiser.State): String? = when (state) {
  DiscoveryAdvertiser.State.Off -> null
  DiscoveryAdvertiser.State.Registering -> stringResource(R.string.receiver_discovery_pending)
  is DiscoveryAdvertiser.State.Advertised -> stringResource(R.string.receiver_discovery_name, state.name)
  is DiscoveryAdvertiser.State.Failed -> stringResource(R.string.receiver_discovery_failed, state.errorCode)
  DiscoveryAdvertiser.State.TimedOut -> stringResource(R.string.receiver_discovery_timeout)
}

private const val DEFAULT_ASPECT = 9f / 16f
private const val TAG = "MainScreen"
private const val NOTICE_MS = 3_000L
private const val MAX_NAME_CHARS = 40

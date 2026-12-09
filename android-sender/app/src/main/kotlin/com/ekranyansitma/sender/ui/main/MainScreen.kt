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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.capture.CaptureSession
import com.ekranyansitma.sender.capture.CaptureState
import com.ekranyansitma.sender.capture.ScreenCaptureService
import com.ekranyansitma.sender.stream.StreamSender
import com.ekranyansitma.sender.stream.Transport
import kotlinx.coroutines.delay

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

  val projectionManager = remember { context.getSystemService(MediaProjectionManager::class.java) }
  val projectionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
    val data = result.data
    if (result.resultCode == Activity.RESULT_OK && data != null) {
      prefs.edit { putString(PREF_TARGET, target.trim()) }
      ScreenCaptureService.start(context, result.resultCode, data, target)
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
      is CaptureState.Running -> stringResource(
        R.string.capture_state_running,
        s.codecName, s.config.width, s.config.height, s.config.fps, s.config.bitrate / 1_000_000.0,
      ) + "\n" + s.audio
    }
    Text(statusText, style = MaterialTheme.typography.bodyLarge)

    val running = state is CaptureState.Running
    Text(stringResource(R.string.transport_name, Transport.NAME), style = MaterialTheme.typography.bodyMedium)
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
    link?.let { Text(linkText(it), style = MaterialTheme.typography.bodyLarge) }
    Button(onClick = { if (running) ScreenCaptureService.stop(context) else startCapture() }) {
      Text(stringResource(if (running) R.string.capture_stop else R.string.capture_start))
    }

    Text(
      stringResource(
        R.string.capture_stats,
        stats.frames, stats.keyframes, stats.configs, stats.averageFps, stats.averageBitrate / 1_000_000,
      ),
      style = MaterialTheme.typography.bodyLarge,
    )
  }
}

@Composable
private fun linkText(link: StreamSender.State): String = when (link) {
  StreamSender.State.Connecting -> stringResource(R.string.link_connecting)
  StreamSender.State.Connected -> stringResource(R.string.link_connected)
  is StreamSender.State.Failed -> stringResource(R.string.link_failed, link.reason.orEmpty())
}

private const val PREFS_NAME = "sender"
private const val PREF_TARGET = "target"

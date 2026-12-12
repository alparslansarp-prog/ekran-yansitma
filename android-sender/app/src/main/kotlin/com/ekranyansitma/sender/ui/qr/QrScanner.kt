package com.ekranyansitma.sender.ui.qr

import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Arka kamerayla QR tarar: onizleme gosterir, kareleri [QrDecoder] ile cozer. Ilk okunan metin
 * [onResult]'a bir kez verilir (ana is parcaciginda); metnin bizim QR'imiz olup olmadigina cagiran bakar.
 * Kamera yoksa veya acilamazsa [onError]. Cagiran kamera iznini ONCEDEN almis olmalidir.
 * Ekrandan cikinca kamera birakilir.
 */
@Composable
fun QrScanner(onResult: (String) -> Unit, onError: (String) -> Unit, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val currentOnResult by rememberUpdatedState(onResult)
  val currentOnError by rememberUpdatedState(onError)
  val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

  DisposableEffect(lifecycleOwner) {
    val analysisExecutor = Executors.newSingleThreadExecutor { Thread(it, "QrScanner") }
    val mainExecutor = ContextCompat.getMainExecutor(context)
    val found = AtomicBoolean(false)
    val decoder = QrDecoder()
    var provider: ProcessCameraProvider? = null
    var disposed = false

    val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
    val analysis = ImageAnalysis.Builder()
      .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
      .setResolutionSelector(
        ResolutionSelector.Builder()
          .setResolutionStrategy(ResolutionStrategy(ANALYSIS_SIZE, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
          .build(),
      )
      .build()
    analysis.setAnalyzer(analysisExecutor) { image ->
      image.use {
        if (found.get()) return@use
        val text = decodeY(decoder, it) ?: return@use
        if (found.compareAndSet(false, true)) mainExecutor.execute { if (!disposed) currentOnResult(text) }
      }
    }

    val future = ProcessCameraProvider.getInstance(context)
    future.addListener({
      if (disposed) return@addListener
      try {
        val p = future.get()
        provider = p
        p.unbindAll()
        p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
      } catch (e: Exception) {
        // Arka kamera yok (bazi tabletler) veya baska uygulama kullaniyor
        Log.w(TAG, "Kamera acilamadi", e)
        currentOnError(e.message ?: e.javaClass.simpleName)
      }
    }, mainExecutor)

    onDispose {
      disposed = true
      provider?.unbind(preview, analysis)
      analysis.clearAnalyzer()
      analysisExecutor.shutdown()
    }
  }

  AndroidView(factory = { previewView }, modifier = modifier)
}

/** Y duzlemi her zaman ilk duzlemdir ve piksel adimi 1'dir (YUV_420_888). */
private fun decodeY(decoder: QrDecoder, image: ImageProxy): String? {
  val plane = image.planes[0]
  val buffer = plane.buffer
  val bytes = ByteArray(buffer.remaining())
  buffer.get(bytes)
  // Son satir rowStride kadar dolgu icermeyebilir; ZXing yalnizca width bayt okur
  return decoder.decode(bytes, plane.rowStride, image.width, image.height)
}

private const val TAG = "QrScanner"

/** Ekrandan 1-2 m uzaktaki QR icin yeterli, cozme suresi kisa (yaklasik 720p). */
private val ANALYSIS_SIZE = Size(1280, 720)

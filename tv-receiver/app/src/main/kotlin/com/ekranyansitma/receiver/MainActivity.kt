package com.ekranyansitma.receiver

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.ekranyansitma.receiver.ui.theme.EkranYansitmaTVTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge()
    // Alici ekrandayken (beklerken de) TV uyumasin ve ekran koruyucu acilmasin: ekran koruyucu
    // yansitilan goruntunun ustunu kapatir (Grundig Google TV'de olculdu: goruntu hic cozulmedi).
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    hideSystemBars()
    setContent {
      EkranYansitmaTVTheme { Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { MainNavigation() } }
    }
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    // Bildirim paneli veya bir iletisim kutusu kapaninca cubuklar geri gelebilir
    if (hasFocus) hideSystemBars()
  }

  /**
   * Tam ekran (immersive): durum, gezinme ve Samsung gorev cubugu goruntunun ustunu kapatmasin.
   * Kullanici kenardan kaydirirsa cubuklar gecici gorunur. TV'de bu cubuklar yok; etkisizdir.
   */
  private fun hideSystemBars() {
    WindowCompat.getInsetsController(window, window.decorView).apply {
      systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
      hide(WindowInsetsCompat.Type.systemBars())
    }
  }
}

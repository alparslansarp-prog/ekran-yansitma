package com.ekranyansitma.sender

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.ekranyansitma.sender.pairing.PairingLinks
import com.ekranyansitma.sender.ui.theme.EkranYansitmaTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // Eslesme baglantisi (ekranyansit://pair): yalnizca ilk acilista; yeniden kurulumda zaten islenmistir
    if (savedInstanceState == null) PairingLinks.offer(intent)

    // Marka paleti acik zeminlidir (turkuaz / beyaz): sistem cubuklarinin simgeleri her zaman koyu
    val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
    setContent {
      EkranYansitmaTheme { Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { MainNavigation() } }
    }
  }

  /** Uygulama aciksa (singleTop) baglanti buraya gelir. */
  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    PairingLinks.offer(intent)
  }
}

package com.ekranyansitma.sender

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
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

    enableEdgeToEdge()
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

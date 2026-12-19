package com.ekranyansitma.sender.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ekranyansitma.protocol.pairing.PairingRecords
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.pairing.PairingStore
import com.ekranyansitma.sender.stream.DeviceName
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

private const val PRIVACY_URL = "https://feyluno.com/gizlilik"

/** Ayarlar: TV'de gorunen ad ve eslesmis TV'ler. */
@Composable
fun SettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(24.dp),
  ) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Text(
        stringResource(R.string.settings_title),
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = onBack) { Text(stringResource(R.string.settings_back)) }
    }
    DisplayNameSection()
    PairedReceiversSection()
    val uriHandler = LocalUriHandler.current
    // Tarayici yoksa openUri hata atar
    TextButton(onClick = { runCatching { uriHandler.openUri(PRIVACY_URL) } }) {
      Text(stringResource(R.string.settings_privacy))
    }
  }
}

@Composable
private fun DisplayNameSection() {
  val context = LocalContext.current
  var saved by remember { mutableStateOf(DeviceName.get(context)) }
  var name by rememberSaveable { mutableStateOf(saved) }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(R.string.settings_name_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.settings_name_text), style = MaterialTheme.typography.bodyMedium)
    OutlinedTextField(
      value = name,
      onValueChange = { name = it.take(DeviceName.MAX_CHARS) },
      label = { Text(stringResource(R.string.settings_name_label)) },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    Button(
      enabled = name.trim() != saved,
      onClick = {
        DeviceName.set(context, name)
        saved = DeviceName.get(context)
        name = saved
      },
    ) { Text(stringResource(R.string.settings_save)) }
  }
}

@Composable
private fun PairedReceiversSection() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val store = remember { PairingStore.get(context.applicationContext) }
  val records by store.records.collectAsStateWithLifecycle(initialValue = PairingRecords())
  var forgetting by remember { mutableStateOf<PairingRecords.PairedDevice?>(null) }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(stringResource(R.string.settings_paired_title), style = MaterialTheme.typography.titleMedium)
    if (records.devices.isEmpty()) {
      Text(stringResource(R.string.settings_paired_none), style = MaterialTheme.typography.bodyMedium)
    }
    records.devices.forEach { tv ->
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(tv.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
          val date = remember(tv) { DateFormat.getDateInstance().format(Date(tv.pairedAtMs)) }
          Text(stringResource(R.string.settings_paired_date, date), style = MaterialTheme.typography.bodySmall)
        }
        TextButton(onClick = { forgetting = tv }) { Text(stringResource(R.string.settings_forget)) }
      }
    }
  }
  forgetting?.let { tv ->
    AlertDialog(
      onDismissRequest = { forgetting = null },
      title = { Text(stringResource(R.string.settings_forget_title, tv.name)) },
      text = { Text(stringResource(R.string.settings_forget_text)) },
      confirmButton = {
        TextButton(onClick = {
          scope.launch { store.unpair(tv.fingerprint) }
          forgetting = null
        }) { Text(stringResource(R.string.settings_forget)) }
      },
      dismissButton = { TextButton(onClick = { forgetting = null }) { Text(stringResource(R.string.pin_cancel)) } },
    )
  }
}

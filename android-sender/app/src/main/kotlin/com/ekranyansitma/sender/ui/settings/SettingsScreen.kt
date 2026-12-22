package com.ekranyansitma.sender.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ekranyansitma.protocol.pairing.PairingRecords
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.pairing.PairingStore
import com.ekranyansitma.sender.stream.DeviceName
import com.ekranyansitma.sender.ui.main.OutlineAction
import com.ekranyansitma.sender.ui.main.SectionTitle
import com.ekranyansitma.sender.ui.theme.Brand
import com.ekranyansitma.sender.ui.theme.Grotesk
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

private const val PRIVACY_URL = "https://feyluno.com/gizlilik"

/** Ayarlar: TV'de gorunen ad ve eslesmis TV'ler. */
@Composable
fun SettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
  val back = stringResource(R.string.settings_back)
  Column(modifier.fillMaxSize().background(Brand.White).navigationBarsPadding().verticalScroll(rememberScrollState())) {
    Row(
      Modifier.fillMaxWidth().background(Brand.Turquoise).statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 28.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Box(
        Modifier
          .size(44.dp)
          .clip(CircleShape)
          .border(2.dp, Brand.Navy, CircleShape)
          .clickable(role = Role.Button, onClick = onBack)
          .semantics { contentDescription = back },
        contentAlignment = Alignment.Center,
      ) {
        Icon(painterResource(R.drawable.ic_back), contentDescription = null, tint = Brand.Navy, modifier = Modifier.size(22.dp))
      }
      Text(stringResource(R.string.settings_title), color = Brand.Navy, fontFamily = Grotesk, fontWeight = FontWeight.Bold, fontSize = 22.sp)
    }
    Box(Modifier.fillMaxWidth().background(Brand.Turquoise)) {
      Column(
        Modifier.fillMaxWidth().background(Brand.White, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
      ) {
        DisplayNameSection()
        PairedReceiversSection()
        val uriHandler = LocalUriHandler.current
        // Tarayici yoksa openUri hata atar
        OutlineAction(stringResource(R.string.settings_privacy), onClick = { runCatching { uriHandler.openUri(PRIVACY_URL) } })
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(stringResource(R.string.settings_help), color = Brand.SecondaryOnLight, style = MaterialTheme.typography.bodyMedium)
          VersionLine()
        }
      }
    }
  }
}

@Composable
private fun VersionLine() {
  val context = LocalContext.current
  val info = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull() } ?: return
  Text(
    stringResource(R.string.settings_version, info.versionName.orEmpty(), info.longVersionCode),
    color = Brand.SecondaryOnLight,
    style = MaterialTheme.typography.bodySmall,
  )
}

@Composable
private fun DisplayNameSection() {
  val context = LocalContext.current
  var saved by remember { mutableStateOf(DeviceName.get(context)) }
  var name by rememberSaveable { mutableStateOf(saved) }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionTitle(stringResource(R.string.settings_name_title))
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
    SectionTitle(stringResource(R.string.settings_paired_title))
    if (records.devices.isEmpty()) {
      Text(stringResource(R.string.settings_paired_none), style = MaterialTheme.typography.bodyMedium)
    }
    records.devices.forEach { tv ->
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(tv.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
          val date = remember(tv) { DateFormat.getDateInstance().format(Date(tv.pairedAtMs)) }
          Text(stringResource(R.string.settings_paired_date, date), color = Brand.SecondaryOnLight, style = MaterialTheme.typography.bodySmall)
        }
        OutlineAction(stringResource(R.string.settings_forget), onClick = { forgetting = tv })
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

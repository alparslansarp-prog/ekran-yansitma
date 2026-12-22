package com.ekranyansitma.sender.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ekranyansitma.protocol.ControlMessage.PlaybackMode
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.ui.theme.Brand
import com.ekranyansitma.sender.ui.theme.Grotesk
import com.ekranyansitma.sender.ui.theme.Inter
import com.ekranyansitma.sender.ui.theme.headingFamily

// Ana ekranin gorsel parcalari ("C · Turkuaz vurgu"): turkuaz ust alan, yuvarlak ana dugme, mod segmenti.
// Yalnizca gorunum; ne yapilacagina MainScreen karar verir.

/** Ust satir: solda uygulama adi, sagda yuvarlak ayarlar dugmesi (44 dp, lacivert cerceve). */
@Composable
internal fun HomeTopBar(onOpenSettings: () -> Unit) {
  val settings = stringResource(R.string.settings_title)
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(
      stringResource(R.string.app_name),
      color = Brand.Navy,
      fontFamily = Grotesk,
      fontWeight = FontWeight.Bold,
      fontSize = 22.sp,
      modifier = Modifier.weight(1f),
    )
    Box(
      Modifier
        .size(44.dp)
        .clip(CircleShape)
        .border(2.dp, Brand.Navy, CircleShape)
        .clickable(role = Role.Button, onClick = onOpenSettings)
        .semantics { contentDescription = settings },
      contentAlignment = Alignment.Center,
    ) {
      Icon(painterResource(R.drawable.ic_settings), contentDescription = null, tint = Brand.Navy, modifier = Modifier.size(22.dp))
    }
  }
}

/** Ust alanin basligi: kucuk etiket ("HAZIR TV"), TV adi ve durum satiri; hepsi ortali, lacivert. */
@Composable
internal fun HomeHeading(label: String, name: String, status: String?) {
  Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Text(label, color = Brand.Navy, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
    Text(
      name,
      color = Brand.Navy,
      fontFamily = headingFamily(name),
      fontWeight = FontWeight.Bold,
      fontSize = 32.sp,
      lineHeight = 38.sp,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 4.dp),
    )
    if (status != null) {
      Text(status, color = Brand.Navy, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
    }
  }
}

/** 176 dp lacivert yuvarlak ana dugme; cevresinde 10 dp yari saydam lacivert halka. */
@Composable
internal fun HomeMainButton(label: String, iconRes: Int, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
  Box(
    // Devre disiyken soluk: basilamayacagi gorunsun
    modifier.size(196.dp).alpha(if (enabled) 1f else DISABLED_ALPHA).background(Brand.Navy.copy(alpha = 0.16f), CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      Modifier
        .size(176.dp)
        .clip(CircleShape)
        .background(Brand.Navy)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(painterResource(iconRes), contentDescription = null, tint = Brand.Turquoise, modifier = Modifier.size(48.dp))
      Spacer(Modifier.height(8.dp))
      Text(label, color = Brand.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
  }
}

/** Ilk acilis: uc adimlik kisa anlatim (turkuaz zeminde lacivert). */
@Composable
internal fun HomeSteps() {
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    listOf(R.string.home_step_1, R.string.home_step_2, R.string.home_step_3).forEachIndexed { index, text ->
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(28.dp).background(Brand.Navy, CircleShape), contentAlignment = Alignment.Center) {
          Text("${index + 1}", color = Brand.Turquoise, fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Text(stringResource(text), color = Brand.Navy, fontSize = 16.sp, fontWeight = FontWeight.Medium)
      }
    }
  }
}

/** Oynatma modu: iki parcali segment + secili modun tek satirlik aciklamasi. Yansitma sirasinda da kullanilir. */
@Composable
internal fun ModeSegment(selected: PlaybackMode, onSelect: (PlaybackMode) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    SectionTitle(stringResource(R.string.mode_title))
    Row(
      Modifier.fillMaxWidth().height(48.dp).background(Brand.Segment, RoundedCornerShape(14.dp)).padding(4.dp).selectableGroup(),
    ) {
      listOf(
        PlaybackMode.FILM to R.string.mode_film_short,
        PlaybackMode.LOW_LATENCY to R.string.mode_low_latency_short,
      ).forEach { (mode, label) ->
        val on = selected == mode
        Box(
          Modifier
            .weight(1f)
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (on) Brand.Navy else Brand.Segment)
            .selectable(selected = on, onClick = { onSelect(mode) }, role = Role.RadioButton),
          contentAlignment = Alignment.Center,
        ) {
          Text(stringResource(label), color = if (on) Brand.White else Brand.Navy, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
      }
    }
    Text(
      stringResource(if (selected == PlaybackMode.FILM) R.string.mode_film_desc else R.string.mode_low_latency_desc),
      color = Brand.SecondaryOnLight,
      style = MaterialTheme.typography.bodyMedium,
    )
  }
}

@Composable
internal fun SectionTitle(text: String) {
  Text(text, color = Brand.SecondaryOnLight, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
}

/** 48 dp, 2 dp lacivert cerceveli dugme (beyaz zeminde). */
@Composable
internal fun OutlineAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val shape = RoundedCornerShape(14.dp)
  Box(
    modifier.height(48.dp).clip(shape).border(2.dp, Brand.Navy, shape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(text, color = Brand.Navy, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
  }
}

private const val DISABLED_ALPHA = 0.45f

package com.ekranyansitma.sender.ui.main

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ekranyansitma.sender.R

/**
 * Ses izni (RECORD_AUDIO) penceresinden once aciklama gerekli mi? Izin yoksa ilk istekte ve Android
 * gerekce gosterilmesini istediginde evet. Kullanici kalici olarak reddettiyse sistem penceresi artik
 * acilmaz; aciklama da her baglanmada yinelenmez.
 */
internal fun needsAudioDisclosure(granted: Boolean, askedBefore: Boolean, showRationale: Boolean): Boolean =
  !granted && (!askedBefore || showRationale)

/** Sistem izni "ses kaydi" diye sorar; bu pencere mikrofonun kullanilmadigini soyler. */
@Composable
internal fun AudioDisclosureDialog(onContinue: () -> Unit, onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.audio_disclosure_title)) },
    text = { Text(stringResource(R.string.audio_disclosure_text)) },
    confirmButton = { TextButton(onClick = onContinue) { Text(stringResource(R.string.audio_disclosure_continue)) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.audio_disclosure_cancel)) } },
  )
}

/**
 * Paylasim penceresinden once yonlendirme gerekli mi? Android 14'ten (API 34) beri pencere "Tek bir uygulamayi
 * paylas" ile acilir; kullanici pencereyi bir kez basariyla gecince yonlendirme yinelenmez.
 */
internal fun needsShareHint(sdkInt: Int, doneBefore: Boolean): Boolean = sdkInt >= 34 && !doneBefore

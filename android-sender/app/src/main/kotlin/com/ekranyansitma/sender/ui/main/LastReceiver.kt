package com.ekranyansitma.sender.ui.main

import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Son baglanilan (veya yeni eslesilen) TV: "Yeniden baglan" ve agda gorunmeyen TV'ye baglanma icin.
 * [target]: "IP:port#<parmak izi>". Gizli bilgi icermez.
 */
data class LastReceiver(val target: String, val name: String, val id: String?) {
  val fingerprint: String get() = target.substringAfter('#', "").trim().lowercase()

  fun save(prefs: SharedPreferences) = prefs.edit {
    putString(PREF_TARGET, target)
    putString(PREF_TARGET_NAME, name)
    putString(PREF_TARGET_ID, id)
  }

  companion object {
    private const val PREF_TARGET = "target"
    private const val PREF_TARGET_NAME = "target_name"
    private const val PREF_TARGET_ID = "target_id"

    fun load(prefs: SharedPreferences): LastReceiver? {
      val target = prefs.getString(PREF_TARGET, null)?.trim()?.ifEmpty { null } ?: return null
      val name = prefs.getString(PREF_TARGET_NAME, null) ?: target.substringBefore('#').substringBefore(':')
      return LastReceiver(target, name, prefs.getString(PREF_TARGET_ID, null))
    }
  }
}

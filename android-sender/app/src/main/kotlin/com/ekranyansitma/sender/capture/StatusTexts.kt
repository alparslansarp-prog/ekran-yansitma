package com.ekranyansitma.sender.capture

import android.content.Context
import com.ekranyansitma.sender.R
import com.ekranyansitma.sender.stream.LinkProblem
import com.ekranyansitma.sender.stream.LinkStatus

/** Durumlarin kullaniciya gosterilen metinleri; ekran ve bildirim ayni metni kullanir. */
object StatusTexts {

  fun link(context: Context, link: LinkStatus): String {
    // TV'ye ulasildi ama goruntu gorunmuyor: once kumandada bir tusa basilmali
    if (link.screensaver) return context.getString(R.string.link_tv_screensaver)
    if (link.connected) return context.getString(R.string.link_connected)
    val problem = when (link.problem) {
      null -> context.getString(R.string.link_connecting)
      LinkProblem.NO_WIFI -> context.getString(R.string.link_no_wifi)
      LinkProblem.TV_APP_CLOSED -> context.getString(R.string.link_tv_app_closed)
      LinkProblem.WRONG_TV -> context.getString(R.string.link_wrong_tv)
      LinkProblem.LOST -> context.getString(R.string.link_lost)
      LinkProblem.TV_NOT_RESPONDING -> context.getString(R.string.link_tv_not_responding)
      else -> context.getString(R.string.link_unreachable)
    }
    // Wi-Fi yoksa veya TV uygulamasi kapaliysa ne yapilacagi zaten belli; genel liste kafa karistirir
    val needsAdvice = link.advice && link.problem != LinkProblem.NO_WIFI && link.problem != LinkProblem.TV_APP_CLOSED
    return if (needsAdvice) problem + "\n" + context.getString(R.string.link_advice) else problem
  }

  fun stopped(context: Context, reason: StopReason, receiver: String, detail: String?): String = when (reason) {
    StopReason.SCREEN_LOCKED -> context.getString(R.string.stopped_screen_locked)
    StopReason.SYSTEM -> context.getString(R.string.stopped_system)
    StopReason.NOT_PAIRED -> context.getString(R.string.stopped_not_paired, receiver)
    StopReason.VERSION -> context.getString(R.string.stopped_version)
    StopReason.TV_NOT_RESPONDING -> context.getString(R.string.stopped_tv_not_responding)
    StopReason.ERROR -> context.getString(R.string.stopped_error, detail ?: context.getString(R.string.error_unknown))
  }

  fun audio(context: Context, audio: AudioStatus): String = context.getString(
    when (audio) {
      AudioStatus.ON -> R.string.audio_on
      AudioStatus.NO_PERMISSION -> R.string.audio_off_permission
      AudioStatus.ERROR -> R.string.audio_off_error
    },
  )
}

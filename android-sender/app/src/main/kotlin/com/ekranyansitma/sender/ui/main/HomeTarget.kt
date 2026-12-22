package com.ekranyansitma.sender.ui.main

import com.ekranyansitma.protocol.pairing.PairingRecords
import com.ekranyansitma.sender.discovery.FoundReceiver
import com.ekranyansitma.sender.discovery.ReceiverList
import com.ekranyansitma.sender.stream.LinkStatus

/** Ana ekranin ust alaninda one cikan TV (birim testli; Android'den bagimsiz). */
internal sealed interface HomeTarget {
  /** Eslesmis ve agda gorunuyor: "Yansit". */
  data class Ready(val receiver: FoundReceiver) : HomeTarget

  /** Eslesmis ama agda gorunmuyor (modem TV yayinlarini engelliyor olabilir): yine de denenebilir. */
  data class Hidden(val receiver: LastReceiver) : HomeTarget

  /** Eslesmis TV yok: kurulum adimlari ve "QR tara". */
  data object None : HomeTarget

  companion object {
    /**
     * @param lastId son baglanilan TV'nin kimligi; agdaki eslesmis TV'ler arasinda o one alinir.
     * @param hidden agda gorunmeyen, eslesmis son TV.
     */
    fun pick(found: List<FoundReceiver>, records: PairingRecords, lastId: String?, hidden: LastReceiver?): HomeTarget {
      val ready = found.filter { it.info.compatible && ReceiverList.isKnown(it, records) }
      val first = ready.firstOrNull { it.info.id == lastId } ?: ready.firstOrNull()
      return when {
        first != null -> Ready(first)
        hidden != null -> Hidden(hidden)
        else -> None
      }
    }
  }
}

/**
 * Yansitma surerken TV'ye baglanti yok mu (ilk baglanti kurulurken, TV uygulamasi kapaliyken, Wi-Fi kopukken)?
 * Oyleyse ust baslik "YANSITILIYOR" yerine "BAGLANTI BEKLENIYOR" olur.
 */
internal fun linkWaiting(link: LinkStatus?): Boolean = link?.connected != true

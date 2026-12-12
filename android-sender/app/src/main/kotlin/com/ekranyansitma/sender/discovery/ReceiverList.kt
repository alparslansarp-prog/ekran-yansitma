package com.ekranyansitma.sender.discovery

import com.ekranyansitma.protocol.Discovery
import com.ekranyansitma.protocol.pairing.PairingRecords
import java.net.Inet4Address
import java.net.InetAddress

/** Agda bulunmus ve adresi cozulmus bir alici (docs/protokol.md bolum 2). */
data class FoundReceiver(
  /** mDNS servis adi ("Salon TV (3bfa)"); kaybolma bildirimi bununla gelir. */
  val serviceName: String,
  val info: Discovery.Receiver,
  val host: String,
  val port: Int,
)

/** Kesif listesinin Android'den bagimsiz kurallari (birim testli). */
object ReceiverList {

  /**
   * Baglanilacak adres: ilk IPv4 (dongu adresi degil). IPv6 su an kullanilmaz: baglanti bagi-yerel
   * adreste arayuz kimligi ister ve TV ekranindaki adres de IPv4'tur. IPv4 yoksa `null` (listelenmez).
   */
  fun pickHost(addresses: List<InetAddress>): String? =
    addresses.firstOrNull { it is Inet4Address && !it.isLoopbackAddress && !it.isAnyLocalAddress }?.hostAddress

  /** Ayni servis adli kaydi gunceller ya da ekler; liste gorunen ada gore sirali. */
  fun upsert(list: List<FoundReceiver>, item: FoundReceiver): List<FoundReceiver> =
    (list.filterNot { it.serviceName == item.serviceName } + item)
      .sortedWith(compareBy({ it.info.name.lowercase() }, { it.serviceName }))

  fun remove(list: List<FoundReceiver>, serviceName: String): List<FoundReceiver> =
    list.filterNot { it.serviceName == serviceName }

  /**
   * Listeden secilen alicinin hedef metni: "IP:port#<parmak izi>". Parmak izi kesifte YOK (guven kesiften
   * gelmez): TV daha once dogrulanmis bir baglantiyla kaydedildiyse (ayni cihaz kimligi) kayittaki parmak izi,
   * degilse alanda yazili olan kullanilir (adim 5'e kadar ilk seferde elle girilir).
   */
  fun targetFor(receiver: FoundReceiver, currentTarget: String, records: PairingRecords = PairingRecords()): String {
    val known = records.devices.lastOrNull { it.id == receiver.info.id }?.fingerprint
    return "${receiver.host}:${receiver.port}#" + (known ?: currentTarget.substringAfter('#', "").trim())
  }

  /** Listede kayitli (daha once dogrulanmis) TV mi; arayuzde isaretlemek icin. */
  fun isKnown(receiver: FoundReceiver, records: PairingRecords): Boolean = records.devices.any { it.id == receiver.info.id }
}

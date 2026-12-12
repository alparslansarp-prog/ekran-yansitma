package com.ekranyansitma.sender.stream

/**
 * YALNIZCA DEBUG: SIFRESIZ ve kimlik dogrulamasiz TCP baglayici (gecikme olcumleri ve hata ayiklama).
 * Release APK'da bulunmadigi her release derlemesinde otomatik dogrulanir (FAZ 4 adim 1).
 */
internal object DebugTcpConnector : StreamClient.Connector {
  override val label = "sifresiz"

  override fun connect(host: String, port: Int, network: LocalNetwork) = StreamClient.tcpSocket(host, port, network)
}

package com.ekranyansitma.receiver.stream

import java.net.ServerSocket

/** YALNIZCA DEBUG: sifresiz ve kimlik dogrulamasiz TCP dinleme soketi (gecikme olcumleri icin). */
internal object DebugTcpServerSockets : StreamServer.ServerSocketProvider {
  override val label = "sifresiz"

  override fun create() = ServerSocket()
}

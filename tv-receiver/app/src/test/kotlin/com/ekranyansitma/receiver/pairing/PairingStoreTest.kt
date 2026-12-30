package com.ekranyansitma.receiver.pairing

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import com.ekranyansitma.protocol.pairing.PairingRecords
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Not: gercek dosyali DataStore bu bilgisayarda (Windows JVM) test edilemiyor: DataStore gecici dosyayi
 * var olan dosyanin ustune tasiyamiyor ("Unable to rename"); Android'de (Linux) bu sorun yok.
 * Bu yuzden depo bellek ici DataStore ile, JSON okuma/yazma [PairingStore.RecordsSerializer] ile
 * dogrudan test edilir. Diske yazma cihazda dogrulanir (FAZ 4 kapisi: uygulama verisi incelenerek).
 */
class PairingStoreTest {
  private val fp = "b".repeat(64)
  private val other = "c".repeat(64)

  private class MemoryDataStore(initial: PairingRecords = PairingRecords()) : DataStore<PairingRecords> {
    private val state = MutableStateFlow(initial)
    private val mutex = Mutex()
    override val data: Flow<PairingRecords> = state
    override suspend fun updateData(transform: suspend (t: PairingRecords) -> PairingRecords): PairingRecords =
      mutex.withLock { transform(state.value).also { state.value = it } }
  }

  @Test
  fun `eslesmis cihaz kabul, eslesmemis ve sifresiz red`() = runBlocking {
    val store = PairingStore(MemoryDataStore()) { 1_000 }
    store.pair("Telefon", fp)
    assertTrue(store.isPairedBlocking(fp))
    assertFalse(store.isPairedBlocking(other))
    assertFalse(store.isPairedBlocking(null))
  }

  @Test
  fun `eslesme silinince hemen reddedilir`() = runBlocking {
    val store = PairingStore(MemoryDataStore())
    store.pair("Telefon", fp)
    store.unpair(fp)
    assertFalse(store.isPairedBlocking(fp))
  }

  @Test
  fun `baglanti gecmisi 50 kaydi asmaz ve son baglanti yazilir`() = runBlocking {
    var clock = 0L
    val store = PairingStore(MemoryDataStore()) { clock }
    store.pair("Telefon", fp)
    repeat(60) { clock = it + 1L; store.recordConnection(fp) }
    val r = store.current()
    assertEquals(PairingRecords.MAX_HISTORY, r.history.size)
    assertEquals(60L, r.devices.single().lastConnectedMs)
  }

  @Test
  fun `baglantida bildirilen yeni ad eslesme kaydina yazilir, eslesmemis cihaz kayit olusturmaz`() = runBlocking {
    val store = PairingStore(MemoryDataStore()) { 7L }
    store.pair("Redmi Note 13 Pro", fp)
    store.recordConnection(fp, "Telefonum")
    assertEquals("Telefonum", store.current().devices.single().name)
    store.recordConnection(other, "Sahte")
    assertEquals(1, store.current().devices.size)
    assertFalse(store.isPairedBlocking(other))
  }

  @Test
  fun `serializer yazdigini aynen okur, bos dosya bos kayittir`() = runBlocking {
    val records = PairingRecords().pair("Telefon", fp, 5).recordConnection(fp, 6)
    val out = ByteArrayOutputStream()
    PairingStore.RecordsSerializer.writeTo(records, out)
    assertEquals(records, PairingStore.RecordsSerializer.readFrom(ByteArrayInputStream(out.toByteArray())))
    assertEquals(PairingRecords(), PairingStore.RecordsSerializer.readFrom(ByteArrayInputStream(ByteArray(0))))
  }

  @Test
  fun `bozuk icerik DataStore'a bozulma olarak bildirilir`() {
    // DataStore bu istisnada dosyayi bos kayitla degistirir (PairingStore.create)
    var thrown: Throwable? = null
    try {
      runBlocking { PairingStore.RecordsSerializer.readFrom(ByteArrayInputStream("{bozuk".toByteArray())) }
    } catch (e: CorruptionException) {
      thrown = e
    }
    assertTrue(thrown is CorruptionException)
  }

  @Test
  fun `yazilan icerikte gizli bilgi yok`() = runBlocking {
    val out = ByteArrayOutputStream()
    PairingStore.RecordsSerializer.writeTo(PairingRecords().pair("Telefon", fp, 1).recordConnection(fp, 2), out)
    val text = out.toString(Charsets.UTF_8)
    assertTrue(text.contains(fp))
    for (word in listOf("PRIVATE", "BEGIN", "pin", "key", "secret")) assertFalse(word, text.contains(word, ignoreCase = true))
  }
}

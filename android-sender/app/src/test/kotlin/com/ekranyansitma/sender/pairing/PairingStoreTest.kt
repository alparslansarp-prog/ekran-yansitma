package com.ekranyansitma.sender.pairing

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import com.ekranyansitma.protocol.pairing.PairingRecords
import java.io.ByteArrayInputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gercek dosyali DataStore Windows JVM'de test edilemiyor (bkz. TV PairingStoreTest); bellek ici kullanilir. */
class PairingStoreTest {
  private val fp = "d".repeat(64)

  private class MemoryDataStore : DataStore<PairingRecords> {
    private val state = MutableStateFlow(PairingRecords())
    private val mutex = Mutex()
    override val data: Flow<PairingRecords> = state
    override suspend fun updateData(transform: suspend (t: PairingRecords) -> PairingRecords): PairingRecords =
      mutex.withLock { transform(state.value).also { state.value = it } }
  }

  @Test
  fun `ilk dogrulanmis baglanti TV'yi kaydeder, sonrakiler gecmise yazilir`() = runBlocking {
    var clock = 100L
    val store = PairingStore(MemoryDataStore()) { clock }
    store.onVerifiedConnection("Salon TV", fp, "id-1")
    clock = 200
    store.onVerifiedConnection("Salon TV", fp, "id-1")
    val r = store.current()
    val tv = r.devices.single()
    assertEquals(100L, tv.pairedAtMs)
    assertEquals(200L, tv.lastConnectedMs)
    assertEquals("id-1", tv.id)
    assertEquals(listOf(100L, 200L), r.history.map { it.atMs })
  }

  @Test
  fun `TV adi degisirse kayit guncellenir, eslesme tarihi korunur`() = runBlocking {
    var clock = 1L
    val store = PairingStore(MemoryDataStore()) { clock }
    store.onVerifiedConnection("Eski", fp, null)
    clock = 5
    store.onVerifiedConnection("Yeni", fp, "id-2")
    val tv = store.current().devices.single()
    assertEquals("Yeni", tv.name)
    assertEquals("id-2", tv.id)
    assertEquals(1L, tv.pairedAtMs)
  }

  @Test
  fun `gecmis 50 kaydi asmaz`() = runBlocking {
    val store = PairingStore(MemoryDataStore())
    repeat(70) { store.onVerifiedConnection("TV", fp, null) }
    assertEquals(PairingRecords.MAX_HISTORY, store.current().history.size)
  }

  @Test
  fun `bozuk icerik DataStore'a bozulma olarak bildirilir`() {
    val thrown = runCatching {
      runBlocking { PairingStore.RecordsSerializer.readFrom(ByteArrayInputStream("[]".toByteArray())) }
    }.exceptionOrNull()
    assertTrue("$thrown", thrown is CorruptionException)
  }
}

package com.ekranyansitma.receiver.pairing

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.ekranyansitma.protocol.pairing.InvalidRecordsException
import com.ekranyansitma.protocol.pairing.PairingRecords
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Eslesmis gondericiler ve baglanti gecmisi (docs/protokol.md 3.5), DataStore ile uygulama verisinde.
 * Kurallar [PairingRecords]'ta; bu sinif yalnizca okur/yazar. Gizli bilgi YAZILMAZ.
 *
 * Dosya bozuksa bos kayitla degistirilir: kimse eslesmis sayilmaz (guvenli taraf), yeniden eslesme gerekir.
 */
class PairingStore(private val dataStore: DataStore<PairingRecords>, private val nowMs: () -> Long = System::currentTimeMillis) {

  val records: Flow<PairingRecords> = dataStore.data

  suspend fun current(): PairingRecords = dataStore.data.first()

  /**
   * Baglanti denetimi icin: diskteki guncel kayda bakar (eslesme silinince hemen etkili).
   * Ag is parcacigindan cagrilir; ana is parcacigindan CAGRILMAZ.
   */
  fun isPairedBlocking(fingerprint: String?): Boolean =
    fingerprint != null && runBlocking { current().isPaired(fingerprint) }

  suspend fun pair(name: String, fingerprint: String): PairingRecords =
    dataStore.updateData { it.pair(name, fingerprint, nowMs()) }

  suspend fun unpair(fingerprint: String): PairingRecords = dataStore.updateData { it.unpair(fingerprint) }

  /** [name]: gondericinin bu baglantida bildirdigi ad; eslesme kaydindaki adi yeniler (yalniz eslesmis parmak izi icin). */
  suspend fun recordConnection(fingerprint: String, name: String? = null): PairingRecords =
    dataStore.updateData { it.recordConnection(fingerprint, nowMs(), name) }

  /** [PairingRecords]'i JSON olarak yazar/okur. */
  object RecordsSerializer : Serializer<PairingRecords> {
    override val defaultValue = PairingRecords()

    override suspend fun readFrom(input: InputStream): PairingRecords =
      try {
        PairingRecords.decode(input.readBytes())
      } catch (e: InvalidRecordsException) {
        throw CorruptionException("eslesme kaydi bozuk", e)
      }

    override suspend fun writeTo(t: PairingRecords, output: OutputStream) = output.write(t.encode())
  }

  companion object {
    private const val TAG = "PairingStore"
    private const val FILE_NAME = "eslesmeler.json"

    @Volatile private var instance: PairingStore? = null

    /** Dosya basina tek DataStore olmali: uygulama boyunca ayni nesne kullanilir. */
    fun get(context: Context): PairingStore =
      instance ?: synchronized(this) {
        instance ?: PairingStore(create(File(context.applicationContext.filesDir, "datastore/$FILE_NAME"))).also { instance = it }
      }

    /** Testler gecici dosyayla cagirir. */
    fun create(file: File, scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())): DataStore<PairingRecords> =
      DataStoreFactory.create(
        serializer = RecordsSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler {
          Log.w(TAG, "Eslesme kaydi bozuk, bos kayitla degistirildi (yeniden eslesme gerekir)", it)
          PairingRecords()
        },
        scope = scope,
        produceFile = { file },
      )
  }
}

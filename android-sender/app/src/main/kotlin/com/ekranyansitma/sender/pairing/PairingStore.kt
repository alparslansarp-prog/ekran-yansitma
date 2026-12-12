package com.ekranyansitma.sender.pairing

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

/**
 * Eslesmis TV'ler ve baglanti gecmisi (docs/protokol.md 3.5), DataStore ile uygulama verisinde.
 * Kurallar [PairingRecords]'ta; bu sinif yalnizca okur/yazar. Gizli bilgi YAZILMAZ.
 * Dosya bozuksa bos kayitla degistirilir (TV'ler yeniden secilir; guven parmak izinden gelir).
 */
class PairingStore(private val dataStore: DataStore<PairingRecords>, private val nowMs: () -> Long = System::currentTimeMillis) {

  val records: Flow<PairingRecords> = dataStore.data

  suspend fun current(): PairingRecords = dataStore.data.first()

  /**
   * PIN (ileride QR) eslesmesi basariyla bitti: TV kaydedilir (varsa eslesme tarihi yenilenir).
   * Eslesme bir yansitma baglantisi olmadigindan gecmise yazilmaz.
   */
  suspend fun pair(name: String, fingerprint: String, id: String?): PairingRecords =
    dataStore.updateData { it.pair(name, fingerprint, nowMs(), id) }

  /**
   * Parmak izi TLS'te DOGRULANMIS bir oturum acildiginda cagrilir: TV kayitliysa ad ve kimlik yenilenir
   * ve baglanti gecmise yazilir. Kayitli olmayan TV EKLENMEZ: eslesme yalnizca [pair] ile (PIN/QR) olur
   * (FAZ 4 adim 5; adim 4'teki "ilk baglanti eslesme sayilir" gecici karari bitti).
   */
  suspend fun onVerifiedConnection(name: String, fingerprint: String, id: String?): PairingRecords =
    dataStore.updateData { r ->
      val existing = r.find(fingerprint) ?: return@updateData r
      val refreshed = if (existing.name != name || (id != null && existing.id != id)) {
        r.pair(name, fingerprint, existing.pairedAtMs, id)
      } else {
        r
      }
      refreshed.recordConnection(fingerprint, nowMs())
    }

  suspend fun unpair(fingerprint: String): PairingRecords = dataStore.updateData { it.unpair(fingerprint) }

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

    private fun create(file: File): DataStore<PairingRecords> =
      DataStoreFactory.create(
        serializer = RecordsSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler {
          Log.w(TAG, "Eslesme kaydi bozuk, bos kayitla degistirildi", it)
          PairingRecords()
        },
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        produceFile = { file },
      )
  }
}

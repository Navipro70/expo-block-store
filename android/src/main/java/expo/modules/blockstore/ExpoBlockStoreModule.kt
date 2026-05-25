package expo.modules.blockstore

import com.google.android.gms.auth.blockstore.Blockstore
import com.google.android.gms.auth.blockstore.BlockstoreClient
import com.google.android.gms.auth.blockstore.DeleteBytesRequest
import com.google.android.gms.auth.blockstore.RetrieveBytesRequest
import com.google.android.gms.auth.blockstore.StoreBytesData
import expo.modules.kotlin.Promise
import expo.modules.kotlin.exception.CodedException
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

// Thin wrapper over Google Play services Block Store. Each function spins up a
// `BlockstoreClient`, performs one operation, and bridges the resulting Task to
// an Expo Promise. Values are stored as UTF-8 bytes under a caller-supplied key.
class ExpoBlockStoreModule : Module() {
  private fun client(): BlockstoreClient? {
    val context = appContext.reactContext ?: return null
    return Blockstore.getClient(context)
  }

  override fun definition() = ModuleDefinition {
    Name("ExpoBlockStore")

    Constants(
      // Mirrors BlockstoreClient.MAX_SIZE / MAX_ENTRY_COUNT (stable, documented).
      "MAX_ENTRY_SIZE" to 4096,
      "MAX_ENTRY_COUNT" to 16,
    )

    AsyncFunction("setItem") { key: String, value: String, shouldBackupToCloud: Boolean, promise: Promise ->
      val client = client() ?: run {
        promise.resolve(false)
        return@AsyncFunction
      }
      val data = StoreBytesData.Builder()
        .setBytes(value.toByteArray(Charsets.UTF_8))
        .setKeys(listOf(key))
        .setShouldBackupToCloud(shouldBackupToCloud)
        .build()
      client.storeBytes(data)
        .addOnSuccessListener { promise.resolve(true) }
        .addOnFailureListener { promise.reject(CodedException(it)) }
    }

    AsyncFunction("getItem") { key: String, promise: Promise ->
      val client = client() ?: run {
        promise.resolve(null)
        return@AsyncFunction
      }
      val request = RetrieveBytesRequest.Builder()
        .setKeys(listOf(key))
        .build()
      client.retrieveBytes(request)
        .addOnSuccessListener { response ->
          val bytes = response.blockstoreDataMap[key]?.bytes
          promise.resolve(bytes?.toString(Charsets.UTF_8))
        }
        .addOnFailureListener { promise.reject(CodedException(it)) }
    }

    AsyncFunction("getAllItems") { promise: Promise ->
      val client = client() ?: run {
        promise.resolve(emptyMap<String, String>())
        return@AsyncFunction
      }
      val request = RetrieveBytesRequest.Builder()
        .setRetrieveAll(true)
        .build()
      client.retrieveBytes(request)
        .addOnSuccessListener { response ->
          val result = response.blockstoreDataMap.mapValues {
            it.value.bytes.toString(Charsets.UTF_8)
          }
          promise.resolve(result)
        }
        .addOnFailureListener { promise.reject(CodedException(it)) }
    }

    AsyncFunction("removeItem") { key: String, promise: Promise ->
      val client = client() ?: run {
        promise.resolve(false)
        return@AsyncFunction
      }
      val request = DeleteBytesRequest.Builder()
        .setKeys(listOf(key))
        .build()
      client.deleteBytes(request)
        .addOnSuccessListener { deleted -> promise.resolve(deleted == true) }
        .addOnFailureListener { promise.reject(CodedException(it)) }
    }

    AsyncFunction("clear") { promise: Promise ->
      val client = client() ?: run {
        promise.resolve(false)
        return@AsyncFunction
      }
      val request = DeleteBytesRequest.Builder()
        .setDeleteAll(true)
        .build()
      client.deleteBytes(request)
        .addOnSuccessListener { deleted -> promise.resolve(deleted == true) }
        .addOnFailureListener { promise.reject(CodedException(it)) }
    }

    AsyncFunction("isEndToEndEncryptionAvailable") { promise: Promise ->
      val client = client() ?: run {
        promise.resolve(false)
        return@AsyncFunction
      }
      client.isEndToEndEncryptionAvailable()
        .addOnSuccessListener { available -> promise.resolve(available == true) }
        .addOnFailureListener { promise.reject(CodedException(it)) }
    }
  }
}

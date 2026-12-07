package com.nearer.app

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** User-entered or explicitly confirmed observations; never a model-generated diagnosis. */
internal data class ScannerHealthRecord(
    val id: String = UUID.randomUUID().toString(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val examination: String,
    val notes: String,
    val observations: String = "",
    val status: String = "Personal observation — not a diagnosis"
)

/** AES-GCM encrypted local text record store. Images/audio are deliberately not stored here. */
internal class ScannerHealthRecordStore(private val directory: File) {
    companion object {
        private const val KEY_ALIAS = "nearer.health.records.v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    fun save(record: ScannerHealthRecord): Boolean = runCatching {
        require(record.id.matches(Regex("[A-Za-z0-9-]{1,80}"))) { "Invalid record ID" }
        require(record.examination.length in 1..120) { "The examination title is too long." }
        require(record.notes.length <= 4_000 && record.observations.length <= 4_000 && record.status.length <= 240) {
            "This health note is too long. Please shorten it and try again."
        }
        check(directory.mkdirs() || directory.isDirectory)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val payload = JSONObject()
            .put("id", record.id).put("createdAtMillis", record.createdAtMillis)
            .put("examination", record.examination).put("notes", record.notes)
            .put("observations", record.observations).put("status", record.status)
            .toString().toByteArray(Charsets.UTF_8)
        val envelope = JSONObject()
            .put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("data", Base64.encodeToString(cipher.doFinal(payload), Base64.NO_WRAP))
        ScannerAtomicFile.write(File(directory, "${record.id}.health"), ".health.part") { output ->
            output.write(envelope.toString().toByteArray(Charsets.UTF_8))
        }
        true
    }.getOrDefault(false)

    fun list(): List<ScannerHealthRecord> = directory.listFiles { file -> file.extension == "health" && file.length() in 1..32_768 }
        ?.mapNotNull { file -> runCatching { decrypt(file) }.getOrNull() }
        ?.sortedByDescending { it.createdAtMillis } ?: emptyList()

    fun delete(id: String): Boolean {
        if (!id.matches(Regex("[A-Za-z0-9-]{1,80}"))) return false
        return File(directory, "$id.health").delete()
    }

    private fun decrypt(file: File): ScannerHealthRecord {
        val envelope = JSONObject(file.readText(Charsets.UTF_8))
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)))
        val json = JSONObject(String(cipher.doFinal(Base64.decode(envelope.getString("data"), Base64.NO_WRAP)), Charsets.UTF_8))
        return ScannerHealthRecord(
            id = json.getString("id"), createdAtMillis = json.getLong("createdAtMillis"),
            examination = json.getString("examination"), notes = json.getString("notes"),
            observations = json.optString("observations", ""),
            status = json.optString("status", "Personal observation — not a diagnosis")
        )
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }
}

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

/** Encrypted local media vault. It stores bytes only after an explicit user Save action. */
internal class ScannerHealthPrivateMediaStore(private val directory: File) {
    companion object { private const val ALIAS = "nearer.health.media.v1" }
    fun save(source: File, kind: String): String? = runCatching {
        require(source.isFile && source.length() in 1..(20L * 1024L * 1024L))
        check(directory.mkdirs() || directory.isDirectory)
        val id = UUID.randomUUID().toString()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(source.readBytes())
        val envelope = JSONObject()
            .put("id", id).put("kind", kind.take(32))
            .put("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .put("data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
        ScannerAtomicFile.write(File(directory, "$id.media"), ".media.part") { output ->
            output.write(envelope.toString().toByteArray(Charsets.UTF_8))
        }
        id
    }.getOrNull()

    fun list(): List<Pair<String, String>> = directory.listFiles { it.extension == "media" && it.length() in 1..(28L * 1024L * 1024L) }
        ?.mapNotNull { file -> runCatching {
            val json = JSONObject(file.readText(Charsets.UTF_8))
            json.getString("id") to json.getString("kind")
        }.getOrNull() } ?: emptyList()

    /** Decrypts one user-saved item into a short-lived cache file for in-app preview/playback. */
    fun decryptToCache(id: String, cacheDirectory: File): File? = runCatching {
        require(id.matches(Regex("[A-Za-z0-9-]{1,80}")))
        val mediaFile = File(directory, "$id.media")
        require(mediaFile.isFile && mediaFile.length() in 1..(28L * 1024L * 1024L))
        val envelope = JSONObject(mediaFile.readText(Charsets.UTF_8))
        require(envelope.getString("id") == id)
        val kind = envelope.getString("kind")
        val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
        val encrypted = Base64.decode(envelope.getString("data"), Base64.NO_WRAP)
        require(encrypted.size in 1..(20 * 1024 * 1024 + 32))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        val plain = cipher.doFinal(encrypted)
        require(plain.isNotEmpty() && plain.size <= 20 * 1024 * 1024)
        check(cacheDirectory.mkdirs() || cacheDirectory.isDirectory)
        val extension = if (kind == "cough-voice") "m4a" else "jpg"
        val preview = File(cacheDirectory, "nearer-health-preview-$id.$extension")
        ScannerAtomicFile.write(preview, ".preview.part") { output -> output.write(plain) }
        preview
    }.getOrNull()

    fun delete(id: String): Boolean {
        if (!id.matches(Regex("[A-Za-z0-9-]{1,80}"))) return false
        return File(directory, "$id.media").delete()
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }
}

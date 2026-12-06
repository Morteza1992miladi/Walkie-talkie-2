package com.example.data.crypto

import android.util.Base64
import com.example.data.model.HotspotPairingPayload
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.Deflater
import java.util.zip.Inflater
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedEnvelope(
    val iv: String,
    val ciphertext: String
)

object WaveLinkCrypto {
    private val secureRandom = SecureRandom()
    private val json = Json { ignoreUnknownKeys = true }

    fun deriveAesKey(channelCode: String, passcode: String): SecretKeySpec {
        val normalizedChannel = channelCode.trim().uppercase()
        val keyMaterial = "$normalizedChannel:$passcode".toCharArray()
        val salt = "wavelink-e2ee-$normalizedChannel".toByteArray(StandardCharsets.UTF_8)
        val spec = PBEKeySpec(keyMaterial, salt, 60_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        return SecretKeySpec(derived, "AES")
    }

    fun encryptString(key: SecretKeySpec, plaintext: String): EncryptedEnvelope {
        return encryptBytes(key, plaintext.toByteArray(StandardCharsets.UTF_8))
    }

    fun encryptBytes(key: SecretKeySpec, plaintext: ByteArray): EncryptedEnvelope {
        val iv = ByteArray(12)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plaintext)
        return EncryptedEnvelope(
            iv = Base64.encodeToString(iv, Base64.NO_WRAP),
            ciphertext = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        )
    }

    fun decryptBytes(key: SecretKeySpec, ivBase64: String, ciphertextBase64: String): ByteArray {
        val iv = Base64.decode(ivBase64, Base64.DEFAULT)
        val cipherBytes = Base64.decode(ciphertextBase64, Base64.DEFAULT)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherBytes)
    }

    fun decryptString(key: SecretKeySpec, ivBase64: String, ciphertextBase64: String): String {
        val plain = decryptBytes(key, ivBase64, ciphertextBase64)
        return String(plain, StandardCharsets.UTF_8)
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun deriveMqttTopic(channelCode: String, passcode: String): String {
        val hash = sha256Hex("wavelink-channel-v2:${channelCode.trim().uppercase()}:$passcode")
        return "wavelink/v2/${hash.take(32)}"
    }

    fun shortTag(seed: String = "${System.currentTimeMillis()}:${secureRandom.nextInt()}"): String {
        val raw = sha256Hex(seed).take(8).uppercase()
        return "WL-$raw"
    }

    fun randomPasscode(): String {
        val chars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        return buildString {
            repeat(6) {
                append(chars[secureRandom.nextInt(chars.length)])
            }
        }
    }

    fun encodeCompactPairing(payload: HotspotPairingPayload): String {
        val jsonStr = json.encodeToString(payload)
        val rawBytes = jsonStr.toByteArray(StandardCharsets.UTF_8)
        return try {
            val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
            deflater.setInput(rawBytes)
            deflater.finish()
            val out = ByteArrayOutputStream()
            val buf = ByteArray(1024)
            while (!deflater.finished()) {
                val count = deflater.deflate(buf)
                out.write(buf, 0, count)
            }
            deflater.end()
            val compressed = out.toByteArray()
            val b64 = Base64.encodeToString(compressed, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            "WL1:$b64"
        } catch (_: Exception) {
            val b64 = Base64.encodeToString(rawBytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            "WL0:$b64"
        }
    }

    fun decodeCompactPairing(code: String): HotspotPairingPayload? {
        val trimmed = code.trim()
        return try {
            when {
                trimmed.startsWith("WL1:") -> {
                    val b64 = trimmed.removePrefix("WL1:")
                    val compressed = Base64.decode(b64, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                    val inflater = Inflater(true)
                    inflater.setInput(compressed)
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(1024)
                    while (!inflater.finished()) {
                        val count = inflater.inflate(buf)
                        if (count == 0 && inflater.needsInput()) break
                        out.write(buf, 0, count)
                    }
                    inflater.end()
                    val jsonStr = String(out.toByteArray(), StandardCharsets.UTF_8)
                    json.decodeFromString<HotspotPairingPayload>(jsonStr)
                }
                trimmed.startsWith("WL0:") -> {
                    val b64 = trimmed.removePrefix("WL0:")
                    val raw = Base64.decode(b64, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                    val jsonStr = String(raw, StandardCharsets.UTF_8)
                    json.decodeFromString<HotspotPairingPayload>(jsonStr)
                }
                trimmed.startsWith("{") -> {
                    json.decodeFromString<HotspotPairingPayload>(trimmed)
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }
}

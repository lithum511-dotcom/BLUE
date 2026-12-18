package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object CryptoUtils {
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val ITERATIONS = 15_000
    private const val KEY_BITS = 256

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(pin.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun deriveChatFingerprint(conversationId: String, memberUids: List<String>): String {
        val seed = (listOf(conversationId) + memberUids.sorted()).joinToString(":")
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
        return digest.take(12).chunked(2).joinToString(" ") { pair ->
            pair.joinToString("") { "%02X".format(it) }
        }
    }

    fun encryptBackup(plainJson: String, passphrase: String): String {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters." }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }

        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val secret = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec).encoded
        val aesKey = SecretKeySpec(secret, "AES")

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        val combined = ByteArray(SALT_LEN + IV_LEN + encrypted.size)
        System.arraycopy(salt, 0, combined, 0, SALT_LEN)
        System.arraycopy(iv, 0, combined, SALT_LEN, IV_LEN)
        System.arraycopy(encrypted, 0, combined, SALT_LEN + IV_LEN, encrypted.size)
        return "BCBAK1:" + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptBackup(cipherBlob: String, passphrase: String): String {
        require(cipherBlob.startsWith("BCBAK1:")) { "Invalid Blue Chat encrypted backup format." }
        val combined = Base64.decode(cipherBlob.removePrefix("BCBAK1:"), Base64.NO_WRAP)
        require(combined.size > SALT_LEN + IV_LEN) { "Corrupted encrypted backup payload." }

        val salt = combined.copyOfRange(0, SALT_LEN)
        val iv = combined.copyOfRange(SALT_LEN, SALT_LEN + IV_LEN)
        val ciphertext = combined.copyOfRange(SALT_LEN + IV_LEN, combined.size)

        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val secret = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec).encoded
        val aesKey = SecretKeySpec(secret, "AES")

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, aesKey, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }
}

object SriLankaPhoneUtils {
    fun normalizePhone(raw: String): String? {
        val cleaned = raw.trim().replace(Regex("[\\s\\-()]"), "")
        if (cleaned.isEmpty()) return null
        return when {
            cleaned.startsWith("+94") && cleaned.length == 12 && cleaned.drop(1).all { it.isDigit() } -> cleaned
            cleaned.startsWith("94") && cleaned.length == 11 && cleaned.all { it.isDigit() } -> "+$cleaned"
            cleaned.startsWith("0") && cleaned.length == 10 && cleaned.all { it.isDigit() } -> "+94${cleaned.drop(1)}"
            cleaned.length == 9 && cleaned.all { it.isDigit() } -> "+94$cleaned"
            cleaned.startsWith("+") && cleaned.length in 8..16 && cleaned.drop(1).all { it.isDigit() } -> cleaned
            else -> null
        }
    }

    fun hashPhone(normalizedPhone: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(normalizedPhone.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

object MediaUtils {
    fun compressImageUriToBase64(context: Context, uri: Uri, maxDim: Int = 520, maxBytes: Int = 180_000): String? {
        return try {
            val stream = context.contentResolver.openInputStream(uri) ?: return null
            val original = BitmapFactory.decodeStream(stream)
            stream.close()
            if (original == null) return null

            val ratio = minOf(maxDim.toFloat() / original.width, maxDim.toFloat() / original.height, 1f)
            val targetW = (original.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (original.height * ratio).toInt().coerceAtLeast(1)
            val scaled = if (ratio < 1f) Bitmap.createScaledBitmap(original, targetW, targetH, true) else original

            var quality = 78
            var bytes: ByteArray
            do {
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                bytes = baos.toByteArray()
                quality -= 12
            } while (bytes.size > maxBytes && quality >= 30)

            if (scaled !== original) scaled.recycle()
            original.recycle()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e("MediaUtils", "Failed to compress image", e)
            null
        }
    }

    fun decodeBase64ToBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun getFileDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            } ?: uri.lastPathSegment ?: "document"
        } catch (_: Exception) {
            uri.lastPathSegment ?: "document"
        }
    }

    sealed interface VideoEncodeResult {
        data class Ready(val base64: String, val name: String) : VideoEncodeResult
        data class TooLargeForFirestore(val sizeKb: Long) : VideoEncodeResult
        data object Failed : VideoEncodeResult
    }

    fun encodeVideoUriToBase64(context: Context, uri: Uri, maxRawBytes: Int = 240_000): VideoEncodeResult {
        return try {
            val name = getFileDisplayName(context, uri)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return VideoEncodeResult.Failed
            if (bytes.size > maxRawBytes) {
                VideoEncodeResult.TooLargeForFirestore((bytes.size / 1024L).coerceAtLeast(1L))
            } else {
                VideoEncodeResult.Ready(Base64.encodeToString(bytes, Base64.NO_WRAP), name)
            }
        } catch (e: Exception) {
            Log.e("MediaUtils", "Failed to read video", e)
            VideoEncodeResult.Failed
        }
    }

    fun writeBase64VideoToTempFile(context: Context, base64: String): File? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            val file = File(context.cacheDir, "vid_${base64.hashCode()}.mp4")
            if (!file.exists()) {
                file.writeBytes(bytes)
            }
            file
        } catch (e: Exception) {
            Log.e("MediaUtils", "Failed to decode video", e)
            null
        }
    }
}

class VoiceNoteManager(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentFile: File? = null

    fun startRecording(): Boolean {
        return try {
            stopRecordingAndEncode()
            val outFile = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            currentFile = outFile
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(32000)
                setAudioSamplingRate(16000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = rec
            true
        } catch (e: Exception) {
            Log.e("VoiceNote", "Recording start failed", e)
            currentFile = null
            recorder = null
            false
        }
    }

    fun stopRecordingAndEncode(): String? {
        return try {
            recorder?.apply {
                try {
                    stop()
                } catch (_: Exception) {
                }
                release()
            }
            recorder = null
            val file = currentFile ?: return null
            currentFile = null
            if (!file.exists() || file.length() == 0L || file.length() > 240_000L) {
                file.delete()
                return null
            }
            val bytes = file.readBytes()
            file.delete()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e("VoiceNote", "Recording encode failed", e)
            null
        }
    }

    fun playBase64Audio(base64: String, onComplete: () -> Unit = {}) {
        try {
            stopPlayback()
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            val temp = File(context.cacheDir, "play_${System.currentTimeMillis()}.m4a")
            temp.writeBytes(bytes)
            val mp = MediaPlayer()
            mp.setDataSource(temp.absolutePath)
            mp.setOnCompletionListener {
                temp.delete()
                stopPlayback()
                onComplete()
            }
            mp.prepare()
            mp.start()
            player = mp
        } catch (e: Exception) {
            Log.e("VoiceNote", "Playback failed", e)
            onComplete()
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }
}

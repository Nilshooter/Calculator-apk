package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Hardware-backed Android Keystore AES-256-GCM encryption manager for vault files, notes,
 * PBKDF2 PIN hashing, and passphrase-encrypted portable backup archives.
 */
class VaultCryptoManager {

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS = "calc_vault_aes256_master_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val GCM_IV_LENGTH = 12
        private const val CHUNK_SIZE_BYTES = 64 * 1024
        private const val FILE_MAGIC = 0x43564C31 // "CVL1"
        private const val BACKUP_MAGIC = 0x43564231 // "CVB1"
        private const val PIN_PBKDF2_ITERATIONS = 65_536
        private const val BACKUP_PBKDF2_ITERATIONS = 100_000
        private const val KEY_LENGTH_BITS = 256
    }

    private val secureRandom = SecureRandom()

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(KEY_LENGTH_BITS)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    fun encryptBytes(plainBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainBytes)
        val result = ByteArray(1 + iv.size + cipherBytes.size)
        result[0] = iv.size.toByte()
        System.arraycopy(iv, 0, result, 1, iv.size)
        System.arraycopy(cipherBytes, 0, result, 1 + iv.size, cipherBytes.size)
        return result
    }

    fun decryptBytes(encryptedBytes: ByteArray): ByteArray {
        require(encryptedBytes.size > 1 + GCM_IV_LENGTH) { "Invalid encrypted payload" }
        val ivLength = encryptedBytes[0].toInt() and 0xFF
        require(ivLength in 12..16 && encryptedBytes.size > 1 + ivLength) { "Invalid IV header" }
        val iv = encryptedBytes.copyOfRange(1, 1 + ivLength)
        val cipherPayload = encryptedBytes.copyOfRange(1 + ivLength, encryptedBytes.size)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherPayload)
    }

    fun encryptText(plainText: String): String {
        val encrypted = encryptBytes(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    fun decryptText(encodedCipherText: String): String {
        val decoded = Base64.decode(encodedCipherText, Base64.NO_WRAP)
        return String(decryptBytes(decoded), Charsets.UTF_8)
    }

    /**
     * Streams any size file into chunked AES-256-GCM frames on disk to avoid OOM on large media.
     */
    fun encryptStreamToFile(input: InputStream, destFile: File): Long {
        val key = getOrCreateMasterKey()
        var totalPlainBytes = 0L
        val buffer = ByteArray(CHUNK_SIZE_BYTES)

        DataOutputStream(FileOutputStream(destFile).buffered()).use { dos ->
            dos.writeInt(FILE_MAGIC)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                totalPlainBytes += read
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val encryptedChunk = cipher.doFinal(buffer, 0, read)
                dos.writeByte(iv.size)
                dos.write(iv)
                dos.writeInt(encryptedChunk.size)
                dos.write(encryptedChunk)
            }
            // Write end-of-stream marker
            dos.writeByte(0)
        }
        return totalPlainBytes
    }

    fun decryptFileToStream(sourceFile: File, output: OutputStream) {
        val key = getOrCreateMasterKey()
        DataInputStream(FileInputStream(sourceFile).buffered()).use { dis ->
            val magic = dis.readInt()
            require(magic == FILE_MAGIC) { "Unsupported vault file format" }
            while (true) {
                val ivLen = dis.readUnsignedByte()
                if (ivLen == 0) break
                require(ivLen in 12..16) { "Corrupted IV length" }
                val iv = ByteArray(ivLen)
                dis.readFully(iv)
                val chunkLen = dis.readInt()
                require(chunkLen > 0 && chunkLen <= CHUNK_SIZE_BYTES + 64) { "Invalid chunk size" }
                val encryptedChunk = ByteArray(chunkLen)
                dis.readFully(encryptedChunk)
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                val plainChunk = cipher.doFinal(encryptedChunk)
                output.write(plainChunk)
            }
            output.flush()
        }
    }

    fun decryptFileToBytes(sourceFile: File): ByteArray {
        val baos = java.io.ByteArrayOutputStream()
        decryptFileToStream(sourceFile, baos)
        return baos.toByteArray()
    }

    /**
     * Generates a PBKDF2-HMAC-SHA256 hash and random 16-byte salt for the 4/6-digit vault PIN.
     */
    fun createPinHash(pin: String): Pair<String, String> {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        val derived = derivePbkdf2Key(pin.toCharArray(), salt, PIN_PBKDF2_ITERATIONS)
        val hashBase64 = Base64.encodeToString(derived, Base64.NO_WRAP)
        val saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        return hashBase64 to saltBase64
    }

    fun verifyPin(pin: String, storedHashBase64: String, storedSaltBase64: String): Boolean {
        if (storedHashBase64.isBlank() || storedSaltBase64.isBlank()) return false
        return try {
            val salt = Base64.decode(storedSaltBase64, Base64.NO_WRAP)
            val expected = Base64.decode(storedHashBase64, Base64.NO_WRAP)
            val actual = derivePbkdf2Key(pin.toCharArray(), salt, PIN_PBKDF2_ITERATIONS)
            MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Encrypts a portable backup payload using a user-supplied passphrase (PBKDF2 + AES-256-GCM).
     */
    fun encryptBackupStream(plainInput: InputStream, encryptedOutput: OutputStream, passphrase: String) {
        require(passphrase.length >= 4) { "Passphrase too short" }
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        val keyBytes = derivePbkdf2Key(passphrase.toCharArray(), salt, BACKUP_PBKDF2_ITERATIONS)
        val secretKey = SecretKeySpec(keyBytes, "AES")

        val buffer = ByteArray(CHUNK_SIZE_BYTES)
        DataOutputStream(encryptedOutput.buffered()).use { dos ->
            dos.writeInt(BACKUP_MAGIC)
            dos.write(salt)
            while (true) {
                val read = plainInput.read(buffer)
                if (read == -1) break
                val iv = ByteArray(GCM_IV_LENGTH)
                secureRandom.nextBytes(iv)
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                val encrypted = cipher.doFinal(buffer, 0, read)
                dos.writeByte(iv.size)
                dos.write(iv)
                dos.writeInt(encrypted.size)
                dos.write(encrypted)
            }
            dos.writeByte(0)
            dos.flush()
        }
    }

    /**
     * Decrypts a user-selected portable .cvault backup archive using the user's passphrase.
     */
    fun decryptBackupStream(encryptedInput: InputStream, plainOutput: OutputStream, passphrase: String) {
        DataInputStream(encryptedInput.buffered()).use { dis ->
            val magic = dis.readInt()
            require(magic == BACKUP_MAGIC) { "Invalid backup archive format" }
            val salt = ByteArray(16)
            dis.readFully(salt)
            val keyBytes = derivePbkdf2Key(passphrase.toCharArray(), salt, BACKUP_PBKDF2_ITERATIONS)
            val secretKey = SecretKeySpec(keyBytes, "AES")

            while (true) {
                val ivLen = dis.readUnsignedByte()
                if (ivLen == 0) break
                require(ivLen in 12..16) { "Corrupted backup header" }
                val iv = ByteArray(ivLen)
                dis.readFully(iv)
                val chunkLen = dis.readInt()
                require(chunkLen > 0 && chunkLen <= CHUNK_SIZE_BYTES + 64) { "Invalid backup chunk" }
                val encrypted = ByteArray(chunkLen)
                dis.readFully(encrypted)
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                val plain = cipher.doFinal(encrypted)
                plainOutput.write(plain)
            }
            plainOutput.flush()
        }
    }

    /**
     * Opens an OutputStream that encrypts all written bytes in 64KB authenticated AES-256-GCM chunks
     * derived from the user's passphrase (PBKDF2-HMAC-SHA256, 100k iterations).
     */
    fun openBackupEncryptingStream(dest: OutputStream, passphrase: String): OutputStream {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters" }
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        val keyBytes = derivePbkdf2Key(passphrase.toCharArray(), salt, BACKUP_PBKDF2_ITERATIONS)
        val secretKey = SecretKeySpec(keyBytes, "AES")
        val dos = DataOutputStream(dest.buffered())
        dos.writeInt(BACKUP_MAGIC)
        dos.write(salt)
        return ChunkedAesGcmOutputStream(dos, secretKey, secureRandom)
    }

    /**
     * Opens an InputStream that verifies and decrypts chunked AES-256-GCM backup data using the user's passphrase.
     */
    fun openBackupDecryptingStream(src: InputStream, passphrase: String): InputStream {
        val dis = DataInputStream(src.buffered())
        val magic = dis.readInt()
        require(magic == BACKUP_MAGIC) { "Invalid backup file format" }
        val salt = ByteArray(16)
        dis.readFully(salt)
        val keyBytes = derivePbkdf2Key(passphrase.toCharArray(), salt, BACKUP_PBKDF2_ITERATIONS)
        val secretKey = SecretKeySpec(keyBytes, "AES")
        return ChunkedAesGcmInputStream(dis, secretKey)
    }

    private fun derivePbkdf2Key(chars: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private class ChunkedAesGcmOutputStream(
        private val dos: DataOutputStream,
        private val secretKey: SecretKey,
        private val secureRandom: SecureRandom
    ) : OutputStream() {
        private val buffer = ByteArray(CHUNK_SIZE_BYTES)
        private var pos = 0
        private var closed = false

        override fun write(b: Int) {
            buffer[pos++] = b.toByte()
            if (pos == buffer.size) flushChunk()
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            var offset = off
            var remaining = len
            while (remaining > 0) {
                val space = buffer.size - pos
                val toCopy = minOf(space, remaining)
                System.arraycopy(b, offset, buffer, pos, toCopy)
                pos += toCopy
                offset += toCopy
                remaining -= toCopy
                if (pos == buffer.size) flushChunk()
            }
        }

        private fun flushChunk() {
            if (pos == 0) return
            val iv = ByteArray(GCM_IV_LENGTH)
            secureRandom.nextBytes(iv)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val encrypted = cipher.doFinal(buffer, 0, pos)
            dos.writeByte(iv.size)
            dos.write(iv)
            dos.writeInt(encrypted.size)
            dos.write(encrypted)
            pos = 0
        }

        override fun flush() {
            flushChunk()
            dos.flush()
        }

        override fun close() {
            if (!closed) {
                closed = true
                flushChunk()
                dos.writeByte(0)
                dos.flush()
                dos.close()
            }
        }
    }

    private class ChunkedAesGcmInputStream(
        private val dis: DataInputStream,
        private val secretKey: SecretKey
    ) : InputStream() {
        private var currentChunk: ByteArray = ByteArray(0)
        private var pos = 0
        private var eof = false

        private fun loadNextChunk(): Boolean {
            if (eof) return false
            val ivLen = dis.readUnsignedByte()
            if (ivLen == 0) {
                eof = true
                return false
            }
            require(ivLen in 12..16) { "Corrupted backup IV length" }
            val iv = ByteArray(ivLen)
            dis.readFully(iv)
            val chunkLen = dis.readInt()
            require(chunkLen > 0 && chunkLen <= CHUNK_SIZE_BYTES + 64) { "Invalid backup chunk size" }
            val encrypted = ByteArray(chunkLen)
            dis.readFully(encrypted)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            currentChunk = cipher.doFinal(encrypted)
            pos = 0
            return true
        }

        override fun read(): Int {
            if (pos >= currentChunk.size && !loadNextChunk()) return -1
            return currentChunk[pos++].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            if (pos >= currentChunk.size && !loadNextChunk()) return -1
            val available = currentChunk.size - pos
            val toRead = minOf(available, len)
            System.arraycopy(currentChunk, pos, b, off, toRead)
            pos += toRead
            return toRead
        }

        override fun close() {
            dis.close()
        }
    }
}

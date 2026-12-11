package com.example.blogadmin.core.session

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 登录 token 的落盘保护：优先用 Android Keystore 里的 AES-GCM 密钥加密。
 *
 * 个别设备的 Keystore 不可用或会抛异常，这时退回明文保存——宁可降低一点安全性，
 * 也不能让用户每次打开应用都要重新登录。
 */
class TokenCipher {

    /** 加密后带 "enc:" 前缀；退回明文时带 "raw:" 前缀。 */
    fun seal(plain: String): String {
        val encrypted = runCatching { encrypt(plain) }
            .onFailure { Log.w(TAG, "Keystore 加密失败，退回明文保存", it) }
            .getOrNull()
        return if (encrypted != null) "enc:$encrypted" else "raw:$plain"
    }

    /** 解密失败（密钥丢失、密文损坏）时返回 null，调用方按未登录处理。 */
    fun open(stored: String): String? = when {
        stored.startsWith("enc:") -> runCatching { decrypt(stored.removePrefix("enc:")) }.getOrNull()
        stored.startsWith("raw:") -> stored.removePrefix("raw:")
        else -> null
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val cipherText = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + cipherText, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val iv = bytes.copyOfRange(0, IV_LENGTH)
        val cipherText = bytes.copyOfRange(IV_LENGTH, bytes.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val TAG = "TokenCipher"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "blog_admin_session"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LENGTH = 12
        const val TAG_BITS = 128
    }
}

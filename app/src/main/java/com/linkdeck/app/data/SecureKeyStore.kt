package com.linkdeck.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 사용자가 등록한 AI API 키를 앱 안에서만 쓰는 암호화 저장소.
 *
 * - 실제 키는 **Android Keystore**(소프트웨어 추출 불가) 안의 AES-256 키로만 풀 수 있게
 *   `AES/GCM/NoPadding` 으로 암호화해 `linkdeck_secure_prefs.xml` 에 저장한다.
 * - 저장 값 형식: `v1:<base64(iv)>:<base64(ciphertext)>` — IV 는 매번 새로 만든다.
 * - 이 파일은 `res/xml/backup_rules.xml`·`res/xml/data_extraction_rules.xml` 에서
 *   백업·기기 이전 대상에서 제외한다. 백업본에 암호문이 섞여 나가도 복호화 키(Keystore)는
 *   기기를 떠나지 않지만, 애초에 내보내지 않는 쪽이 안전하다.
 * - 화면에는 원문을 다시 보여주지 않고 `••••abcd` 요약(mask)만 보여준다.
 */
class SecureKeyStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // ---------------------------------------------------------------- 키

    /** 키를 암호화해 저장하고, 화면에 보여줄 마스킹 요약을 돌려준다. */
    fun saveKey(provider: AiProvider, rawKey: String): String? {
        val key = rawKey.trim()
        if (key.isEmpty()) return null
        val encrypted = runCatching { encrypt(key) }.getOrNull() ?: return null
        val mask = AiSecrets.mask(key)
        prefs.edit()
            .putString(keyPref(provider), encrypted)
            .putString(maskPref(provider), mask)
            .apply()
        return mask
    }

    /** 저장된 키를 복호화해 돌려준다. 없거나 풀 수 없으면 null. */
    fun readKey(provider: AiProvider): String? {
        val stored = prefs.getString(keyPref(provider), null) ?: return null
        val plain = runCatching { decrypt(stored) }.getOrNull()
        if (plain.isNullOrBlank()) {
            // Keystore 키가 사라졌거나(앱 데이터 일부만 복원 등) 값이 깨진 경우: 남은 암호문을 지운다.
            deleteKey(provider)
            return null
        }
        return plain
    }

    fun hasKey(provider: AiProvider): Boolean = readKey(provider) != null

    /** 저장된 키의 마스킹 요약. 저장된 적이 없으면 빈 문자열. */
    fun mask(provider: AiProvider): String = prefs.getString(maskPref(provider), null).orEmpty()

    fun deleteKey(provider: AiProvider) {
        prefs.edit()
            .remove(keyPref(provider))
            .remove(maskPref(provider))
            .apply()
    }

    // ---------------------------------------------------------------- 설정

    var provider: AiProvider
        get() = AiProvider.fromId(prefs.getString(KEY_PROVIDER, null))
        set(value) = prefs.edit().putString(KEY_PROVIDER, value.id).apply()

    /** 제공자별 모델명. 저장된 값이 없으면 그 제공자의 기본 모델. */
    fun model(provider: AiProvider): String =
        prefs.getString(modelPref(provider), null)?.takeIf { it.isNotBlank() } ?: provider.defaultModel

    fun setModel(provider: AiProvider, model: String) {
        val value = model.trim().take(64)
        prefs.edit().apply {
            if (value.isEmpty()) remove(modelPref(provider)) else putString(modelPref(provider), value)
        }.apply()
    }

    /** 새 링크를 가져올 때마다 AI 로 자동 분류할지. */
    var autoClassify: Boolean
        get() = prefs.getBoolean(KEY_AUTO, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO, value).apply()

    // ---------------------------------------------------------------- 암호화

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return "v1:" + base64(iv) + ":" + base64(encrypted)
    }

    private fun decrypt(stored: String): String {
        val parts = stored.split(":")
        if (parts.size != 3 || parts[0] != "v1") error("지원하지 않는 저장 형식")
        val iv = unBase64(parts[1])
        val body = unBase64(parts[2])
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(body), Charsets.UTF_8)
    }

    /** Keystore 안의 AES 키를 가져오고, 없으면 만든다. */
    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun base64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun unBase64(text: String): ByteArray = Base64.decode(text, Base64.NO_WRAP)

    private fun keyPref(provider: AiProvider) = "ai_key_${provider.id}"

    private fun maskPref(provider: AiProvider) = "ai_key_mask_${provider.id}"

    private fun modelPref(provider: AiProvider) = "ai_model_${provider.id}"

    companion object {
        /** 앱 전용 SharedPreferences 파일. 백업·기기 이전에서 제외한다. */
        const val PREFS_NAME = "linkdeck_secure_prefs"

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "linkdeck_ai_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128

        private const val KEY_PROVIDER = "ai_provider"
        private const val KEY_AUTO = "ai_auto_classify"
    }
}

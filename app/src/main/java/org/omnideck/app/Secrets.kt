package org.omnideck.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Claves de servicios y sesiones del usuario. Se cifran con AES-GCM y una clave que no sale del Android Keystore;
 * no se guardan en claro, no van en el APK y la copia de seguridad de Android está desactivada para la app.
 */
object Secrets {
    private const val ALIAS = "omnideck.secrets.v1"
    private fun prefs(c: Context) = c.getSharedPreferences("secrets", Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).build())
        return gen.generateKey()
    }

    fun put(c: Context, name: String, value: String?) {
        if (value.isNullOrBlank()) { prefs(c).edit(commit = true) { remove(name) }; return }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val data = cipher.iv + cipher.doFinal(value.toByteArray())
        prefs(c).edit(commit = true) { putString(name, Base64.encodeToString(data, Base64.NO_WRAP)) }
    }

    /** El valor guardado, o null si no existe o no se puede descifrar (por ejemplo, tras borrar los datos del Keystore). */
    fun get(c: Context, name: String): String? = runCatching {
        val raw = Base64.decode(prefs(c).getString(name, null) ?: return null, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, raw, 0, 12)) }
        String(cipher.doFinal(raw, 12, raw.size - 12))
    }.getOrNull()

    fun has(c: Context, name: String) = prefs(c).contains(name)
    fun clear(c: Context) = prefs(c).edit(commit = true) { clear() }

    const val TGDB = "tgdb.key"
    const val SGDB = "sgdb.key"
    const val IGDB_ID = "igdb.id"
    const val IGDB_SECRET = "igdb.secret"
    const val RA_USER = "ra.user"
    const val RA_TOKEN = "ra.token"
}

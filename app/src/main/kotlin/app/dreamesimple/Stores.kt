package app.dreamesimple

import android.content.Context
import androidx.annotation.StringRes
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps the Dreame account on the phone. The account is encrypted with an AES key that lives in the Android
 * keystore and never leaves it, and the encrypted text is written synchronously so it survives the app being closed.
 */
class KeystoreCredentialStore(context: Context) : CredentialStore {
    private val prefs = context.getSharedPreferences("account_v2", Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    override fun save(credentials: Credentials): Boolean = try {
        val json = JSONObject()
            .put("region", credentials.region)
            .put("email", credentials.email)
            .put("password", credentials.password)
            .toString()
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val encrypted = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        val text = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP)
        prefs.edit().putString("account", text).commit()
    } catch (_: Exception) {
        false
    }

    override fun load(): Credentials? {
        val text = prefs.getString("account", null) ?: return null
        return try {
            val (iv, encrypted) = text.split(":").map { Base64.decode(it, Base64.NO_WRAP) }
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            }
            val json = JSONObject(String(cipher.doFinal(encrypted), Charsets.UTF_8))
            Credentials(json.getString("region"), json.getString("email"), json.getString("password"))
        } catch (_: Exception) {
            null
        }
    }

    override fun clear() {
        prefs.edit().clear().commit()
    }

    private companion object {
        const val ALIAS = "dreame_simple_account"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

enum class ThemeMode(@StringRes val label: Int) {
    AUTO(R.string.theme_auto),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
}

/** The language of the app's own texts. AUTO follows the phone, falling back to English. */
enum class AppLanguage(val tag: String?, @StringRes val label: Int?, val nativeName: String?) {
    AUTO(null, R.string.lang_auto, null),
    ITALIAN("it", null, "Italiano"),
    ENGLISH("en", null, "English"),
    FRENCH("fr", null, "Français"),
}

/** The look of the app, as chosen on the settings screen. Colours are stored as ARGB numbers. */
data class AppSettings(
    val textScale: Float = 1.15f,
    val theme: ThemeMode = ThemeMode.DARK,
    val accent: Long = SettingsOptions.accents.first().argb,
    /** Null means the colour that suits the theme. */
    val textColor: Long? = null,
    val language: AppLanguage = AppLanguage.AUTO,
)

data class ColorOption(@StringRes val label: Int, val argb: Long)

object SettingsOptions {
    val textSizes = listOf(
        R.string.size_normal to 1.0f,
        R.string.size_large to 1.15f,
        R.string.size_xlarge to 1.35f,
        R.string.size_huge to 1.6f,
    )

    val accents = listOf(
        ColorOption(R.string.acc_teal, 0xFF00796B),
        ColorOption(R.string.acc_blue, 0xFF1565C0),
        ColorOption(R.string.acc_green, 0xFF2E7D32),
        ColorOption(R.string.acc_orange, 0xFFE65100),
        ColorOption(R.string.acc_red, 0xFFC62828),
        ColorOption(R.string.acc_purple, 0xFF6A1B9A),
    )

    val textColors: List<Pair<Long?, Int>> = listOf(
        null to R.string.tc_auto,
        0xFF000000 to R.string.tc_black,
        0xFF0D2B5C to R.string.tc_dark_blue,
        0xFF1B3A1B to R.string.tc_dark_green,
        0xFFFFFFFF to R.string.tc_white,
        0xFFFFEB3B to R.string.tc_yellow,
    )
}

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun read(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            textScale = prefs.getFloat("textScale", defaults.textScale),
            theme = ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: defaults.theme,
            accent = prefs.getLong("accent", defaults.accent),
            textColor = if (prefs.contains("textColor")) prefs.getLong("textColor", 0) else null,
            language = AppLanguage.entries.firstOrNull { it.name == prefs.getString("language", null) } ?: defaults.language,
        )
    }

    fun update(change: (AppSettings) -> AppSettings) {
        val new = change(_settings.value)
        prefs.edit().apply {
            putFloat("textScale", new.textScale)
            putString("theme", new.theme.name)
            putLong("accent", new.accent)
            putString("language", new.language.name)
            if (new.textColor == null) remove("textColor") else putLong("textColor", new.textColor)
        }.apply()
        _settings.value = new
    }

    fun reset() {
        // The language is kept: it is not a matter of looks, and resetting it could leave the person reading a language they cannot.
        val language = _settings.value.language
        prefs.edit().clear().putString("language", language.name).apply()
        _settings.value = AppSettings(language = language)
    }
}

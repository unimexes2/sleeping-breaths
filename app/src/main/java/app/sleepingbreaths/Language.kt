package app.sleepingbreaths

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.icu.util.ULocale
import android.os.Build
import android.os.LocaleList
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import java.util.Locale

/** Every language the app is translated into, each under its own name, so that people find theirs whatever the screen shows now. */
val LANGUAGES = listOf(
    "id" to "Bahasa Indonesia", "de" to "Deutsch", "en" to "English", "es" to "Español", "fr" to "Français", "it" to "Italiano",
    "nl" to "Nederlands", "pl" to "Polski", "pt" to "Português (Brasil)", "vi" to "Tiếng Việt", "tr" to "Türkçe",
    "ru" to "Русский", "uk" to "Українська", "ar" to "العربية", "hi" to "हिन्दी",
    "zh" to "简体中文", "zh-Hant" to "繁體中文", "ja" to "日本語", "ko" to "한국어",
)

private const val LANGUAGE = "language"
private fun Context.settings() = getSharedPreferences("settings", 0)

/** The tag of the language chosen for this app, or null when it follows the phone. From Android 13 on, Android itself remembers it. */
fun Context.chosenLanguage(): String? =
    if (Build.VERSION.SDK_INT >= 33) getSystemService(LocaleManager::class.java).applicationLocales.takeIf { !it.isEmpty }?.let { knownTag(it[0]) }
    else settings().getString(LANGUAGE, null)

/** Returns true if the screen has to be made again to show it. Android 13 and later do that themselves. */
fun Context.chooseLanguage(tag: String?): Boolean {
    if (Build.VERSION.SDK_INT >= 33) {
        getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag.orEmpty())
        return false
    }
    settings().edit { putString(LANGUAGE, tag) }
    return true
}

/** Before Android 13: this context, in the chosen language. */
fun Context.inChosenLanguage(): Context {
    if (Build.VERSION.SDK_INT >= 33) return this
    val here = settings().getString(LANGUAGE, null)?.let { tag ->
        createConfigurationContext(Configuration().apply {
            setLocale(Locale.forLanguageTag(tag))
            fontScale = 0f // Not chosen here: leaves the text size of the phone alone.
        })
    } ?: this
    here.tellDateWindow()
    return here
}

/**
 * Android's own date window takes its language from the default of the whole app, not from the screen it opens on. Before Android 13,
 * Android puts that back to the language of the phone at every change, such as turning the phone, so tell it again before opening one.
 */
fun Context.tellDateWindow() {
    if (Build.VERSION.SDK_INT < 33) LocaleList.setDefault(resources.configuration.locales)
}

/** The choice made before the phone was updated to Android 13, or copied from an older phone. */
fun Context.handLanguageToAndroid() {
    if (Build.VERSION.SDK_INT < 33) return
    val tag = settings().getString(LANGUAGE, null) ?: return
    settings().edit { remove(LANGUAGE) }
    if (chosenLanguage() == null) chooseLanguage(tag)
}

/** Android's settings may say "pt-BR" or "zh-Hant-TW" where our list says "pt" or "zh-Hant". */
fun knownTag(locale: Locale): String? {
    val full = ULocale.addLikelySubtags(ULocale.forLocale(locale))
    // toLanguageTag, because Android calls Indonesian "in" or "id" depending on its version.
    val language = locale.toLanguageTag().substringBefore('-')
    val tag = if (language == "zh" && full.script == "Hant") "zh-Hant" else language
    return tag.takeIf { LANGUAGES.any { (known) -> known == tag } }
}

@Composable
fun LanguageCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var choosing by remember { mutableStateOf(false) }
    val chosen = context.chosenLanguage()
    val likePhone = stringResource(R.string.language_of_phone)

    Card(modifier) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = stringResource(R.string.change)) { choosing = true }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 16.dp)) {
                Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium)
                Text(LANGUAGES.find { it.first == chosen }?.second ?: likePhone, Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // For someone who can't read the language the app is in now.
            Icon(painterResource(R.drawable.ic_globe), null, tint = MaterialTheme.colorScheme.primary)
        }
    }
    if (choosing) AlertDialog(
        onDismissRequest = { choosing = false },
        title = { Text(stringResource(R.string.language)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                for ((tag, name) in listOf(null to likePhone) + LANGUAGES) Row(
                    Modifier.fillMaxWidth().selectable(tag == chosen, role = Role.RadioButton) {
                        choosing = false
                        if (tag != chosen && context.chooseLanguage(tag)) activity?.recreate()
                    }.heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(tag == chosen, null)
                    Text(name, Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
                }
            }
        },
        confirmButton = { TextButton({ choosing = false }) { Text(stringResource(R.string.back)) } },
    )
}

package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

/** Locale de la app: español del dispositivo si lo es; si no, español neutro. */
fun appLocaleFor(languageTag: String?): Locale {
    val parsed = Locale.forLanguageTag(languageTag.orEmpty())
    return if (parsed.language == "es") parsed else Locale.forLanguageTag("es")
}

fun appLocaleFor(configuration: android.content.res.Configuration): Locale =
    appLocaleFor(configuration.locales[0]?.toLanguageTag())

@Composable
fun rememberAppLocale(): Locale {
    val configuration = LocalConfiguration.current
    return remember(configuration) { appLocaleFor(configuration) }
}

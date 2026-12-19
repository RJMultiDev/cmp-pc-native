package androidx.compose.ui.text.intl

import androidx.compose.runtime.Immutable
import kotlinx.cinterop.*

internal actual fun createPlatformLocaleDelegate(): PlatformLocaleDelegate =
    object : PlatformLocaleDelegate {
        override val current: LocaleList
            get() {
                val tag = listOf("LC_ALL", "LC_MESSAGES", "LANG")
                    .firstNotNullOfOrNull { platform.posix.getenv(it)?.toKString()?.takeIf(String::isNotBlank) }
                    ?.substringBefore('.')?.substringBefore('@') ?: "und"
                return LocaleList(Locale(if (tag == "C" || tag == "POSIX") "en-US" else tag))
            }
    }

@Immutable
actual class Locale actual constructor(languageTag: String) {
    private val parts = languageTag.replace('_', '-').split('-')
    actual val language: String = parts.first().lowercase().ifEmpty { "und" }
    actual val script: String = parts.getOrNull(1)?.takeIf { it.length == 4 && it.all(Char::isLetter) }
        ?.lowercase()?.replaceFirstChar { it.uppercase() }.orEmpty()
    private val regionIndex = if (script.isEmpty()) 1 else 2
    actual val region: String = parts.getOrNull(regionIndex)
        ?.takeIf { (it.length == 2 && it.all(Char::isLetter)) || (it.length == 3 && it.all(Char::isDigit)) }
        ?.uppercase().orEmpty()
    private val tag = (listOf(language, script, region).filter(String::isNotEmpty) +
        parts.drop(regionIndex + if (region.isEmpty()) 0 else 1).map(String::lowercase)).joinToString("-")

    actual fun toLanguageTag(): String = tag

    actual override fun equals(other: Any?): Boolean = other is Locale && tag == other.tag

    actual override fun hashCode(): Int = tag.hashCode()

    actual override fun toString(): String = tag

    actual companion object {
        actual val current: Locale
            get() = platformLocaleDelegate.current[0]
    }
}

internal actual fun Locale.isRtl(): Boolean =
    script in setOf("Arab", "Hebr", "Thaa", "Nkoo") ||
        (script.isEmpty() && language in setOf("ar", "fa", "he", "ur", "ps", "yi", "dv"))

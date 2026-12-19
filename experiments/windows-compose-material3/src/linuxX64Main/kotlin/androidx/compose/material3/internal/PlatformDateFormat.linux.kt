package androidx.compose.material3.internal

import androidx.compose.material3.CalendarLocale
import kotlinx.cinterop.*
import kotlinx.datetime.TimeZone
import org.jetbrains.skia.impl.Library

import kotlin.native.SymbolName
import kotlin.time.Instant

internal actual class PlatformDateFormat actual constructor(private val locale: CalendarLocale) {
    private val languageTag = locale.toLanguageTag()
    private val gregorianLocale = "$languageTag@calendar=gregorian"

    actual val firstDayOfWeek: Int
        get() = memScoped { firstWeekday(gregorianLocale.cstr.ptr) }

    actual val weekdayNames: List<Pair<String, String>>
        get() = (0L..6L).map { day ->
            // 1970-01-05 was a Monday.
            val millis = (day + 4) * 86_400_000
            formatWithPattern(millis, "EEEE", mutableMapOf()) to
                formatWithPattern(millis, "EEEEE", mutableMapOf())
        }

    actual fun formatWithPattern(
        utcTimeMillis: Long,
        pattern: String,
        cache: MutableMap<String, Any>,
    ): String = memScoped {
        Library.staticLoad()
        val name = gregorianLocale.cstr.ptr
        val input = pattern.wcstr.ptr
        icuString { buffer, size -> nativeFormat(name, input, utcTimeMillis, buffer, size) }
    }

    actual fun formatWithSkeleton(
        utcTimeMillis: Long,
        skeleton: String,
        cache: MutableMap<String, Any>,
    ): String {
        val pattern = cache.getOrPut("win32-skeleton:$gregorianLocale:$skeleton") {
            resolvePattern(skeleton)
        } as String
        return formatWithPattern(utcTimeMillis, pattern, cache)
    }

    actual fun parse(
        date: String,
        pattern: String,
        locale: CalendarLocale,
        cache: MutableMap<String, Any>,
    ): CalendarDate? = memScoped {
        Library.staticLoad()
        val result = alloc<LongVar>()
        val name = "${locale.toLanguageTag()}@calendar=gregorian".cstr.ptr
        val parsed = nativeParse(name, pattern.wcstr.ptr, date.wcstr.ptr, date.length, result.ptr)
        if (parsed != 1) null else Instant.fromEpochMilliseconds(result.value).toCalendarDate(TimeZone.UTC)
    }

    actual fun getDateInputFormat(): DateInputFormat =
        datePatternAsInputFormat(resolvePattern("yMd"))

    actual fun is24HourFormat(): Boolean =
        resolvePattern("jm").any { it == 'H' || it == 'k' }

    private fun resolvePattern(skeleton: String): String = memScoped {
        Library.staticLoad()
        val name = gregorianLocale.cstr.ptr
        val input = skeleton.wcstr.ptr
        icuString { buffer, size -> nativePattern(name, input, buffer, size) }
    }
}

@SymbolName("cmp_first_weekday")
private external fun firstWeekday(locale: CPointer<ByteVar>): Int

private inline fun MemScope.icuString(
    read: (CPointer<UShortVar>?, Int) -> Int,
): String {
    val size = read(null, 0)
    check(size >= 0) { "ICU date formatting failed" }
    val buffer = allocArray<UShortVar>(size + 1)
    check(read(buffer, size + 1) == size) { "ICU date formatting size changed" }
    return CharArray(size) { buffer[it].toInt().toChar() }.concatToString()
}

@SymbolName("cmp_win_icu_date_pattern")
private external fun nativePattern(
    locale: CPointer<ByteVar>, skeleton: CPointer<UShortVar>, output: CPointer<UShortVar>?, size: Int,
): Int

@SymbolName("cmp_win_icu_format_date")
private external fun nativeFormat(
    locale: CPointer<ByteVar>, pattern: CPointer<UShortVar>, millis: Long, output: CPointer<UShortVar>?, size: Int,
): Int

@SymbolName("cmp_win_icu_parse_date")
private external fun nativeParse(
    locale: CPointer<ByteVar>, pattern: CPointer<UShortVar>, text: CPointer<UShortVar>, length: Int, millis: CPointer<LongVar>,
): Int

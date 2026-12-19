#include <unicode/ucal.h>

extern "C" int cmp_first_weekday(const char* locale) {
    UErrorCode status = U_ZERO_ERROR;
    auto* calendar = ucal_open(nullptr, 0, locale, UCAL_GREGORIAN, &status);
    if (U_FAILURE(status)) return 1;
    int day = ucal_getAttribute(calendar, UCAL_FIRST_DAY_OF_WEEK);
    ucal_close(calendar);
    return (day + 5) % 7 + 1;
}

// The static Skia archive hides these two ICU entry points used by Skiko Native.
extern "C" const char* cmp_icu_default();
extern "C" int32_t cmp_icu_tag(const char*, char*, int32_t, UBool, UErrorCode*);

extern "C" const char* uloc_getDefault_skiko() { return cmp_icu_default(); }
extern "C" int32_t uloc_toLanguageTag_skiko(
    const char* locale, char* buffer, int32_t size, UBool strict, UErrorCode* status
) {
    return cmp_icu_tag(locale, buffer, size, strict, status);
}

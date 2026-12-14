/* Added for AEmulator Plus, 2026-12-14: the host's locale, as guest boot properties. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import java.util.Locale

/**
 * Maps the phone's locale to the guest's locale properties, so a machine boots in the language the phone is used in
 * instead of the firmware's default (usually en-US).
 *
 * Which property does this depends on the guest's Android version:
 * - **5.0+** reads `persist.sys.locale` (`en-US`); a **script** (`sr-Latn-RS`) is only included on **7.0+**, where the
 *   framework's locale handling understands script subtags.
 * - **2.x–4.4** reads `persist.sys.language` + `persist.sys.country` instead — writing `persist.sys.locale` there
 *   would change nothing.
 *
 * Values are validated before they become a property: a malformed host locale must leave the firmware's default
 * alone rather than put garbage into `build.prop`-style overrides. Pure functions, so the JVM tests pin every case.
 */
object GuestLocale {
    /**
     * The properties for a guest on [api] with the host's [language] (ISO 639), [country] (ISO 3166) and [script]
     * (ISO 15924, may be blank). An empty map means "leave the firmware's own locale".
     */
    fun properties(language: String, country: String, script: String, api: Int): Map<String, String> {
        val lang = language.trim().lowercase(Locale.US)
        val region = country.trim().uppercase(Locale.US)
        val scriptCode = script.trim()
        // property values, not free text: letters only, and the lengths the ISO codes actually have
        if (lang.length !in 2..8 || !lang.all { it.isLetter() }) return emptyMap()
        if (region.isNotEmpty() && (region.length !in 2..3 || !region.all { it.isLetter() })) return emptyMap()
        if (scriptCode.isNotEmpty() && (scriptCode.length != 4 || !scriptCode.all { it.isLetter() })) return emptyMap()
        val out = LinkedHashMap<String, String>()
        if (api >= 21) {
            val tag = StringBuilder(lang)
            if (api >= 24 && scriptCode.isNotEmpty()) {
                tag.append('-').append(scriptCode[0].uppercaseChar()).append(scriptCode.substring(1).lowercase(Locale.US))
            }
            if (region.isNotEmpty()) tag.append('-').append(region)
            out["persist.sys.locale"] = tag.toString()
        } else {
            out["persist.sys.language"] = lang
            if (region.isNotEmpty()) out["persist.sys.country"] = region
        }
        return out
    }

    /** [properties] for the phone's current locale. */
    fun hostProperties(api: Int): Map<String, String> {
        val locale = Locale.getDefault()
        return properties(locale.language, locale.country, runCatching { locale.script }.getOrDefault(""), api)
    }
}

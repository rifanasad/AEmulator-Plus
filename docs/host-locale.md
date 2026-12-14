# Host language in the guest

A machine now boots in the phone's language and region instead of the firmware's default (usually en-US).
VM settings → OS behavior → **Use host language** (on by default, stored per machine as `hostLocale` in the image
JSON, applied at the next full boot). Off keeps the firmware's own locale, which is the old behaviour.

## Which property is written

| Guest Android | Property | Example (host `in-ID`) |
| --- | --- | --- |
| 5.0–6.0 (API 21–23) | `persist.sys.locale` | `in-ID` |
| 7.0+ (API 24+) | `persist.sys.locale`, script included | `sr-Latn-RS`, `zh-Hans-CN` |
| 2.x–4.4 (API < 21) | `persist.sys.language` + `persist.sys.country` | `in` + `ID` |

Script subtags are only written for 7.0+, where the framework understands them; on older guests they are dropped
rather than producing a locale tag the guest cannot parse.

Both boot paths (the normal one and the MMI/charging one) apply the mapping right after `persist.sys.timezone`, so
language and time zone always come from the same host configuration.

## Safety rules

`GuestLocale.properties` validates before writing: the language must be 2–8 letters, the region 2–3 letters, the
script exactly 4 letters. Anything else — including a string with whitespace or `key=value` injection — returns an
empty map, so the firmware's default is left untouched. Case is normalized (`EN`/`us` → `en-US`, `hans` → `Hans`).

## Code

- `app/src/main/java/app/aemu/core/GuestLocale.kt`: `properties(language, country, script, api)` and
  `hostProperties(api)` (reads `Locale.getDefault()`).
- `app/src/main/java/app/aemu/core/GuestVm.kt`: both `persist.sys.timezone` sites.
- `app/src/main/java/app/aemu/core/GuestImage.kt`: `VmSettings.hostLocale` (JSON round-trip, default on).
- `app/src/main/java/app/aemu/ui/SettingsSheet.kt`: the toggle, `vs_host_locale` in English and Indonesian.
- `app/src/test/java/app/aemu/core/GuestLocaleTest.kt`: per-version mapping, scripts, normalization, malformed input,
  and the setting's round trip.

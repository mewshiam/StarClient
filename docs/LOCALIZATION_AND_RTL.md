# Localization & RTL Support

StarClient is designed from the ground up for **English (`en`)** and **Persian (`fa` - RTL)** alongside **Arabic (`ar` - RTL)**, **German (`de`)**, **Spanish (`es`)**, **French (`fr`)**, **Turkish (`tr`)**, and **Russian (`ru`)**.

## Per-App Language Switching

- Supported locales are declared in [locales_config.xml](../app/src/main/res/xml/locales_config.xml) and referenced from `AndroidManifest.xml` (`android:localeConfig`).
- [LocaleManager.kt](../app/src/main/java/io/github/mewshiam/starclient/app/i18n/LocaleManager.kt) uses `AppCompatDelegate.setApplicationLocales(...)` backed by `MainActivity : AppCompatActivity`, allowing instant in-app language switching on Android 8–15+.

---

## RTL Engineering Guidelines

When contributing UI or strings, always follow these rules:

1. **Directional Modifiers**: Use `padding(start = ..., end = ...)`, `Alignment.CenterStart` / `CenterEnd`, and `Arrangement.Start` / `End`—never hardcoded `left` or `right`.
2. **Directional Icons**: Use `Icons.AutoMirrored.*` for `ArrowBack`, `ArrowForward`, `Send`, `ExitToApp`, `Chat`, `ScreenShare`, `StopScreenShare`, `VolumeUp`, and `VolumeOff`.
3. **BiDi-Safe Technical Text**: Wrap server hostnames, `:port`, `ts3server://` URIs, TeamSpeak Unique IDs, ping counters (`42 ms`), and stream preset resolutions (`720p @ 30fps`) in `LtrText(...)` so numbers and punctuation never invert inside RTL sentences.
4. **Channel Tree Indentation**: Nest channels with `Modifier.padding(start = indentDp)` so hierarchy indents cleanly from the right edge in Persian and Arabic.
5. **Android Lint Format & Plurals**:
   - Every `<plurals>` resource in `values-ar` must provide `zero`, `one`, `two`, `few`, `many`, and `other`.
   - Every `<plurals>` resource in `values-ru` must provide `one`, `few`, `many`, and `other`.
   - Strings containing a literal `%` without format arguments (such as `100%`) should include `formatted="false"` to satisfy Android Lint `[StringFormatInvalid]`.

---

## Adding a New Language

1. Create `app/src/main/res/values-<bcp47>/strings.xml` translating all keys from `app/src/main/res/values/strings.xml`.
2. Add `<locale android:name="<bcp47>" />` to `app/src/main/res/xml/locales_config.xml`.
3. Add an `AppLanguage` entry in `LocaleManager.kt` (setting `isRtl = true` for RTL scripts).
4. Run `:app:lintDebug` (or push a PR for CI) to verify zero `MissingTranslation`, `MissingQuantity`, or `StringFormatInvalid` errors.

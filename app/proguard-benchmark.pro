# benchmark only (release/R2). The E2E runs inside the app's process and uses these by name, which R8
# can't see; everything else is minified exactly as in release.
-keep class io.github.acdc14.lino.R$* { *; }
-keep class io.github.acdc14.lino.debug.** { *; }
-keep class io.github.acdc14.lino.emoji.EmojiRecents, io.github.acdc14.lino.emoji.EmojiRecents$* { *; }
-keep class io.github.acdc14.lino.ime.KeyboardView, io.github.acdc14.lino.ime.KeyboardView$* { *; }
-keep class io.github.acdc14.lino.ime.LinoInputMethodService, io.github.acdc14.lino.ime.LinoInputMethodService$* { *; }
-keep class io.github.acdc14.lino.ime.LongPressDelay { *; }
-keep class io.github.acdc14.lino.language.ActiveLanguage, io.github.acdc14.lino.language.ActiveLanguage$* { *; }
-keep class io.github.acdc14.lino.learning.** { *; }
-keep class io.github.acdc14.lino.prefs.** { *; }
-keep class io.github.acdc14.lino.settings.SettingsRepository, io.github.acdc14.lino.settings.SettingsRepository$* { *; }
-keep class io.github.acdc14.lino.theme.** { *; }
# Libraries the test APK shares with the app, so it doesn't carry its own copy.
-keep class kotlin.** { *; }
-keep class kotlinx.coroutines.** { *; }
-keep class androidx.annotation.** { *; }
-keep class androidx.concurrent.** { *; }
-keep class androidx.lifecycle.** { *; }
-keep class androidx.tracing.** { *; }

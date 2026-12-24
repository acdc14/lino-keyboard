package io.github.acdc14.lino.e2e

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList

/** [context] in the app's own locale (`cmd locale set-app-locales`), for the texts the settings show. */
fun appLocalized(context: Context): Context {
    val locales =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales
        } else {
            LocaleList.getEmptyLocaleList()
        }
    return if (locales.isEmpty) context else context.createConfigurationContext(Configuration().apply { setLocales(locales) })
}

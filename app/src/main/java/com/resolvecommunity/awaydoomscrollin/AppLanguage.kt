package com.resolvecommunity.awaydoomscrollin

import android.content.Context
import java.util.Locale

/**
 * The interface languages. The app follows the phone: Greek on a phone set
 * to Greek, English everywhere else (res/values).
 */
enum class AppLanguage(val code: String) {
    EN("en"),
    EL("el");

    companion object {
        fun current(): AppLanguage = if (Locale.getDefault().language == "el") EL else EN
    }
}

/**
 * Text for the parts of the app that run without an Activity: the curtains
 * and the notifications drawn by the accessibility service.
 */
object AppText {
    @Volatile private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun language(): AppLanguage = AppLanguage.current()

    fun get(id: Int, vararg args: Any): String {
        val res = appContext?.resources ?: return ""
        return if (args.isEmpty()) res.getString(id) else res.getString(id, *args)
    }
}

package com.chronoflip.app.phase2

import android.content.Context

/** User-selected visual tokens are local; no downloaded themes or fonts are required. */
class Phase2Preferences(context: Context) {
    private val prefs = context.getSharedPreferences("chronoflip_visual", Context.MODE_PRIVATE)
    var themeId: String
        get() = prefs.getString("theme_id", "mint_dark") ?: "mint_dark"
        set(value) { require(value in setOf("mint_dark", "paper_light", "midnight")); prefs.edit().putString("theme_id", value).apply() }
    var fontId: String
        get() = prefs.getString("font_id", "system") ?: "system"
        set(value) { require(value in setOf("system", "serif", "monospace")); prefs.edit().putString("font_id", value).apply() }
}

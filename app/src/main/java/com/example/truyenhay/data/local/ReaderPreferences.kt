package com.example.truyenhay.data.local

import android.content.Context
import android.content.SharedPreferences

class ReaderPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_FONT_SIZE = "font_size"
        private const val KEY_THEME = "theme"
        private const val KEY_LINE_SPACING = "line_spacing"
        private const val KEY_MARGIN = "margin"
        private const val KEY_ALIGNMENT = "alignment"
        private const val KEY_FONT_FAMILY = "font_family"
        private const val KEY_AUTO_SCROLL_ENABLED = "auto_scroll_enabled"
        private const val KEY_AUTO_SCROLL_SPEED = "auto_scroll_speed"

        const val THEME_LIGHT = "light"
        const val THEME_SEPIA = "sepia"
        const val THEME_DARK = "dark"
        const val THEME_CREAM = "cream"
        const val THEME_GRAY = "gray"
        const val THEME_GREEN = "green"

        const val SPACING_1 = 1.0f
        const val SPACING_2 = 1.2f
        const val SPACING_3 = 1.4f
        const val SPACING_4 = 1.6f
        const val SPACING_5 = 1.8f
        const val SPACING_6 = 2.0f
        const val SPACING_7 = 2.2f

        const val MARGIN_1 = 8
        const val MARGIN_2 = 16
        const val MARGIN_3 = 24
        const val MARGIN_4 = 32

        const val ALIGN_LEFT = "left"
        const val ALIGN_JUSTIFY = "justify"

        const val FONT_DEFAULT = "sans-serif"
        const val FONT_SERIF = "serif"
        const val FONT_CURSIVE = "cursive"
        const val FONT_MONOSPACE = "monospace"
        const val FONT_ROBOTO = "Roboto"
        const val FONT_OPEN_SANS = "Open Sans"
        const val FONT_LATO = "Lato"
        const val FONT_OSWALD = "Oswald"
        const val FONT_SLABO = "Slabo 27px"
        const val FONT_MERRIWEATHER = "Merriweather"
        const val FONT_PLAYFAIR = "Playfair Display"
        const val FONT_ROBOTO_CONDENSED = "Roboto Condensed"
        const val FONT_PT_SANS = "PT Sans"
        const val FONT_PT_SERIF = "PT Serif"
        const val FONT_SOURCE_SANS = "Source Sans Pro"
        const val FONT_SOURCE_SERIF = "Source Serif Pro"
        const val FONT_MONTSERRAT = "Montserrat"
        const val FONT_RALEWAY = "Raleway"
        const val FONT_TIMES_NEW_ROMAN = "Times New Roman"
    }

    var fontSize: Int
        get() = prefs.getInt(KEY_FONT_SIZE, 18)
        set(value) = prefs.edit().putInt(KEY_FONT_SIZE, value).apply()

    var theme: String
        get() = prefs.getString(KEY_THEME, THEME_LIGHT) ?: THEME_LIGHT
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    var lineSpacing: Float
        get() = prefs.getFloat(KEY_LINE_SPACING, SPACING_2)
        set(value) = prefs.edit().putFloat(KEY_LINE_SPACING, value).apply()

    var margin: Int
        get() = prefs.getInt(KEY_MARGIN, MARGIN_2)
        set(value) = prefs.edit().putInt(KEY_MARGIN, value).apply()

    var alignment: String
        get() = prefs.getString(KEY_ALIGNMENT, ALIGN_LEFT) ?: ALIGN_LEFT
        set(value) = prefs.edit().putString(KEY_ALIGNMENT, value).apply()

    var fontFamily: String
        get() = prefs.getString(KEY_FONT_FAMILY, FONT_DEFAULT) ?: FONT_DEFAULT
        set(value) = prefs.edit().putString(KEY_FONT_FAMILY, value).apply()

    var autoScrollEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SCROLL_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SCROLL_ENABLED, value).apply()

    var autoScrollSpeed: Int
        get() = prefs.getInt(KEY_AUTO_SCROLL_SPEED, 10)
        set(value) = prefs.edit().putInt(KEY_AUTO_SCROLL_SPEED, value).apply()

    fun resetToDefault() {
        prefs.edit().clear().apply()
    }
}

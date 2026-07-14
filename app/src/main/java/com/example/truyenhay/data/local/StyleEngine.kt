package com.example.truyenhay.data.local

object StyleEngine {

    fun wrapHtml(content: String, prefs: ReaderPreferences): String {
        return """
            <html>
            <head>
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <style id="reader-style">
                    body {
                        font-size: ${prefs.fontSize}px;
                        line-height: ${prefs.lineSpacing};
                        padding: ${prefs.margin}px;
                        font-family: ${prefs.fontFamily};
                        text-align: ${prefs.alignment};
                        transition: background-color 0.3s, color 0.3s;
                    }
                    img {
                        max-width: 100%;
                        height: auto;
                    }
                </style>
                <script>
                    function updateStyles(fontSize, lineSpacing, margin, fontFamily, alignment, bgColor, textColor) {
                        var body = document.body;
                        body.style.fontSize = fontSize + 'px';
                        body.style.lineHeight = lineSpacing;
                        body.style.padding = margin + 'px';
                        body.style.fontFamily = fontFamily;
                        body.style.textAlign = alignment;
                        body.style.backgroundColor = bgColor;
                        body.style.color = textColor;
                    }
                </script>
            </head>
            <body style="background-color: ${getBgColor(prefs)}; color: ${getTextColor(prefs)};">
                <div id="content-container">
                    $content
                </div>
            </body>
            </html>
        """.trimIndent()
    }

    fun getBgColor(prefs: ReaderPreferences): String {
        return when (prefs.theme) {
            ReaderPreferences.THEME_SEPIA -> "#F4ECD8"
            ReaderPreferences.THEME_DARK -> "#121212"
            ReaderPreferences.THEME_CREAM -> "#FFF9E1"
            ReaderPreferences.THEME_GRAY -> "#E0E0E0"
            ReaderPreferences.THEME_GREEN -> "#E8F5E9"
            else -> "#FAF9F6"
        }
    }

    fun getTextColor(prefs: ReaderPreferences): String {
        return when (prefs.theme) {
            ReaderPreferences.THEME_SEPIA -> "#5B4636"
            ReaderPreferences.THEME_DARK -> "#E0E0E0"
            ReaderPreferences.THEME_CREAM -> "#424242"
            ReaderPreferences.THEME_GRAY -> "#212121"
            ReaderPreferences.THEME_GREEN -> "#1B5E20"
            else -> "#1A1C1A"
        }
    }
}

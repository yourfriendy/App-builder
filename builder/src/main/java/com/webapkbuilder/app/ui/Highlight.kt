package com.webapkbuilder.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString

/** Small regex based syntax highlighter for HTML, CSS, JavaScript and JSON. */
object Highlighter {
    private class Palette(val keyword: Color, val string: Color, val comment: Color, val number: Color, val tag: Color, val attr: Color)

    private val light = Palette(Color(0xFF8250DF), Color(0xFF0A7B34), Color(0xFF6E7781), Color(0xFFB35900), Color(0xFF0550AE), Color(0xFF953800))
    private val dark = Palette(Color(0xFFD2A8FF), Color(0xFF7EE787), Color(0xFF8B949E), Color(0xFFFFA657), Color(0xFF79C0FF), Color(0xFFFFA657))

    private val number = Regex("""\b\d+(?:\.\d+)?\b""")
    private val string = Regex(""""(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'|`(?:\\.|[^`\\])*`""")
    private val jsKeyword = Regex("""\b(?:const|let|var|function|return|if|else|for|while|do|switch|case|break|continue|new|this|class|extends|import|export|from|default|async|await|try|catch|finally|throw|typeof|instanceof|in|of|null|undefined|true|false)\b""")
    private val jsonKeyword = Regex("""\b(?:true|false|null)\b""")
    private val jsComment = Regex("""//[^\n]*|/\*[\s\S]*?\*/""")
    private val cssComment = Regex("""/\*[\s\S]*?\*/""")
    private val cssProp = Regex("""[a-zA-Z-]+(?=\s*:)""")
    private val cssColor = Regex("""#[0-9a-fA-F]{3,8}\b""")
    private val htmlComment = Regex("""<!--[\s\S]*?-->""")
    private val htmlTag = Regex("""</?[a-zA-Z][\w:-]*|/?>""")
    private val htmlAttr = Regex("""(?<=\s)[a-zA-Z_:][\w:.-]*(?==)""")

    fun highlight(text: String, ext: String, isDark: Boolean): AnnotatedString {
        val p = if (isDark) dark else light
        return buildAnnotatedString {
            append(text)
            fun paint(r: Regex, c: Color) { for (m in r.findAll(text)) addStyle(SpanStyle(color = c), m.range.first, m.range.last + 1) }
            when (ext.lowercase()) {
                "html", "htm", "svg", "xml" -> { paint(htmlTag, p.tag); paint(htmlAttr, p.attr); paint(string, p.string); paint(htmlComment, p.comment) }
                "css" -> { paint(number, p.number); paint(cssColor, p.number); paint(cssProp, p.tag); paint(string, p.string); paint(cssComment, p.comment) }
                "js", "mjs", "ts" -> { paint(number, p.number); paint(jsKeyword, p.keyword); paint(string, p.string); paint(jsComment, p.comment) }
                "json", "webmanifest" -> { paint(number, p.number); paint(jsonKeyword, p.keyword); paint(string, p.string) }
            }
        }
    }
}

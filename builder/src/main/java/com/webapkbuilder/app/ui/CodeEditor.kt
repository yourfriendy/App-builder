package com.webapkbuilder.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CodeEditor(
    value: TextFieldValue, ext: String, onChange: (TextFieldValue) -> Unit, modifier: Modifier = Modifier,
    fontSize: Int = 13, focus: FocusRequester = remember { FocusRequester() },
) {
    val dark = isSystemInDarkTheme()
    val transformation = remember(ext, dark) {
        VisualTransformation { t -> TransformedText(Highlighter.highlight(t.text, ext, dark), OffsetMapping.Identity) }
    }
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxSize().focusRequester(focus).padding(8.dp),
        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = fontSize.sp, lineHeight = (fontSize * 1.5f).sp, color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        visualTransformation = transformation,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Text),
    )
}

private class Key(val label: String, val insert: String, val back: Int = 0)

private val keys = listOf(
    Key("Tab", "  "), Key("<>", "<>", 1), Key("</", "</"), Key("/", "/"), Key("\"\"", "\"\"", 1), Key("{}", "{}", 1),
    Key("()", "()", 1), Key("[]", "[]", 1), Key(";", ";"), Key(":", ":"), Key("=", "="), Key("'", "'"), Key("#", "#"), Key(".", "."),
)

/** A row of symbols that are awkward to reach on a phone keyboard. */
@Composable
fun SymbolBar(value: TextFieldValue, onChange: (TextFieldValue) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).horizontalScroll(rememberScrollState()),
    ) {
        for (k in keys) {
            TextButton(onClick = {
                val start = value.selection.min
                val end = value.selection.max
                val text = value.text.replaceRange(start, end, k.insert)
                onChange(value.copy(text = text, selection = TextRange(start + k.insert.length - k.back)))
            }) { Text(k.label, fontFamily = FontFamily.Monospace) }
        }
    }
}

// Hallow Calculator for Android 1.1 - digit grouping in the typed line (docs/ENGINE.md section 11): the line stays as typed, the box shows
// "1,234,567.5" while you type, and the caret stays after the same digit.
package com.hallow.calculator.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.hallow.calculator.core.Grouping

object GroupDigits : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val before = text.text; val after = Grouping.line(before)
        return TransformedText(AnnotatedString(after), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = Grouping.caret(before, offset, after).coerceIn(0, after.length)
            override fun transformedToOriginal(offset: Int) = Grouping.caret(after, offset, before).coerceIn(0, before.length)
        })
    }
}

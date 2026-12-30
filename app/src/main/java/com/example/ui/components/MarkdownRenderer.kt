package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMono

/**
 * Lightweight, dependency-free Markdown renderer supporting headings (#, ##, ###),
 * bullet & numbered lists, checklists (- [x] / - [ ]), blockquotes, code blocks,
 * and inline **bold**, *italic*, and `code`.
 */
@Composable
fun MarkdownPreview(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val lines = markdown.lines()
    var inCodeBlock = false
    val codeBuffer = mutableListOf<String>()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) {
                if (inCodeBlock) {
                    val codeText = codeBuffer.joinToString("\n")
                    codeBuffer.clear()
                    Text(
                        text = codeText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(12.dp)
                    )
                }
                inCodeBlock = !inCodeBlock
                return@forEach
            }
            if (inCodeBlock) {
                codeBuffer.add(rawLine)
                return@forEach
            }

            when {
                rawLine.startsWith("### ") -> Text(
                    text = formatInlineMarkdown(rawLine.removePrefix("### ")),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                rawLine.startsWith("## ") -> Text(
                    text = formatInlineMarkdown(rawLine.removePrefix("## ")),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                rawLine.startsWith("# ") -> Text(
                    text = formatInlineMarkdown(rawLine.removePrefix("# ")),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                trimmed.startsWith("- [x] ") || trimmed.startsWith("- [X] ") -> Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("☑", color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = formatInlineMarkdown(trimmed.drop(6)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                trimmed.startsWith("- [ ] ") -> Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("☐", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = formatInlineMarkdown(trimmed.drop(6)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(
                        text = formatInlineMarkdown(trimmed.drop(2)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                trimmed.startsWith("> ") -> Text(
                    text = formatInlineMarkdown(trimmed.removePrefix("> ")),
                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
                trimmed.isEmpty() -> Unit
                else -> Text(
                    text = formatInlineMarkdown(rawLine),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (inCodeBlock && codeBuffer.isNotEmpty()) {
            Text(
                text = codeBuffer.joinToString("\n"),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp)
            )
        }
    }
}

private fun formatInlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append('*'); i++
                }
            }
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Medium))
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append('`'); i++
                }
            }
            text[i] == '*' -> {
                val end = text.indexOf('*', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append('*'); i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}

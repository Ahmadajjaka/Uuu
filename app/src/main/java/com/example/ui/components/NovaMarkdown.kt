package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNovaPalette

private sealed interface MdBlock {
  data class Paragraph(val text: String) : MdBlock
  data class Heading(val level: Int, val text: String) : MdBlock
  data class CodeBlock(val language: String, val code: String) : MdBlock
  data class TableBlock(val rows: List<List<String>>) : MdBlock
  data class MathBlock(val latex: String) : MdBlock
}

@Composable
fun NovaMarkdownText(
  markdown: String,
  modifier: Modifier = Modifier,
) {
  val palette = LocalNovaPalette.current
  val blocks = parseMarkdownBlocks(markdown)
  val clipboard = LocalClipboardManager.current

  SelectionContainer(modifier = modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      blocks.forEach { block ->
        when (block) {
          is MdBlock.Heading -> {
            val style =
              when (block.level) {
                1 -> MaterialTheme.typography.titleLarge
                2 -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.labelLarge
              }
            Text(
              text = formatInlineMarkdown(block.text, palette.textPrimary, palette.accentSecondary, palette.codeSurface),
              style = style,
              color = palette.accentSecondary,
            )
          }
          is MdBlock.CodeBlock -> {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = palette.codeSurface,
              border = BorderStroke(1.dp, palette.accentPrimary.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = block.language.ifBlank { "code" },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accentPrimary,
                  )
                  IconButton(
                    onClick = { clipboard.setText(AnnotatedString(block.code)) },
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.ContentCopy,
                      contentDescription = "Copy code",
                      tint = palette.textMuted,
                    )
                  }
                }
                Text(
                  text = block.code,
                  style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                  color = palette.textPrimary,
                  modifier = Modifier.horizontalScroll(rememberScrollState()),
                )
              }
            }
          }
          is MdBlock.MathBlock -> {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = palette.glassElevated,
              border = BorderStroke(1.dp, palette.accentSecondary.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = normalizeMathSymbols(block.latex),
                style = MaterialTheme.typography.bodyLarge.copy(
                  fontFamily = FontFamily.Serif,
                  fontStyle = FontStyle.Italic,
                ),
                color = palette.accentSecondary,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
          is MdBlock.TableBlock -> {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = palette.glassElevated,
              border = BorderStroke(1.dp, palette.glassBorder),
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            ) {
              Column(modifier = Modifier.padding(8.dp)) {
                block.rows.forEachIndexed { rIdx, row ->
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 4.dp),
                  ) {
                    row.forEach { cell ->
                      Text(
                        text = cell,
                        style =
                          if (rIdx == 0) MaterialTheme.typography.labelLarge
                          else MaterialTheme.typography.bodyMedium,
                        color = if (rIdx == 0) palette.accentSecondary else palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp),
                      )
                    }
                  }
                }
              }
            }
          }
          is MdBlock.Paragraph -> {
            Text(
              text = formatInlineMarkdown(block.text, palette.textPrimary, palette.accentSecondary, palette.codeSurface),
              style = MaterialTheme.typography.bodyLarge,
              color = palette.textPrimary,
            )
          }
        }
      }
    }
  }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
  val lines = raw.lines()
  val out = mutableListOf<MdBlock>()
  var i = 0
  val paraBuf = mutableListOf<String>()

  fun flushParagraph() {
    if (paraBuf.isNotEmpty()) {
      out.add(MdBlock.Paragraph(paraBuf.joinToString("\n")))
      paraBuf.clear()
    }
  }

  while (i < lines.size) {
    val line = lines[i]
    val trimmed = line.trim()

    if (trimmed.startsWith("```")) {
      flushParagraph()
      val lang = trimmed.removePrefix("```").trim()
      val codeLines = mutableListOf<String>()
      i++
      while (i < lines.size && !lines[i].trim().startsWith("```")) {
        codeLines.add(lines[i])
        i++
      }
      out.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
      i++
      continue
    }

    if (trimmed.startsWith("$$")) {
      flushParagraph()
      val mathLines = mutableListOf<String>()
      val singleLine = trimmed.removePrefix("$$").removeSuffix("$$").trim()
      if (trimmed.endsWith("$$") && trimmed.length > 4) {
        out.add(MdBlock.MathBlock(singleLine))
        i++
        continue
      }
      i++
      while (i < lines.size && !lines[i].trim().endsWith("$$")) {
        mathLines.add(lines[i])
        i++
      }
      out.add(MdBlock.MathBlock(mathLines.joinToString("\n")))
      i++
      continue
    }

    if (trimmed.startsWith("|") && trimmed.endsWith("|")) {
      flushParagraph()
      val tableRows = mutableListOf<List<String>>()
      while (i < lines.size && lines[i].trim().startsWith("|")) {
        val rowStr = lines[i].trim()
        val isSeparator = rowStr.replace(Regex("[|\\-:\\s]"), "").isEmpty()
        if (!isSeparator) {
          val cells = rowStr.trim('|').split('|').map { it.trim() }
          tableRows.add(cells)
        }
        i++
      }
      if (tableRows.isNotEmpty()) out.add(MdBlock.TableBlock(tableRows))
      continue
    }

    if (trimmed.startsWith("#")) {
      flushParagraph()
      val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 3)
      val headingText = trimmed.drop(level).trim()
      out.add(MdBlock.Heading(level, headingText))
      i++
      continue
    }

    if (trimmed.isEmpty()) {
      flushParagraph()
    } else {
      paraBuf.add(line)
    }
    i++
  }
  flushParagraph()
  return out
}

private fun formatInlineMarkdown(
  text: String,
  primaryColor: Color,
  accentColor: Color,
  codeBg: Color,
): AnnotatedString {
  val normalized = normalizeMathSymbols(text)
  return buildAnnotatedString {
    var idx = 0
    while (idx < normalized.length) {
      when {
        normalized.startsWith("**", idx) -> {
          val end = normalized.indexOf("**", idx + 2)
          if (end != -1) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primaryColor)) {
              append(normalized.substring(idx + 2, end))
            }
            idx = end + 2
          } else {
            append("**")
            idx += 2
          }
        }
        normalized[idx] == '`' -> {
          val end = normalized.indexOf('`', idx + 1)
          if (end != -1) {
            withStyle(
              SpanStyle(
                fontFamily = JetBrainsMonoFontFamily,
                color = accentColor,
                background = codeBg,
              )
            ) {
              append(" ${normalized.substring(idx + 1, end)} ")
            }
            idx = end + 1
          } else {
            append('`')
            idx++
          }
        }
        normalized[idx] == '$' -> {
          val end = normalized.indexOf('$', idx + 1)
          if (end != -1) {
            withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = accentColor)) {
              append(normalized.substring(idx + 1, end))
            }
            idx = end + 1
          } else {
            append('$')
            idx++
          }
        }
        else -> {
          append(normalized[idx])
          idx++
        }
      }
    }
  }
}

private fun normalizeMathSymbols(input: String): String =
  input
    .replace("\\alpha", "α")
    .replace("\\beta", "β")
    .replace("\\gamma", "γ")
    .replace("\\theta", "θ")
    .replace("\\pi", "π")
    .replace("\\sum", "∑")
    .replace("\\sqrt", "√")
    .replace("\\times", "×")
    .replace("\\div", "÷")
    .replace("\\leq", "≤")
    .replace("\\geq", "≥")
    .replace("\\neq", "≠")
    .replace("\\approx", "≈")
    .replace("\\rightarrow", "→")

package com.example.data.files

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

data class ExtractedFileResult(
  val displayName: String,
  val mimeType: String,
  val fileType: String,
  val sizeBytes: Long,
  val extractedText: String,
  val tablesJson: String,
  val summary: String,
  val categoryLabel: String,
)

class DocumentExtractor(private val context: Context) {

  suspend fun extract(uri: Uri, explicitMime: String? = null): ExtractedFileResult =
    withContext(Dispatchers.IO) {
      val resolver = context.contentResolver
      var displayName = "document"
      var sizeBytes = 0L
      resolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
        if (cursor.moveToFirst()) {
          if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
          if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
        }
      }

      val mimeType = explicitMime ?: resolver.getType(uri) ?: "application/octet-stream"
      val ext = displayName.substringAfterLast('.', "").lowercase()
      val fileType =
        when {
          ext == "pdf" || mimeType.contains("pdf") -> "PDF"
          ext == "docx" || mimeType.contains("wordprocessingml") -> "DOCX"
          ext == "xlsx" || mimeType.contains("spreadsheetml") -> "XLSX"
          ext == "csv" || mimeType.contains("csv") -> "CSV"
          mimeType.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "webp") -> "IMAGE"
          mimeType.startsWith("audio/") || ext in setOf("mp3", "wav", "m4a", "ogg") -> "AUDIO"
          else -> "TXT"
        }

      val (text, tablesJson) =
        when (fileType) {
          "PDF" -> extractPdf(uri) to "[]"
          "DOCX" -> extractDocx(uri) to "[]"
          "XLSX" -> extractXlsx(uri)
          "CSV" -> extractCsv(uri)
          "IMAGE" -> extractImageMetadata(uri, displayName, mimeType, sizeBytes) to "[]"
          "AUDIO" -> extractAudioMetadata(uri, displayName, mimeType, sizeBytes) to "[]"
          else -> extractPlainText(uri) to "[]"
        }

      val cleanText = text.trim().ifBlank { "[Empty or binary content: $displayName]" }
      val summary = buildExtractiveSummary(cleanText, displayName)
      val category = classifyDocument(displayName, cleanText, fileType)

      ExtractedFileResult(
        displayName = displayName,
        mimeType = mimeType,
        fileType = fileType,
        sizeBytes = sizeBytes,
        extractedText = cleanText.take(60_000),
        tablesJson = tablesJson,
        summary = summary,
        categoryLabel = category,
      )
    }

  private fun extractPdf(uri: Uri): String {
    return try {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        PDDocument.load(stream).use { doc ->
          val stripper = PDFTextStripper().apply {
            startPage = 1
            endPage = minOf(doc.numberOfPages, 40)
          }
          stripper.getText(doc)
        }
      } ?: ""
    } catch (e: Exception) {
      "PDF extraction error: ${e.localizedMessage}"
    }
  }

  private fun extractPlainText(uri: Uri): String {
    return try {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
      } ?: ""
    } catch (e: Exception) {
      "Text extraction error: ${e.localizedMessage}"
    }
  }

  private fun extractCsv(uri: Uri): Pair<String, String> {
    val raw = extractPlainText(uri)
    val rows = raw.lines().filter { it.isNotBlank() }.take(200)
    val tableArr = JSONArray()
    val textBuilder = StringBuilder()
    rows.forEach { line ->
      val cells = parseCsvLine(line)
      tableArr.put(JSONArray(cells))
      textBuilder.append(cells.joinToString(" | ")).append('\n')
    }
    return textBuilder.toString() to tableArr.toString()
  }

  private fun parseCsvLine(line: String): List<String> {
    val result = mutableListOf<String>()
    val current = StringBuilder()
    var inQuotes = false
    for (ch in line) {
      when {
        ch == '"' -> inQuotes = !inQuotes
        ch == ',' && !inQuotes -> {
          result.add(current.toString().trim())
          current.clear()
        }
        else -> current.append(ch)
      }
    }
    result.add(current.toString().trim())
    return result
  }

  private fun extractDocx(uri: Uri): String {
    return try {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        ZipInputStream(stream).use { zip ->
          var entry = zip.nextEntry
          while (entry != null) {
            if (entry.name == "word/document.xml") {
              val xml = zip.readBytes().toString(Charsets.UTF_8)
              return@use parseWordXml(xml)
            }
            entry = zip.nextEntry
          }
          ""
        }
      } ?: ""
    } catch (e: Exception) {
      "DOCX extraction error: ${e.localizedMessage}"
    }
  }

  private fun parseWordXml(xml: String): String {
    val parser = XmlPullParserFactory.newInstance().newPullParser()
    parser.setInput(xml.reader())
    val sb = StringBuilder()
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      if (event == XmlPullParser.START_TAG && parser.name?.endsWith("t") == true) {
        sb.append(parser.nextText())
      } else if (event == XmlPullParser.END_TAG && parser.name?.endsWith("p") == true) {
        sb.append('\n')
      }
      event = parser.next()
    }
    return sb.toString()
  }

  private fun extractXlsx(uri: Uri): Pair<String, String> {
    return try {
      val sharedStrings = mutableListOf<String>()
      var sheetXml: String? = null
      context.contentResolver.openInputStream(uri)?.use { stream ->
        ZipInputStream(stream).use { zip ->
          var entry = zip.nextEntry
          while (entry != null) {
            when {
              entry.name == "xl/sharedStrings.xml" -> {
                sharedStrings.addAll(parseSharedStrings(zip.readBytes().toString(Charsets.UTF_8)))
              }
              entry.name.startsWith("xl/worksheets/sheet") && sheetXml == null -> {
                sheetXml = zip.readBytes().toString(Charsets.UTF_8)
              }
            }
            entry = zip.nextEntry
          }
        }
      }
      val rows = parseXlsxSheet(sheetXml.orEmpty(), sharedStrings)
      val tableArr = JSONArray()
      val sb = StringBuilder()
      rows.take(200).forEach { row ->
        tableArr.put(JSONArray(row))
        sb.append(row.joinToString(" | ")).append('\n')
      }
      sb.toString() to tableArr.toString()
    } catch (e: Exception) {
      "XLSX extraction error: ${e.localizedMessage}" to "[]"
    }
  }

  private fun parseSharedStrings(xml: String): List<String> {
    val list = mutableListOf<String>()
    val parser = XmlPullParserFactory.newInstance().newPullParser()
    parser.setInput(xml.reader())
    var event = parser.eventType
    val current = StringBuilder()
    var insideSi = false
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          if (parser.name == "si") {
            insideSi = true
            current.clear()
          } else if (insideSi && parser.name == "t") {
            current.append(parser.nextText())
          }
        }
        XmlPullParser.END_TAG -> {
          if (parser.name == "si") {
            list.add(current.toString())
            insideSi = false
          }
        }
      }
      event = parser.next()
    }
    return list
  }

  private fun parseXlsxSheet(xml: String, sharedStrings: List<String>): List<List<String>> {
    if (xml.isBlank()) return emptyList()
    val rows = mutableListOf<List<String>>()
    var currentRow = mutableListOf<String>()
    var cellType = ""
    val parser = XmlPullParserFactory.newInstance().newPullParser()
    parser.setInput(xml.reader())
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "row" -> currentRow = mutableListOf()
            "c" -> cellType = parser.getAttributeValue(null, "t").orEmpty()
            "v" -> {
              val raw = parser.nextText()
              val resolved =
                if (cellType == "s") {
                  sharedStrings.getOrNull(raw.toIntOrNull() ?: -1) ?: raw
                } else {
                  raw
                }
              currentRow.add(resolved)
            }
            "t" -> currentRow.add(parser.nextText())
          }
        }
        XmlPullParser.END_TAG -> {
          if (parser.name == "row" && currentRow.isNotEmpty()) {
            rows.add(currentRow)
          }
        }
      }
      event = parser.next()
    }
    return rows
  }

  private fun extractImageMetadata(
    uri: Uri,
    name: String,
    mime: String,
    sizeBytes: Long,
  ): String {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    try {
      context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    } catch (_: Exception) {}
    return "Image File: $name\nMIME: $mime\nDimensions: ${opts.outWidth}x${opts.outHeight}px\nSize: ${sizeBytes / 1024} KB"
  }

  private fun extractAudioMetadata(
    uri: Uri,
    name: String,
    mime: String,
    sizeBytes: Long,
  ): String {
    val retriever = MediaMetadataRetriever()
    val durationSec =
      try {
        retriever.setDataSource(context, uri)
        (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000
      } catch (_: Exception) {
        0L
      } finally {
        try {
          retriever.release()
        } catch (_: Exception) {}
      }
    return "Audio File: $name\nMIME: $mime\nDuration: ${durationSec}s\nSize: ${sizeBytes / 1024} KB"
  }

  fun buildExtractiveSummary(text: String, title: String): String {
    val sentences =
      text
        .replace('\n', ' ')
        .split(Regex("(?<=[.!؟\\?])\\s+"))
        .map { it.trim() }
        .filter { it.length > 15 }
    if (sentences.isEmpty()) return text.take(260)
    return "$title:\n" + sentences.take(3).joinToString(" ")
  }

  fun generateQaPairs(text: String): List<Pair<String, String>> {
    val lines =
      text.lines().map { it.trim() }.filter { it.length > 20 }.take(5)
    return lines.mapIndexed { idx, line ->
      "Q${idx + 1}: ما الفكرة الرئيسية في المقطع ${idx + 1}؟" to line.take(180)
    }
  }

  private fun classifyDocument(name: String, text: String, fileType: String): String {
    val lower = "$name $text".lowercase()
    return when {
      fileType == "IMAGE" -> "Media / Image"
      fileType == "AUDIO" -> "Audio Recording"
      lower.contains("invoice") || lower.contains("فاتورة") || lower.contains("eur") -> "Finance"
      lower.contains("class ") || lower.contains("fun ") || lower.contains("import ") -> "Code"
      fileType == "CSV" || fileType == "XLSX" -> "Spreadsheet"
      else -> "Document"
    }
  }
}

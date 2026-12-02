package com.example.data.life

import com.example.core.model.LifeItemType
import com.example.data.local.LifeItemEntity
import java.util.Calendar
import java.util.UUID

sealed interface ParsedNovaCommand {
  data class CreateLifeItem(val item: LifeItemEntity, val replyAr: String, val replyEn: String) :
    ParsedNovaCommand

  data class QueryExpensesMonth(val replyAr: String, val replyEn: String) : ParsedNovaCommand

  data class QueryPendingTasks(val replyAr: String, val replyEn: String) : ParsedNovaCommand

  data class SaveMemoryRequest(val content: String) : ParsedNovaCommand

  data class RecallMemoryQuery(val topicQuery: String) : ParsedNovaCommand

  data object NotInternalCommand : ParsedNovaCommand
}

object LifeCommandParser {

  fun parse(
    input: String,
    existingLifeItems: List<LifeItemEntity>,
  ): ParsedNovaCommand {
    val trimmed = input.trim()
    val lower = trimmed.lowercase()

    // 1. Memory recall commands
    if (
      lower.startsWith("ماذا قلت لك عن") ||
        lower.startsWith("اعرض لي كل المعلومات التي حفظتها عن") ||
        lower.startsWith("what did i tell you about") ||
        lower.startsWith("show everything saved about")
    ) {
      val topic =
        trimmed
          .replace(Regex("^(ماذا قلت لك عن|اعرض لي كل المعلومات التي حفظتها عن|what did i tell you about|show everything saved about)", RegexOption.IGNORE_CASE), "")
          .trim()
      return ParsedNovaCommand.RecallMemoryQuery(topic)
    }

    // 2. Explicit save memory commands
    if (
      lower.startsWith("تذكر هذه المعلومة") ||
        lower.startsWith("تذكر أن") ||
        lower.startsWith("remember that") ||
        lower.startsWith("remember this")
    ) {
      val body =
        trimmed
          .replace(Regex("^(تذكر هذه المعلومة[:\\s]*|تذكر أن[:\\s]*|remember that[:\\s]*|remember this[:\\s]*)", RegexOption.IGNORE_CASE), "")
          .trim()
      if (body.isNotBlank()) {
        return ParsedNovaCommand.SaveMemoryRequest(body)
      }
    }

    // 3. Expense query for current month
    if (
      lower.contains("مصاريف هذا الشهر") ||
        lower.contains("مصروفات هذا الشهر") ||
        lower.contains("كم صرفت هذا الشهر") ||
        lower.contains("expenses this month") ||
        lower.contains("this month's expenses") ||
        lower.contains("how much did i spend")
    ) {
      val monthStart = startOfCurrentMonthMillis()
      val monthlyExpenses =
        existingLifeItems.filter {
          it.itemType == LifeItemType.EXPENSE.id && it.createdAt >= monthStart
        }
      if (monthlyExpenses.isEmpty()) {
        return ParsedNovaCommand.QueryExpensesMonth(
          replyAr = "لا توجد مصروفات مسجلة لهذا الشهر حتى الآن.",
          replyEn = "No expenses are recorded for this month yet.",
        )
      }
      val byCurrency =
        monthlyExpenses.groupBy { it.currency }.mapValues { (_, list) ->
          list.sumOf { it.amount ?: 0.0 }
        }
      val summaryStr =
        byCurrency.entries.joinToString(" • ") { (curr, sum) ->
          "${"%.2f".format(sum)} $curr"
        }
      return ParsedNovaCommand.QueryExpensesMonth(
        replyAr = "إجمالي مصاريف هذا الشهر (${monthlyExpenses.size} عمليات): $summaryStr",
        replyEn = "This month's expenses (${monthlyExpenses.size} entries): $summaryStr",
      )
    }

    // 4. Unfinished tasks query
    if (
      lower.contains("المهام التي لم أنجزها") ||
        lower.contains("مهامي المتبقية") ||
        lower.contains("ما هي مهامي") ||
        lower.contains("unfinished tasks") ||
        lower.contains("pending tasks") ||
        lower.contains("what are my tasks")
    ) {
      val pending =
        existingLifeItems.filter {
          (it.itemType == LifeItemType.TASK.id || it.itemType == LifeItemType.REMINDER.id) &&
            it.status == "ACTIVE"
        }
      return if (pending.isEmpty()) {
        ParsedNovaCommand.QueryPendingTasks(
          replyAr = "رائع! لا توجد لديك مهام غير منجزة حالياً.",
          replyEn = "Great! You have no unfinished tasks right now.",
        )
      } else {
        val listAr = pending.take(8).joinToString("\n") { "• ${it.title}" }
        ParsedNovaCommand.QueryPendingTasks(
          replyAr = "لديك ${pending.size} مهام غير منجزة:\n$listAr",
          replyEn = "You have ${pending.size} pending tasks:\n$listAr",
        )
      }
    }

    // 5. Log expense command ("سجل أنني أنفقت 20 يورو" / "Spent 20 EUR")
    val expenseRegex =
      Regex("(?:أنفقت|صرفت|مصروف|spent|paid)\\s+(\\d+(?:[.,]\\d+)?)\\s*([\\p{L}$€£]+)?", RegexOption.IGNORE_CASE)
    expenseRegex.find(trimmed)?.let { match ->
      val amount = match.groupValues[1].replace(',', '.').toDoubleOrNull()
      if (amount != null) {
        val rawCurrency = match.groupValues[2].trim()
        val currency =
          when {
            rawCurrency.contains("يورو") || rawCurrency.equals("eur", true) || rawCurrency == "€" -> "EUR"
            rawCurrency.contains("دولار") || rawCurrency.equals("usd", true) || rawCurrency == "$" -> "USD"
            rawCurrency.contains("ريال") || rawCurrency.equals("sar", true) -> "SAR"
            rawCurrency.isNotBlank() -> rawCurrency.uppercase().take(8)
            else -> "EUR"
          }
        val item =
          LifeItemEntity(
            id = UUID.randomUUID().toString(),
            itemType = LifeItemType.EXPENSE.id,
            title = trimmed,
            category = "Personal",
            amount = amount,
            currency = currency,
          )
        return ParsedNovaCommand.CreateLifeItem(
          item = item,
          replyAr = "تم تسجيل مصروف بقيمة ${"%.2f".format(amount)} $currency في قاعدة البيانات المحلية.",
          replyEn = "Logged expense of ${"%.2f".format(amount)} $currency in local database.",
        )
      }
    }

    // 6. Reminder command ("ذكرني غداً الساعة التاسعة" / "Remind me tomorrow at 9")
    if (lower.startsWith("ذكرني") || lower.startsWith("remind me")) {
      val cal = Calendar.getInstance()
      if (lower.contains("غد") || lower.contains("tomorrow")) {
        cal.add(Calendar.DAY_OF_YEAR, 1)
      }
      val hour =
        when {
          lower.contains("التاسعة") || Regex("\\b9\\b").containsMatchIn(lower) -> 9
          lower.contains("العاشرة") || Regex("\\b10\\b").containsMatchIn(lower) -> 10
          lower.contains("الثامنة") || Regex("\\b8\\b").containsMatchIn(lower) -> 8
          else -> cal.get(Calendar.HOUR_OF_DAY) + 1
        }
      cal.set(Calendar.HOUR_OF_DAY, hour)
      cal.set(Calendar.MINUTE, 0)
      cal.set(Calendar.SECOND, 0)

      val cleanTitle =
        trimmed
          .replace(Regex("^(ذكرني|remind me)\\s*", RegexOption.IGNORE_CASE), "")
          .ifBlank { trimmed }
      val item =
        LifeItemEntity(
          id = UUID.randomUUID().toString(),
          itemType = LifeItemType.REMINDER.id,
          title = cleanTitle,
          category = "Reminder",
          dueAtMillis = cal.timeInMillis,
        )
      return ParsedNovaCommand.CreateLifeItem(
        item = item,
        replyAr = "تم حفظ التذكير: «$cleanTitle».",
        replyEn = "Saved reminder: \"$cleanTitle\".",
      )
    }

    return ParsedNovaCommand.NotInternalCommand
  }

  private fun startOfCurrentMonthMillis(): Long {
    return Calendar.getInstance().apply {
      set(Calendar.DAY_OF_MONTH, 1)
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
  }
}

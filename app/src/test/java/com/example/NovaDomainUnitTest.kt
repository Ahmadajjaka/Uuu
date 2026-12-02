package com.example

import com.example.core.model.LifeItemType
import com.example.core.model.NovaAdminConstants
import com.example.core.model.NovaThemeStyle
import com.example.data.life.LifeCommandParser
import com.example.data.life.ParsedNovaCommand
import com.example.data.local.LifeItemEntity
import com.example.data.sync.NovaSyncRepository
import com.example.data.sync.UserAccountDoc
import com.example.domain.agents.AgentCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaDomainUnitTest {

  @Test
  fun parser_parsesArabicExpenseCommand_andSumsMonthlyExpenses() {
    val parsed = LifeCommandParser.parse("سجل أنني أنفقت 20 يورو", emptyList())
    assertTrue(parsed is ParsedNovaCommand.CreateLifeItem)
    val created = (parsed as ParsedNovaCommand.CreateLifeItem).item
    assertEquals(LifeItemType.EXPENSE.id, created.itemType)
    assertEquals(20.0, created.amount ?: 0.0, 0.01)
    assertEquals("EUR", created.currency)

    val monthQuery = LifeCommandParser.parse("كم صرفت هذا الشهر؟", listOf(created))
    assertTrue(monthQuery is ParsedNovaCommand.QueryExpensesMonth)
    val q = monthQuery as ParsedNovaCommand.QueryExpensesMonth
    assertTrue(q.replyAr.contains("20.00 EUR"))
  }

  @Test
  fun parser_parsesReminderAndMemoryCommandsInArabicAndEnglish() {
    val reminder = LifeCommandParser.parse("ذكرني غداً الساعة التاسعة اجتماع المشروع", emptyList())
    assertTrue(reminder is ParsedNovaCommand.CreateLifeItem)
    assertEquals(LifeItemType.REMINDER.id, (reminder as ParsedNovaCommand.CreateLifeItem).item.itemType)

    val saveMem = LifeCommandParser.parse("Remember that my API deadline is Friday", emptyList())
    assertTrue(saveMem is ParsedNovaCommand.SaveMemoryRequest)
    assertEquals("my API deadline is Friday", (saveMem as ParsedNovaCommand.SaveMemoryRequest).content)

    val recall = LifeCommandParser.parse("ماذا قلت لك عن المشروع؟", emptyList())
    assertTrue(recall is ParsedNovaCommand.RecallMemoryQuery)
  }

  @Test
  fun agentCatalog_containsAllSevenAgents_andMarksWriteStepsForApproval() {
    assertEquals(7, AgentCatalog.agents.size)
    val steps = AgentCatalog.buildWorkflowForGoal("Build weekly task plan from PDF", hasSelectedFile = true)
    assertTrue(steps.any { it.toolName == "file_extract" && !it.requiresApproval })
    assertTrue(steps.any { it.toolName == "life_write" && it.requiresApproval })
    assertTrue(steps.any { it.toolName == "memory_write" && it.requiresApproval })
  }

  @Test
  fun parser_queriesPendingTasksCorrectly() {
    val items =
      listOf(
        LifeItemEntity(id = "1", itemType = LifeItemType.TASK.id, title = "Write report", status = "ACTIVE"),
        LifeItemEntity(id = "2", itemType = LifeItemType.TASK.id, title = "Old task", status = "COMPLETED"),
      )
    val res = LifeCommandParser.parse("ما هي المهام التي لم أنجزها؟", items)
    assertTrue(res is ParsedNovaCommand.QueryPendingTasks)
    val tasks = res as ParsedNovaCommand.QueryPendingTasks
    assertTrue(tasks.replyAr.contains("Write report"))
  }

  @Test
  fun userAccountDoc_enforcesAdminEmailQuotaAndProRules() {
    val adminDoc =
      UserAccountDoc(
        userId = "a1",
        email = NovaAdminConstants.ADMIN_EMAIL,
        role = "ADMIN",
        status = "APPROVED",
        proActive = true,
      )
    assertTrue(adminDoc.isAdmin)
    assertTrue(adminDoc.isApproved)
    assertTrue(adminDoc.hasQuotaRemaining)

    val spoofedAdmin = adminDoc.copy(email = "attacker@example.com")
    assertFalse(spoofedAdmin.isAdmin)

    val freeApproved =
      UserAccountDoc(
        userId = "u1",
        role = "USER",
        status = "APPROVED",
        proActive = false,
        aiRequestsUsed = 24L,
        aiQuotaLimit = 25L,
      )
    assertTrue(freeApproved.hasQuotaRemaining)
    assertFalse(freeApproved.copy(aiRequestsUsed = 25L).hasQuotaRemaining)
    assertTrue(freeApproved.copy(aiRequestsUsed = 25L, proActive = true).hasQuotaRemaining)
  }

  @Test
  fun codeGeneratorsAndThemeStyles_matchExpectedFormats() {
    val refCode = NovaSyncRepository.generateReferralCode("sample_uid_123")
    assertTrue(refCode.matches(Regex("^[A-Z0-9\\-]{4,24}$")))
    val cardCode = NovaSyncRepository.generateRechargeCardCode()
    assertTrue(cardCode.matches(Regex("^NOVA-[A-Z0-9]{4}-[A-Z0-9]{4}$")))

    assertEquals(4, NovaThemeStyle.entries.size)
    assertEquals(NovaThemeStyle.DAY, NovaThemeStyle.fromId("day"))
    assertEquals(NovaThemeStyle.EMERALD, NovaThemeStyle.fromId("EMERALD"))
    assertEquals(NovaThemeStyle.GOLD, NovaThemeStyle.fromId("GOLD"))
    assertEquals(NovaThemeStyle.NIGHT, NovaThemeStyle.fromId("unknown"))
  }
}

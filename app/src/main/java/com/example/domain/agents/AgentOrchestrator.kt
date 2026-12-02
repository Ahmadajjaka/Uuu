package com.example.domain.agents

import com.example.core.model.AgentDefinition
import com.example.core.model.RouterMode

enum class AgentStepStatus {
  PENDING,
  AWAITING_APPROVAL,
  RUNNING,
  COMPLETED,
  SKIPPED,
}

data class AgentWorkflowStep(
  val index: Int,
  val titleAr: String,
  val titleEn: String,
  val toolName: String,
  val requiresApproval: Boolean,
  val status: AgentStepStatus = AgentStepStatus.PENDING,
  val resultNote: String = "",
)

object AgentCatalog {
  val agents: List<AgentDefinition> =
    listOf(
      AgentDefinition(
        id = "personal_assistant",
        nameAr = "وكيل المساعد الشخصي",
        nameEn = "Personal Assistant Agent",
        descriptionAr = "تنسيق المهام اليومية والتذكيرات والردود السريعة بالصوت والنص.",
        descriptionEn = "Coordinates daily tasks, reminders, and rapid bilingual responses.",
        systemInstruction =
          "You are NOVA's Personal Assistant Agent. Be concise, structured, and action-oriented.",
        defaultEngine = RouterMode.AUTO,
        allowedTools = listOf("life_tasks", "reminders", "memory_read"),
      ),
      AgentDefinition(
        id = "research_agent",
        nameAr = "وكيل البحث والاستكشاف",
        nameEn = "Research Agent",
        descriptionAr = "يبحث ويلخص المواضيع المعقدة ويقارن المصادر بدقة.",
        descriptionEn = "Synthesizes complex topics, web sources, and structured comparisons.",
        systemInstruction =
          "You are NOVA's Research Agent. Provide structured findings, caveats, and clear citations.",
        defaultEngine = RouterMode.CLOUD,
        allowedTools = listOf("web_search", "document_read", "memory_write_approval"),
      ),
      AgentDefinition(
        id = "study_agent",
        nameAr = "وكيل الدراسة والمذاكرة",
        nameEn = "Study Agent",
        descriptionAr = "يحوّل الدروس والملفات إلى أسئلة وأجوبة وبطاقات مراجعة.",
        descriptionEn = "Turns notes and PDFs into Q&A flashcards and study guides.",
        systemInstruction =
          "You are NOVA's Study Agent. Explain clearly, quiz the user, and highlight key concepts.",
        defaultEngine = RouterMode.AUTO,
        allowedTools = listOf("file_extract", "qa_generator", "notes_save_approval"),
      ),
      AgentDefinition(
        id = "coding_agent",
        nameAr = "وكيل البرمجة والهندسة",
        nameEn = "Coding Agent",
        descriptionAr = "كتابة ومراجعة الأكواد واكتشاف الأخطاء وشرح الخوارزميات.",
        descriptionEn = "Writes, reviews, and debugs Kotlin, Python, TS, and C++ code.",
        systemInstruction =
          "You are NOVA's Coding Agent. Output clean, well-typed code blocks without inventing APIs.",
        defaultEngine = RouterMode.AUTO,
        allowedTools = listOf("code_analysis", "local_coder_llm"),
      ),
      AgentDefinition(
        id = "document_agent",
        nameAr = "وكيل تحليل المستندات",
        nameEn = "Document Agent",
        descriptionAr = "يستخرج النصوص والجداول من PDF/DOCX/XLSX ويلخصها ويحفظها بإذنك.",
        descriptionEn = "Extracts PDF/DOCX/XLSX text & tables, summarizes, and saves on approval.",
        systemInstruction =
          "You are NOVA's Document Agent. Extract factual points only from provided file text.",
        defaultEngine = RouterMode.AUTO,
        allowedTools = listOf("file_extract", "table_extract", "memory_write_approval"),
      ),
      AgentDefinition(
        id = "planning_agent",
        nameAr = "وكيل التخطيط والأهداف",
        nameEn = "Planning Agent",
        descriptionAr = "بناء خطط أسبوعية ومشاريع وأهداف وعادات قابلة للقياس.",
        descriptionEn = "Breaks goals into scheduled milestones, habits, and actionable tasks.",
        systemInstruction =
          "You are NOVA's Planning Agent. Build realistic timelines and concrete task checklists.",
        defaultEngine = RouterMode.AUTO,
        allowedTools = listOf("life_goals", "life_tasks", "calendar_events"),
      ),
      AgentDefinition(
        id = "memory_agent",
        nameAr = "وكيل الذاكرة الذكية",
        nameEn = "Memory Agent",
        descriptionAr = "ينظم المعرفة الشخصية ويربط المشاريع والأشخاص والأفكار بإذن المستخدم.",
        descriptionEn = "Organizes personal knowledge across projects, people, and ideas with consent.",
        systemInstruction =
          "You are NOVA's Memory Agent. Never fabricate memories; always cite stored sources.",
        defaultEngine = RouterMode.LOCAL,
        allowedTools = listOf("memory_search", "memory_write_approval"),
      ),
    )

  fun buildWorkflowForGoal(goal: String, hasSelectedFile: Boolean): List<AgentWorkflowStep> {
    val steps = mutableListOf<AgentWorkflowStep>()
    var idx = 1
    if (hasSelectedFile) {
      steps.add(
        AgentWorkflowStep(
          index = idx++,
          titleAr = "استخراج وتحليل محتوى الملف محلياً",
          titleEn = "Extract & inspect file content locally",
          toolName = "file_extract",
          requiresApproval = false,
        )
      )
    }
    steps.add(
      AgentWorkflowStep(
        index = idx++,
        titleAr = "استخلاص أهم النقاط وإنشاء الملخص",
        titleEn = "Synthesize key points & structured summary",
        toolName = "ai_reasoning",
        requiresApproval = false,
      )
    )
    if (goal.contains("مهمة") || goal.contains("خطة") || goal.lowercase().contains("task") || goal.lowercase().contains("plan")) {
      steps.add(
        AgentWorkflowStep(
          index = idx++,
          titleAr = "إضافة مهام مقترحة إلى إدارة الحياة",
          titleEn = "Create action tasks in Life Management",
          toolName = "life_write",
          requiresApproval = true,
        )
      )
    }
    steps.add(
      AgentWorkflowStep(
        index = idx,
        titleAr = "حفظ النتيجة النهائية في الذاكرة الذكية",
        titleEn = "Save final summary to Smart Memory",
        toolName = "memory_write",
        requiresApproval = true,
      )
    )
    return steps
  }
}

package com.example.core.model

object NovaAdminConstants {
  const val ADMIN_EMAIL = "ghifaramamo@gmail.com"
  const val DEFAULT_FREE_AI_QUOTA = 25L
  const val WELCOME_BONUS_POINTS = 50L
  const val REFERRAL_BONUS_POINTS = 50L
  const val REFERRAL_MIN_COUNT_FOR_BONUS = 2L
}

enum class NovaThemeStyle(val id: String, val labelAr: String, val labelEn: String) {
  NIGHT("NIGHT", "ليلي 3D", "Night Cyber 3D"),
  DAY("DAY", "نهاري 3D", "Day Luminous 3D"),
  EMERALD("EMERALD", "زمردي 3D", "Emerald Matrix 3D"),
  GOLD("GOLD", "ذهبي 3D", "Solar Gold 3D");

  companion object {
    fun fromId(id: String?): NovaThemeStyle =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NIGHT
  }
}

enum class RouterMode(val id: String) {
  AUTO("AUTO"),
  CLOUD("CLOUD"),
  LOCAL("LOCAL");

  companion object {
    fun fromId(id: String?): RouterMode =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
  }
}

enum class OrbVisualState {
  IDLE,
  LISTENING,
  THINKING,
  SPEAKING,
  ERROR,
}

enum class EngineType(val labelAr: String, val labelEn: String) {
  CLOUD_NUMES("Numes DeepSeek", "Numes DeepSeek"),
  LOCAL_LLM("محرك محلي GGUF", "Local GGUF Engine"),
  LOCAL_TOOL("أداة NOVA الداخلية", "NOVA Internal Tool"),
  LOCAL_MEMORY("الذاكرة الذكية", "Smart Memory"),
  WEB_SEARCH("بحث الويب الآمن", "Secure Web Search"),
}

enum class MemoryCategory(val id: String, val labelAr: String, val labelEn: String) {
  PERSONAL("PERSONAL", "شخصي", "Personal"),
  NOTE("NOTE", "ملاحظة", "Note"),
  IDEA("IDEA", "فكرة", "Idea"),
  EVENT("EVENT", "حدث", "Event"),
  PERSON("PERSON", "أشخاص", "People"),
  PROJECT("PROJECT", "مشروع", "Project"),
  GOAL("GOAL", "هدف", "Goal"),
  FILE_EXTRACT("FILE_EXTRACT", "من ملف", "From File"),
  CHAT_EXTRACT("CHAT_EXTRACT", "من محادثة", "From Chat");

  companion object {
    fun fromId(id: String?): MemoryCategory =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NOTE
  }
}

enum class LifeItemType(val id: String, val labelAr: String, val labelEn: String) {
  TASK("TASK", "مهمة", "Task"),
  REMINDER("REMINDER", "تذكير", "Reminder"),
  EVENT("EVENT", "تقويم", "Calendar"),
  GOAL("GOAL", "هدف", "Goal"),
  HABIT("HABIT", "عادة", "Habit"),
  NOTE("NOTE", "ملاحظة", "Note"),
  EXPENSE("EXPENSE", "مصروف", "Expense");

  companion object {
    fun fromId(id: String?): LifeItemType =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: TASK
  }
}

enum class LocalModelCategory(val code: String, val labelAr: String, val labelEn: String) {
  GENERAL_CHAT("A", "محادثة عامة", "General Chat"),
  REASONING("B", "استنتاج وتحليل", "Reasoning"),
  CODING("C", "برمجة", "Coding"),
  ARABIC("D", "اللغة العربية", "Arabic Language"),
  VISION("E", "رؤية / متعدد الوسائط", "Vision / Multimodal"),
  EMBEDDING("F", "تضمين دلالي", "Embeddings");

  companion object {
    fun fromCode(code: String?): LocalModelCategory =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: GENERAL_CHAT
  }
}

enum class LocalModelStatus {
  NOT_INSTALLED,
  DOWNLOADING,
  INSTALLED,
  LOADING,
  LOADED,
  ERROR,
}

enum class MemoryConsentPolicy(val id: String) {
  ASK_ALWAYS("ASK_ALWAYS"),
  MANUAL_ONLY("MANUAL_ONLY"),
  AUTO_SAVE_EXPLICIT("AUTO_SAVE_EXPLICIT");

  companion object {
    fun fromId(id: String?): MemoryConsentPolicy =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ASK_ALWAYS
  }
}

data class AgentDefinition(
  val id: String,
  val nameAr: String,
  val nameEn: String,
  val descriptionAr: String,
  val descriptionEn: String,
  val systemInstruction: String,
  val defaultEngine: RouterMode,
  val allowedTools: List<String>,
)

package com.example.data.model

data class MaterialItem(
    val id: Int = 0,
    val authorId: Int = 0,
    val authorName: String = "",
    val schoolClass: String = "",
    val subject: String = "",           // Физика, Алгебра, Геометрия, Статистика
    val workType: String = "",          // Домашнее задание, Классная работа, Самостоятельная работа, Контрольная работа, or custom
    val category: String = "",          // Материал урока, Ответы на задания, Материал и ответы
    val dateFor: String = "",           // DD.MM.YYYY
    val isPremium: Boolean = false,
    val title: String = "",
    val description: String = "",
    val fileName: String? = null,
    val fileType: String? = null,       // image, pdf, text
    val fileDataBase64: String? = null, // Base64 encoded payload for lesson material
    val answerDescription: String = "",
    val answerFileName: String? = null,
    val answerFileType: String? = null, // image, pdf
    val answerFileDataBase64: String? = null,
    val hasLessonBlob: Boolean = false,
    val hasAnswerBlob: Boolean = false,
    val legacyAnswerOnly: Boolean = false,
    val createdAt: String = ""
) {
    val hasLessonMaterial: Boolean
        get() = description.isNotBlank() || !fileName.isNullOrBlank() || hasLessonBlob || !fileDataBase64.isNullOrBlank()

    val hasAnswers: Boolean
        get() = answerDescription.isNotBlank() || !answerFileName.isNullOrBlank() || hasAnswerBlob || !answerFileDataBase64.isNullOrBlank()

    val availabilityLabel: String
        get() = when {
            hasLessonMaterial && hasAnswers -> "Материал и ответы"
            hasAnswers -> "Ответы"
            else -> "Материал"
        }
}

data class MaterialViewAudit(
    val id: Int = 0,
    val userId: Int = 0,
    val userName: String = "",
    val materialId: Int = 0,
    val materialTitle: String = "",
    val subject: String = "",
    val workType: String = "",
    val schoolClass: String = "",
    val viewedAt: String = ""
)

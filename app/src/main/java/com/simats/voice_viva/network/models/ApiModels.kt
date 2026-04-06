package com.simats.voice_viva.network.models

import com.google.gson.annotations.SerializedName

// Subjects
data class Subject(
    val id: String,
    val name: String,
    val code: String,
    val syllabusFile: String?,
    @SerializedName("generation_status") val generationStatus: String?,
    @SerializedName("created_at") val createdAt: String?
)

// Assignments
data class AssignStudentRequest(
    @SerializedName("registration_number") val registrationNumber: String,
    @SerializedName("subject_id") val subjectId: String,
    @SerializedName("password") val password: String
)

data class AssignedSubjectResponse(
    @SerializedName("registration_number") val registrationNumber: String?,
    @SerializedName("subject_id") val subjectId: String?,
    @SerializedName("subject_name") val subjectName: String?
)

data class StudentAssignment(
    val id: Int,
    @SerializedName("registration_number") val registrationNumber: String,
    @SerializedName("subject_name") val subjectName: String,
    @SerializedName("plain_password") val pass: String,
    @SerializedName("assigned_at") val assignedAt: String
)

// Viva Config
data class VivaConfigRequest(
    @SerializedName("subject_id") val subjectId: String,
    @SerializedName("duration_minutes") val durationMinutes: Int,
    @SerializedName("total_marks") val totalMarks: Int,
    @SerializedName("easy_marks") val easyMarks: Int,
    @SerializedName("medium_marks") val mediumMarks: Int,
    @SerializedName("hard_marks") val hardMarks: Int
)

// Viva Session
data class StartVivaRequest(
    @SerializedName("subject_id") val subjectId: String
)

data class VivaSessionResponse(
    @SerializedName("session_id") val sessionId: Int,
    val questions: List<QuestionItem>,
    @SerializedName("total_questions") val totalQuestions: Int,
    @SerializedName("duration_minutes") val durationMinutes: Int
)

data class QuestionItem(
    val id: Int,
    val text: String
)

data class AnswerResponse(
    val status: String
)

data class ReportResponse(
    @SerializedName("id")                   val id: Int,
    @SerializedName("registrationNumber")   val registrationNumber: String,
    @SerializedName("subject")              val subjectName: String,   // backend key: "subject"
    @SerializedName("marks")               val score: Double,          // backend key: "marks"
    @SerializedName("maxMarks")            val maxScore: Double,       // backend key: "maxMarks"
    @SerializedName("totalQuestions")      val totalQuestions: Int,    // backend key: "totalQuestions"
    @SerializedName("percentage")          val percentage: Double,
    @SerializedName("date")                val createdAt: String?      // backend key: "date" (dd-MM-yyyy)
)

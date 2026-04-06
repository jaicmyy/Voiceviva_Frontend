package com.simats.voice_viva.network

import com.simats.voice_viva.network.models.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.*

interface ApiService {
    // Auth
    @POST("api/auth/login")
    fun login(@Body request: LoginRequest): Call<LoginResponse>

    @POST("api/admin/change-password")
    fun changePassword(@Body request: ChangePasswordRequest): Call<MessageResponse>

    // Admin - Subjects
    @GET("api/admin/subjects")
    fun getSubjects(): Call<List<Subject>>

    @Multipart
    @POST("api/admin/subjects")
    fun addSubject(
        @Part("name") name: RequestBody,
        @Part("code") code: RequestBody,
        @Part syllabus: MultipartBody.Part
    ): Call<Subject>

    @Multipart
    @PUT("api/admin/subjects/{id}")
    fun editSubject(
        @Path("id") id: String,
        @Part("name") name: RequestBody,
        @Part("code") code: RequestBody,
        @Part syllabus: MultipartBody.Part? = null
    ): Call<Subject>

    @DELETE("api/admin/subjects/{id}")
    fun deleteSubject(@Path("id") id: String): Call<Void>

    // Admin - Assignments
    @GET("api/admin/student-assignments")
    fun getStudentAssignments(): Call<List<StudentAssignment>>

    @POST("api/admin/student-assignments")
    fun assignStudent(@Body request: AssignStudentRequest): Call<Void>

    // Admin - Viva Config
    @POST("api/admin/viva-config")
    fun saveVivaConfig(@Body request: VivaConfigRequest): Call<Void>

    // Student - Dashboard
    @GET("api/student/assigned-subject")
    fun getAssignedSubject(): Call<AssignedSubjectResponse>

    // Viva Session
    @POST("api/viva/start")
    fun startViva(@Body request: StartVivaRequest): Call<VivaSessionResponse>

    @Multipart
    @POST("api/viva/{session_id}/answer")
    fun submitAnswer(
        @Path("session_id") sessionId: Int,
        @Part("question_id") questionId: RequestBody,
        @Part audio: MultipartBody.Part
    ): Call<AnswerResponse>

    @POST("api/viva/{session_id}/submit")
    fun submitViva(@Path("session_id") sessionId: Int): Call<Void>

    // Reports - Get List (NEW)
    @GET("api/admin/reports")
    fun getReports(): Call<List<ReportResponse>>

    // Reports - Download PDF by Session ID
    @GET("api/viva/{session_id}/report")
    fun downloadReport(@Path("session_id") sessionId: Int): Call<ResponseBody>

    // Reports - Download PDF by Report ID (Alternative)
    @GET("api/admin/reports/{report_id}/download")
    fun downloadReportById(@Path("report_id") reportId: Int): Call<ResponseBody>

    // Reports - Download All Reports as ZIP
    @GET("api/admin/reports/download-all")
    fun downloadAllReports(): Call<ResponseBody>
}

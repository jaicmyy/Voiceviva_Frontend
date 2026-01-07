package com.simats.voice_viva

import android.animation.ValueAnimator
import android.media.MediaRecorder
import android.os.Bundle
import android.os.CountDownTimer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.simats.voice_viva.network.RetrofitClient
import com.simats.voice_viva.network.models.AssignedSubjectResponse
import com.simats.voice_viva.network.models.QuestionItem
import com.simats.voice_viva.network.models.StartVivaRequest
import com.simats.voice_viva.network.models.VivaSessionResponse
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.File
import java.util.Locale

class VivaQuestionsActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var tvTimer: TextView
    private lateinit var tvQuestion: TextView
    private lateinit var tvQuestionNum: TextView
    private lateinit var tvSubject: TextView
    private lateinit var tvQuestionsLeft: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var ttsContainer: LinearLayout
    private lateinit var sttContainer: LinearLayout
    
    private val ttsAnimators = mutableListOf<ValueAnimator>()
    private val sttAnimators = mutableListOf<ValueAnimator>()
    private var countDownTimer: CountDownTimer? = null
    
    private var tts: TextToSpeech? = null
    private var isTtsInitialized = false

    private var questions = mutableListOf<QuestionItem>()
    private var currentQuestionIndex = 0
    private var sessionId: Int = -1

    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null
    private var isRecording = false

    private val BASE_BAR_HEIGHT = 30

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_viva_questions)

        // Initialize Views
        tvTimer = findViewById(R.id.tv_timer)
        tvQuestion = findViewById(R.id.tv_question_text)
        tvQuestionNum = findViewById(R.id.tv_question_number)
        tvSubject = findViewById(R.id.tv_exam_subject)
        tvQuestionsLeft = findViewById(R.id.tv_questions_left)
        progressBar = findViewById(R.id.progress_exam)
        ttsContainer = findViewById(R.id.layout_tts_visualizer)
        sttContainer = findViewById(R.id.layout_stt_visualizer)

        // Initialize TTS
        tts = TextToSpeech(this, this)

        // Setup Waveform Visualizers
        setupVisualizer(ttsContainer, ttsAnimators)
        setupVisualizer(sttContainer, sttAnimators)

        findViewById<Button>(R.id.btn_next_question).setOnClickListener {
            if (isRecording) {
                stopRecordingAndSubmit()
            } else {
                nextQuestion()
            }
        }

        findViewById<TextView>(R.id.btn_previous).setOnClickListener {
            finish()
        }

        // 1. Fetch data from backend
        fetchVivaContent()
    }

    private fun fetchVivaContent() {
        // Fetch assigned subject first
        RetrofitClient.apiService.getAssignedSubject().enqueue(object : Callback<AssignedSubjectResponse> {
            override fun onResponse(call: Call<AssignedSubjectResponse>, response: Response<AssignedSubjectResponse>) {
                if (response.isSuccessful && response.body() != null) {
                    val data = response.body()!!
                    tvSubject.text = data.subjectName
                    
                    // 2. Start Viva Session
                    startSession(data.subjectId)
                } else {
                    Toast.makeText(this@VivaQuestionsActivity, "Failed to load subject", Toast.LENGTH_SHORT).show()
                }
            }
            override fun onFailure(call: Call<AssignedSubjectResponse>, t: Throwable) {
                Toast.makeText(this@VivaQuestionsActivity, "Connection Error", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun startSession(subjectId: Int) {
        RetrofitClient.apiService.startViva(StartVivaRequest(subjectId)).enqueue(object : Callback<VivaSessionResponse> {
            override fun onResponse(call: Call<VivaSessionResponse>, response: Response<VivaSessionResponse>) {
                if (response.isSuccessful && response.body() != null) {
                    val data = response.body()!!
                    sessionId = data.sessionId
                    questions.clear()
                    questions.addAll(data.questions)
                    
                    // Initialize UI with session data
                    progressBar.max = data.totalQuestions
                    startTimer(data.durationMinutes * 60 * 1000L)
                    displayQuestion()
                }
            }
            override fun onFailure(call: Call<VivaSessionResponse>, t: Throwable) {}
        })
    }

    private fun displayQuestion() {
        if (currentQuestionIndex < questions.size) {
            val q = questions[currentQuestionIndex]
            tvQuestionNum.text = "Question ${currentQuestionIndex + 1}"
            tvQuestion.text = q.text
            tvQuestionsLeft.text = "${questions.size - currentQuestionIndex} Questions Left"
            progressBar.progress = currentQuestionIndex + 1
            
            // Trigger TTS for the current question
            speakQuestion(q.text)
        } else {
            Toast.makeText(this, "Viva Complete!", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun nextQuestion() {
        currentQuestionIndex++
        displayQuestion()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    runOnUiThread { 
                        stopAnimations(sttAnimators, sttContainer)
                        startAnimations(ttsAnimators) // Blue Bars Start
                    }
                }

                override fun onDone(utteranceId: String?) {
                    runOnUiThread {
                        stopAnimations(ttsAnimators, ttsContainer) // Blue Bars Stop
                        startRecording() // Automatically start recording
                    }
                }

                override fun onError(utteranceId: String?) {
                    runOnUiThread { stopAnimations(ttsAnimators, ttsContainer) }
                }
            })
            isTtsInitialized = true
        }
    }

    private fun speakQuestion(text: String) {
        if (isTtsInitialized) {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "QuestionID")
        }
    }

    private fun startRecording() {
        if (isRecording) return
        try {
            audioFile = File(externalCacheDir, "ans_${System.currentTimeMillis()}.3gp")
            mediaRecorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
                setOutputFile(audioFile?.absolutePath)
                prepare()
                start()
            }
            isRecording = true
            runOnUiThread { startAnimations(sttAnimators) } // Green Bars Start
        } catch (e: Exception) {
            Log.e("Viva", "Recording failed: ${e.message}")
        }
    }

    private fun stopRecordingAndSubmit() {
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
            mediaRecorder = null
            isRecording = false
            stopAnimations(sttAnimators, sttContainer)
            
            uploadAnswer()
        } catch (e: Exception) {
            nextQuestion()
        }
    }

    private fun uploadAnswer() {
        val file = audioFile ?: return
        val qId = questions[currentQuestionIndex].id.toString().toRequestBody("text/plain".toMediaTypeOrNull())
        val body = file.asRequestBody("audio/3gp".toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("audio", file.name, body)

        RetrofitClient.apiService.submitAnswer(sessionId, qId, part).enqueue(object : Callback<com.simats.voice_viva.network.models.AnswerResponse> {
            override fun onResponse(call: Call<com.simats.voice_viva.network.models.AnswerResponse>, response: Response<com.simats.voice_viva.network.models.AnswerResponse>) {
                nextQuestion()
            }
            override fun onFailure(call: Call<com.simats.voice_viva.network.models.AnswerResponse>, t: Throwable) {
                nextQuestion()
            }
        })
    }

    private fun setupVisualizer(container: LinearLayout, animators: MutableList<ValueAnimator>) {
        val barCount = 15
        val barWidth = 10
        val margin = 4
        for (i in 0 until barCount) {
            val bar = View(this)
            bar.layoutParams = LinearLayout.LayoutParams(barWidth, BASE_BAR_HEIGHT).apply { setMargins(margin, 0, margin, 0) }
            bar.background = getDrawable(R.drawable.mic_bg)
            bar.backgroundTintList = android.content.res.ColorStateList.valueOf(
                if (container.id == R.id.layout_tts_visualizer) 0xFF2962FF.toInt() else 0xFF1DB99F.toInt()
            )
            container.addView(bar)

            val animator = ValueAnimator.ofInt(BASE_BAR_HEIGHT, BASE_BAR_HEIGHT * 3).apply {
                duration = (400..700).random().toLong()
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { bar.layoutParams.height = it.animatedValue as Int; bar.requestLayout() }
                startDelay = (0..200).random().toLong()
            }
            animators.add(animator)
        }
    }

    private fun startAnimations(animators: List<ValueAnimator>) {
        animators.forEach { if (!it.isRunning) it.start() }
    }

    private fun stopAnimations(animators: List<ValueAnimator>, container: LinearLayout) {
        animators.forEach { it.cancel() }
        for (i in 0 until container.childCount) {
            val bar = container.getChildAt(i)
            bar.layoutParams.height = BASE_BAR_HEIGHT
            bar.requestLayout()
        }
    }

    private fun startTimer(millis: Long) {
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(millis, 1000) {
            override fun onTick(m: Long) {
                val mins = (m / 1000) / 60
                val secs = (m / 1000) % 60
                tvTimer.text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
            }
            override fun onFinish() { tvTimer.text = "00:00" }
        }.start()
    }

    override fun onDestroy() {
        tts?.stop(); tts?.shutdown()
        mediaRecorder?.release()
        countDownTimer?.cancel()
        super.onDestroy()
    }
}

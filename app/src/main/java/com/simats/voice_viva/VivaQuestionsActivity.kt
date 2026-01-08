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
    private lateinit var paletteContainer: LinearLayout
    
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
    
    // Question palette tracking
    private val answeredQuestions = mutableSetOf<Int>()
    private val paletteButtons = mutableListOf<TextView>()

    private val BASE_BAR_HEIGHT = 30

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_viva_questions)

        // Check Permissions
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            androidx.core.app.ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.RECORD_AUDIO, android.Manifest.permission.WRITE_EXTERNAL_STORAGE), 101)
        }

        // Initialize Views
        tvTimer = findViewById(R.id.tv_timer)
        tvQuestion = findViewById(R.id.tv_question_text)
        tvQuestionNum = findViewById(R.id.tv_question_number)
        tvSubject = findViewById(R.id.tv_exam_subject)
        tvQuestionsLeft = findViewById(R.id.tv_questions_left)
        progressBar = findViewById(R.id.progress_exam)
        ttsContainer = findViewById(R.id.layout_tts_visualizer)
        sttContainer = findViewById(R.id.layout_stt_visualizer)
        paletteContainer = findViewById(R.id.layout_question_palette)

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

        // Use data passed from previous activities
        val subId = intent.getIntExtra("SUBJECT_ID", -1)
        val subName = intent.getStringExtra("SUBJECT_NAME") ?: "Subject"

        if (subId != -1) {
            tvSubject.text = subName
            startSession(subId)
        } else {
            Toast.makeText(this, "Session Error: Subject ID missing", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 101) {
            if (grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                // Permission granted
            } else {
                Toast.makeText(this, "Microphone permission is required for Viva", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    private fun startSession(subjectId: Int) {
        RetrofitClient.getService(this).startViva(StartVivaRequest(subjectId)).enqueue(object : Callback<VivaSessionResponse> {
            override fun onResponse(call: Call<VivaSessionResponse>, response: Response<VivaSessionResponse>) {
                if (response.isSuccessful && response.body() != null) {
                    val data = response.body()!!
                    sessionId = data.sessionId
                    questions.clear()
                    questions.addAll(data.questions)
                    
                    // Initialize UI with session data
                    progressBar.max = data.totalQuestions
                    setupQuestionPalette()
                    startTimer(data.durationMinutes * 60 * 1000L)
                    displayQuestion()
                }
            }
            override fun onFailure(call: Call<VivaSessionResponse>, t: Throwable) {
                Toast.makeText(this@VivaQuestionsActivity, "Failed to start viva: ${t.message}", Toast.LENGTH_SHORT).show()
                finish()
            }
        })
    }

    private fun displayQuestion() {
        if (currentQuestionIndex < questions.size) {
            val q = questions[currentQuestionIndex]
            tvQuestionNum.text = "Question ${currentQuestionIndex + 1}"
            tvQuestion.text = q.text
            tvQuestionsLeft.text = "${questions.size - currentQuestionIndex} Questions Left"
            progressBar.progress = currentQuestionIndex + 1
            
            // Update palette
            updatePaletteColors()
            
            // Only trigger TTS if not already answered (for manual re-recording)
            if (!answeredQuestions.contains(q.id)) {
                speakQuestion(q.text)
            } else {
                // For answered questions, show option to re-record
                Toast.makeText(this, "Tap 'Next Question' to re-record or navigate to another question", Toast.LENGTH_SHORT).show()
            }
        } else {
            completeViva()
        }
    }

    private fun completeViva() {
        Toast.makeText(this, "Completing Viva...", Toast.LENGTH_SHORT).show()
        RetrofitClient.getService(this).submitViva(sessionId).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                Toast.makeText(this@VivaQuestionsActivity, "Viva Complete! Report Generated.", Toast.LENGTH_LONG).show()
                finish()
            }
            override fun onFailure(call: Call<Void>, t: Throwable) {
                Toast.makeText(this@VivaQuestionsActivity, "Finished. Report will be available soon.", Toast.LENGTH_LONG).show()
                finish()
            }
        })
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
        val currentQuestion = questions[currentQuestionIndex]
        val qId = currentQuestion.id.toString().toRequestBody("text/plain".toMediaTypeOrNull())
        val body = file.asRequestBody("audio/3gp".toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("audio", file.name, body)

        RetrofitClient.apiService.submitAnswer(sessionId, qId, part).enqueue(object : Callback<com.simats.voice_viva.network.models.AnswerResponse> {
            override fun onResponse(call: Call<com.simats.voice_viva.network.models.AnswerResponse>, response: Response<com.simats.voice_viva.network.models.AnswerResponse>) {
                // Mark question as answered
                answeredQuestions.add(currentQuestion.id)
                updatePaletteColors()
                Toast.makeText(this@VivaQuestionsActivity, "Answer saved!", Toast.LENGTH_SHORT).show()
                nextQuestion()
            }
            override fun onFailure(call: Call<com.simats.voice_viva.network.models.AnswerResponse>, t: Throwable) {
                Toast.makeText(this@VivaQuestionsActivity, "Failed to save answer: ${t.message}", Toast.LENGTH_SHORT).show()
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

    private fun setupQuestionPalette() {
        paletteContainer.removeAllViews()
        paletteButtons.clear()
        
        questions.forEachIndexed { index, question ->
            val button = TextView(this).apply {
                text = "${index + 1}"
                textSize = 14f
                gravity = android.view.Gravity.CENTER
                setPadding(0, 0, 0, 0)
                
                val size = (40 * resources.displayMetrics.density).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    marginEnd = (8 * resources.displayMetrics.density).toInt()
                }
                
                // Set initial background (not answered)
                setBackgroundResource(R.drawable.mic_bg)
                backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF9E9E9E.toInt())
                setTextColor(0xFFFFFFFF.toInt())
                
                // Click listener for navigation
                setOnClickListener {
                    if (isRecording) {
                        Toast.makeText(this@VivaQuestionsActivity, "Please stop recording first", Toast.LENGTH_SHORT).show()
                    } else {
                        currentQuestionIndex = index
                        displayQuestion()
                    }
                }
            }
            
            paletteButtons.add(button)
            paletteContainer.addView(button)
        }
        
        updatePaletteColors()
    }
    
    private fun updatePaletteColors() {
        paletteButtons.forEachIndexed { index, button ->
            val questionId = questions[index].id
            
            when {
                index == currentQuestionIndex -> {
                    // Current question - Blue
                    button.backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF2962FF.toInt())
                    button.setTextColor(0xFFFFFFFF.toInt())
                }
                answeredQuestions.contains(questionId) -> {
                    // Answered - Green
                    button.backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF1DB99F.toInt())
                    button.setTextColor(0xFFFFFFFF.toInt())
                }
                else -> {
                    // Not answered - Gray
                    button.backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF9E9E9E.toInt())
                    button.setTextColor(0xFFFFFFFF.toInt())
                }
            }
        }
    }

    override fun onDestroy() {
        tts?.stop(); tts?.shutdown()
        mediaRecorder?.release()
        countDownTimer?.cancel()
        super.onDestroy()
    }
}

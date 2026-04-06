package com.simats.voice_viva

import android.animation.ValueAnimator
import android.media.MediaRecorder
import android.os.Bundle
import android.os.CountDownTimer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import android.view.View
import android.widget.ImageView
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
import org.json.JSONObject
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.File
import java.util.Locale

class VivaQuestionsActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var tvTimer: TextView
    private lateinit var tvSubmitEnabled: TextView
    private lateinit var tvQuestionText: TextView
    private lateinit var tvQuestionNum: TextView
    private lateinit var tvSubject: TextView
    private lateinit var tvQuestionProgress: TextView
    private lateinit var tvPercentComplete: TextView
    private lateinit var btnViewAll: Button
    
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
    private val pendingUploads = mutableSetOf<Int>()
    private var recordingStartTime: Long = 0
    
    // Submit Time Logic
    private var isSubmitLocked = true
    private var submitUnlockTimeMillis: Long = 0
    private var isLastQuestion = false
    
    // Question palette tracking
    private val answeredQuestions = mutableSetOf<Int>()
    private val paletteButtons = mutableListOf<TextView>()

    private val BASE_BAR_HEIGHT = 30
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    
    // Silence/Limit Logic
    private var silenceStartTime: Long = 0
    private val SILENCE_THRESHOLD = 500 // mediaRecorder.maxAmplitude (0-32767)
    private val MAX_SILENCE_MS = 10000L
    private val MAX_RECORDING_MS = 15000L
    
    private val silenceMonitor = object : Runnable {
        override fun run() {
            if (isRecording && mediaRecorder != null) {
                val amplitude = try { mediaRecorder?.maxAmplitude ?: 0 } catch(e: Exception) { 0 }
                val currentTime = System.currentTimeMillis()
                
                // 1. SILENCE CHECK
                if (amplitude < SILENCE_THRESHOLD) {
                    if (silenceStartTime == 0L) silenceStartTime = currentTime
                    else if (currentTime - silenceStartTime >= MAX_SILENCE_MS) {
                        Log.d("Viva", "Auto-stopping: Silence detected (10s)")
                        stopRecordingByUser()
                        return
                    }
                } else {
                    silenceStartTime = 0L // Reset on speech
                }
                
                // 2. MAX LIMIT CHECK
                if (currentTime - recordingStartTime >= MAX_RECORDING_MS) {
                    Log.d("Viva", "Auto-stopping: Max limit reached (15s)")
                    stopRecordingByUser()
                    return
                }
                
                handler.postDelayed(this, 300)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_viva_questions)

        // Check Permissions
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            androidx.core.app.ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.RECORD_AUDIO, android.Manifest.permission.WRITE_EXTERNAL_STORAGE), 101)
        }

        // BLOCK BACK NAVIGATION
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Toast.makeText(this@VivaQuestionsActivity, "You cannot exit the viva until completion.", Toast.LENGTH_SHORT).show()
                // Do nothing else, effectively blocking the back action
            }
        })

        // Initialize Views
        tvTimer = findViewById(R.id.tv_timer)
        tvSubmitEnabled = findViewById(R.id.tv_submit_enabled_info)
        tvQuestionText = findViewById(R.id.tv_question_text)
        tvQuestionNum = findViewById(R.id.tv_question_number)
        tvSubject = findViewById(R.id.tv_exam_subject)
        
        // New Progress Views
        tvQuestionProgress = findViewById(R.id.tv_question_progress)
        tvPercentComplete = findViewById(R.id.tv_percent_complete)
        btnViewAll = findViewById(R.id.btn_view_all_questions)
        progressBar = findViewById(R.id.progress_exam_new) // Updated ID
        
        ttsContainer = findViewById(R.id.layout_tts_visualizer)
        sttContainer = findViewById(R.id.layout_stt_visualizer)
        val paletteScrollView = findViewById<android.widget.HorizontalScrollView>(R.id.scroll_question_palette)
        paletteContainer = findViewById(R.id.layout_question_palette)

        // View All Logic
        btnViewAll.setOnClickListener {
             if (paletteScrollView.visibility == View.VISIBLE) {
                 paletteScrollView.visibility = View.GONE
                 btnViewAll.text = "View All Questions"
             } else {
                 paletteScrollView.visibility = View.VISIBLE
                 btnViewAll.text = "Hide Questions"
             }
        }

        // Initialize TTS
        tts = TextToSpeech(this, this)

        // Setup Waveform Visualizers
        setupVisualizer(ttsContainer, ttsAnimators)
        setupVisualizer(sttContainer, sttAnimators)

        val btnReRecord = findViewById<Button>(R.id.btn_re_record)
        val btnStopRecording = findViewById<Button>(R.id.btn_stop_recording)
        val btnNext = findViewById<Button>(R.id.btn_next_question)
        val btnCardStop = findViewById<ImageView>(R.id.btn_card_stop)

        btnCardStop.setOnClickListener {
            stopRecordingByUser()
        }

        btnReRecord.setOnClickListener {
            // Web parity: Read question again before recording
            val q = questions[currentQuestionIndex]
            checkTtsAndSpeak(q.text, 0)
        }

        findViewById<TextView>(R.id.btn_previous).setOnClickListener {
            Log.d("VivaNav", "Previous clicked. Current Index: $currentQuestionIndex")
            if (currentQuestionIndex > 0) {
                 if (isRecording) {
                     // STOP and DISCARD current recording if going back
                     try {
                         mediaRecorder?.stop()
                         mediaRecorder?.release()
                         mediaRecorder = null
                         isRecording = false
                         stopAnimations(sttAnimators, sttContainer)
                     } catch (e: Exception) {
                         Log.e("Viva", "Error stopping on Previous: ${e.message}")
                     }
                 }
                 currentQuestionIndex--
                 displayQuestion()
            } else {
                 Toast.makeText(this, "Start of Viva", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btn_next_question).setOnClickListener {
            // 0. IF READING (TTS Active) -> SKIP / STOP TTS
            if (tts?.isSpeaking == true) {
                tts?.stop()
                runOnUiThread {
                    stopAnimations(ttsAnimators, ttsContainer)
                    if (currentQuestionIndex == questions.size - 1) {
                         showCompletionDialog()
                    } else {
                         nextQuestion()
                    }
                }
                return@setOnClickListener
            }

            // 1. Handle Recording State (Stop if running)
            if (isRecording) {
                stopRecordingByUser()
            }
            
            // 2. Navigation Flow
            // With immediate upload, we don't need to trigger upload here unless it's a fallback.
            // But we do need to check if we can move next.
            if (currentQuestionIndex < questions.size - 1) {
                nextQuestion()
            } else {
                showCompletionDialog()
            }
        }

        // Use data passed from previous activities
        val subId = intent.getStringExtra("SUBJECT_ID")
        val subName = intent.getStringExtra("SUBJECT_NAME") ?: "Subject"

        if (subId != null) {
            tvSubject.text = subName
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

    private fun startSession(subjectId: String) {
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
                    
                    // TIMER SETUP
                    val durationMillis = data.durationMinutes * 60 * 1000L
                    // Web parity: Unlock when 8 minutes remain
                    // If exam is short (< 8m), unlock after 1 minute
                    val lockDurationMinutes = 8
                    submitUnlockTimeMillis = if (data.durationMinutes > lockDurationMinutes) {
                        (data.durationMinutes - lockDurationMinutes) * 60 * 1000L
                    } else {
                        1 * 60 * 1000L // 1 minute fallback for short exams
                    }
                    
                    startTimer(durationMillis)
                    displayQuestion()
                } else {
                    val errorMsg = response.errorBody()?.string() ?: "Unknown error"
                    Toast.makeText(this@VivaQuestionsActivity, "Failed to start: $errorMsg", Toast.LENGTH_LONG).show()
                    finish()
                }
            }
            override fun onFailure(call: Call<VivaSessionResponse>, t: Throwable) {
                Toast.makeText(this@VivaQuestionsActivity, "Network Error: ${t.message}", Toast.LENGTH_SHORT).show()
                finish()
            }
        })
    }

    private fun displayQuestion() {
        if (currentQuestionIndex < questions.size) {
            val q = questions[currentQuestionIndex]
            tvQuestionNum.text = "Question ${currentQuestionIndex + 1}"
            tvQuestionText.text = q.text
            
            // UPDATE NEW PROGRESS UI
            tvQuestionProgress.text = "Question ${currentQuestionIndex + 1} of ${questions.size}"
            
            val percent = ((currentQuestionIndex) * 100) / questions.size
            tvPercentComplete.text = "$percent% Complete"
            
            progressBar.max = questions.size
            progressBar.progress = currentQuestionIndex

            
            // Update palette
            updatePaletteColors()
            
            // Re-record button handling
            // Re-record button handling
            val btnReRecord = findViewById<Button>(R.id.btn_re_record)
            val btnStop = findViewById<Button>(R.id.btn_stop_recording)
            val btnNext = findViewById<Button>(R.id.btn_next_question)
            
            // Default State: Next is visible
            btnNext.visibility = View.VISIBLE
            // Ensure irrelevant buttons are hidden
            btnReRecord.visibility = View.GONE
            btnStop.visibility = View.GONE

            // Only trigger TTS if not already answered
            if (!answeredQuestions.contains(q.id)) {
                // LAST QUESTION LOGIC
                if (currentQuestionIndex == questions.size - 1) {
                    btnNext.text = "Complete Viva"
                } else {
                    btnNext.text = "Next Question"
                }
                
                // Attempt to speak. 
                // RECORDING will be started by onDone() of TTS.
                // If TTS fails to initialize, we fallback.
                // Correctly use the retry logic
                // This ensures we wait for TTS to initialize for the first question
                checkTtsAndSpeak(q.text, 0)
            } else {
                // For answered questions
                if (currentQuestionIndex == questions.size - 1) {
                    btnNext.text = "Complete Viva"
                } else {
                    btnNext.text = "Next Question"
                }
            }
        } else {
            completeViva()
        }
    }

    private var submissionDialog: android.app.AlertDialog? = null
    
    private fun showCompletionDialog() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_submit_viva, null)
        
        val builder = android.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(true)
            
        submissionDialog = builder.create()
        submissionDialog?.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
        
        // Bind Views
        val tvSubmitMsg = dialogView.findViewById<TextView>(R.id.tv_submit_enabled_msg)
        val tvCheckAll = dialogView.findViewById<TextView>(R.id.tv_check_all_answered)
        val btnReview = dialogView.findViewById<Button>(R.id.btn_dialog_review)
        val btnSubmit = dialogView.findViewById<Button>(R.id.btn_dialog_submit)
        val layoutWait = dialogView.findViewById<LinearLayout>(R.id.layout_wait_info)
        
        // Checklist Logic
        val total = questions.size
        val answered = answeredQuestions.size
        
        if (answered == total) {
            tvCheckAll.text = "All questions have been answered"
            tvCheckAll.setTextColor(0xFF43A047.toInt()) // Greenish
        } else {
            tvCheckAll.text = "$answered out of $total questions answered"
            tvCheckAll.setTextColor(0xFFF57C00.toInt()) // Orange
        }

        // Timer/Lock Logic update
        val updateDialogTimer = {
             if (pendingUploads.isNotEmpty()) {
                 btnSubmit.isEnabled = false
                 btnSubmit.backgroundTintList = android.content.res.ColorStateList.valueOf(0xFFB0BEC5.toInt()) // Grey
                 tvSubmitMsg.text = "Please wait, ${pendingUploads.size} answer(s) still saving..."
                 tvSubmitMsg.setTextColor(0xFF3B82F6.toInt()) // Action Blue
                 layoutWait.visibility = View.VISIBLE
             } else if (isSubmitLocked) {
                 btnSubmit.isEnabled = false
                 btnSubmit.backgroundTintList = android.content.res.ColorStateList.valueOf(0xFFB0BEC5.toInt()) // Grey
                 layoutWait.visibility = View.VISIBLE
                 
                 // Calculate time remaining based on locking logic
                 // We need to fetch the remaining time from the main timer.
                 // Since we can't easily access the timer millis, we'll assume the main timer updates a shared variable or we just use the UI text.
                 // A better way is to rely on isSubmitLocked state.
                 // For now, let's just show "Please wait..." or link it to the text view on main screen.
                 // To make it dynamic, we can run a runnable here.
                 
                 val currentText = tvSubmitEnabled.text.toString()
                 tvSubmitMsg.text = "Submit button will be enabled in $currentText"
             } else {
                 btnSubmit.isEnabled = true
                 btnSubmit.backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF3B82F6.toInt()) // Blue
                 layoutWait.visibility = View.GONE
             }
        }
        
        // Initial state
        updateDialogTimer()
        
        // If locked, start a mini-updater for the dialog
        val dialogUpdater = object : Runnable {
            override fun run() {
                if (submissionDialog?.isShowing == true) {
                    val currentText = tvSubmitEnabled.text.toString().replace("Starts in ", "")
                    if (isSubmitLocked) {
                        tvSubmitMsg.text = "Submit button will be enabled in $currentText"
                    } else {
                         // Unlocked while dialog open
                         updateDialogTimer()
                    }
                    handler.postDelayed(this, 1000)
                }
            }
        }
        if (isSubmitLocked) handler.post(dialogUpdater)

        // Periodic Update
        val dialogHandler = android.os.Handler(android.os.Looper.getMainLooper())
        val dialogRunnable = object : Runnable {
            override fun run() {
                if (submissionDialog?.isShowing == true) {
                    runOnUiThread { updateDialogTimer() }
                    dialogHandler.postDelayed(this, 1000)
                }
            }
        }
        dialogHandler.post(dialogRunnable)

        btnReview.setOnClickListener {
            submissionDialog?.dismiss()
        }
        
        btnSubmit.setOnClickListener {
            if (!isSubmitLocked) {
                submissionDialog?.dismiss()
                completeViva()
            }
        }
        
        submissionDialog?.show()
    }

    private fun completeViva() {
        Toast.makeText(this, "Submitting Viva...", Toast.LENGTH_SHORT).show()
        RetrofitClient.getService(this).submitViva(sessionId).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                Toast.makeText(this@VivaQuestionsActivity, "Viva Complete!", Toast.LENGTH_LONG).show()
                // Navigate to Get Started Page (MainActivity)
                // Navigate to Submission/Success Page
                val intent = android.content.Intent(this@VivaQuestionsActivity, VivaSubmissionActivity::class.java)
                intent.flags = android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                startActivity(intent)
                finish()
            }
            override fun onFailure(call: Call<Void>, t: Throwable) {
                Toast.makeText(this@VivaQuestionsActivity, "Finished. Redirecting...", Toast.LENGTH_LONG).show()
                val intent = android.content.Intent(this@VivaQuestionsActivity, VivaSubmissionActivity::class.java)
                intent.flags = android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                startActivity(intent)
                finish()
            }
        })
    }

    private fun nextQuestion() {
        currentQuestionIndex++
        audioFile = null // Prevent stale file usage
        mediaRecorder = null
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

    private fun checkTtsAndSpeak(text: String, attempt: Int) {
        if (isTtsInitialized) {
            speakQuestion(text)
        } else {
            // Show initialization status
            runOnUiThread { findViewById<TextView>(R.id.tv_stt_status).text = "Initializing Voice Engine..." }
            
            if (attempt < 3) { // Reduced from 10 to 3 (1.5 seconds max)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    checkTtsAndSpeak(text, attempt + 1)
                }, 500)
            } else {
                // Give up and record
                Toast.makeText(this, "Voice engine unavailable. Starting manual mode.", Toast.LENGTH_SHORT).show()
                startRecording()
            }
        }
    }

    private fun speakQuestion(text: String) {
        runOnUiThread {
             findViewById<TextView>(R.id.tv_stt_status).text = "Reading Question..."
        }
        
        // Null safety
        if (tts == null) {
            startRecording()
            return
        }

        val result = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "QuestionID")
        if (result == TextToSpeech.ERROR) {
             startRecording()
        }
    }

    private fun startRecording() {
        if (isRecording) return
        
        // Run on background thread to prevent UI freeze during MediaRecorder setup
        Thread {
            try {
                // Prepare file (Use generic extension .m4a for broad support)
                val fileName = "ans_${sessionId}_${questions[currentQuestionIndex].id}_${System.currentTimeMillis()}.m4a"
                audioFile = File(getExternalFilesDir(null), fileName)
                
                // Init Recorder (Switching to AAC/MPEG4 for Xiaomi Compatibility)
                val recorder = MediaRecorder().apply {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioEncodingBitRate(128000) // Standard 128kbps
                    setAudioSamplingRate(44100)     // Standard 44.1kHz
                    setOutputFile(audioFile?.absolutePath)
                    prepare()
                    start()
                }
                
                mediaRecorder = recorder
                isRecording = true
                recordingStartTime = System.currentTimeMillis()
                
                // Update UI on Main Thread
                runOnUiThread { 
                    startAnimations(sttAnimators)
                    findViewById<TextView>(R.id.tv_stt_status).text = "Recording... (Click 'Stop' when done)"
                    sttContainer.visibility = View.VISIBLE
                    
                    findViewById<Button>(R.id.btn_stop_recording).visibility = View.GONE
                    findViewById<Button>(R.id.btn_re_record).visibility = View.GONE
                    findViewById<ImageView>(R.id.btn_card_stop).visibility = View.VISIBLE
                    findViewById<Button>(R.id.btn_next_question).visibility = View.VISIBLE
                    
                    silenceStartTime = 0
                    handler.post(silenceMonitor)
                }
            } catch (e: Exception) {
                Log.e("Viva", "Recording failed: ${e.message}")
                e.printStackTrace()
                runOnUiThread {
                    Toast.makeText(this, "Mic Error: ${e.message}. Try restarting app.", Toast.LENGTH_LONG).show()
                }
                isRecording = false
                mediaRecorder = null
            }
        }.start()
    }

    private fun stopRecordingByUser() {
        if (!isRecording) return
        
        // Run stop on background thread to prevent UI freeze
        Thread {
            try {
                mediaRecorder?.stop()
                mediaRecorder?.release()
                mediaRecorder = null
                isRecording = false
                
                runOnUiThread {
                    stopAnimations(sttAnimators, sttContainer)
                    sttContainer.visibility = View.GONE
                    
                    findViewById<TextView>(R.id.tv_stt_status).text = "Answer recorded"
                    findViewById<ImageView>(R.id.btn_card_stop).visibility = View.GONE
                    findViewById<Button>(R.id.btn_re_record).visibility = View.VISIBLE
                    findViewById<Button>(R.id.btn_next_question).visibility = View.VISIBLE
                    
                    // UPLOAD LOGIC
                    val qIdToUpload = questions[currentQuestionIndex].id
                    answeredQuestions.add(qIdToUpload)
                    updatePaletteColors()
                    
                    audioFile?.let { file ->
                       if (file.exists() && file.length() > 0) {
                           uploadAnswer(qIdToUpload, file, isLast = (currentQuestionIndex == questions.size - 1), autoAdvance = false)
                       }
                    }
                }
            } catch (e: Exception) {
                Log.e("Viva", "Stop Failed: ${e.message}")
                e.printStackTrace()
                isRecording = false
                mediaRecorder = null // Ensure cleanup
                
                runOnUiThread {
                     Toast.makeText(this@VivaQuestionsActivity, "Recording Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }


    private fun uploadAnswer(questionId: Int, file: File, isLast: Boolean = false, autoAdvance: Boolean = true) {
        if (pendingUploads.contains(questionId)) return
        
        pendingUploads.add(questionId)
        

        // Use the most standard Multipart form-data approach
        // Flask's request.form.get("question_id") expects a simple field
        val qIdBody = questionId.toString().toRequestBody("text/plain".toMediaTypeOrNull())
        
        // Final sanity check - only reject completely empty files
        if (!file.exists() || file.length() == 0L) {
             Log.e("Viva", "Upload skipped: Empty file for Q$questionId")
             runOnUiThread { Toast.makeText(this@VivaQuestionsActivity, "Error: Audio file missing for Q$questionId", Toast.LENGTH_SHORT).show() }
             pendingUploads.remove(questionId)
             return
        }
        
        Log.d("Viva", "Background Uploading: Q$questionId | Size: ${file.length()} bytes")
        // No debug toast for production

        // Sync with Web's blob behavior: use "blob" as filename
        // Use a generic audio media type or honest audio/mp4 if we can't do webm
        val body = file.asRequestBody("audio/mp4".toMediaTypeOrNull())
        val audioPart = MultipartBody.Part.createFormData("audio", "blob", body)

        RetrofitClient.getService(this).submitAnswer(sessionId, qIdBody, audioPart).enqueue(object : Callback<com.simats.voice_viva.network.models.AnswerResponse> {
            override fun onResponse(call: Call<com.simats.voice_viva.network.models.AnswerResponse>, response: Response<com.simats.voice_viva.network.models.AnswerResponse>) {
                pendingUploads.remove(questionId)
                if (response.isSuccessful) {
                    answeredQuestions.add(questionId)
                    runOnUiThread { 
                        updatePaletteColors()
                    }
                } else {
                    val code = response.code()
                    val errorBody = response.errorBody()?.string() ?: "Internal Error"
                    Log.e("Viva", "Server Error $code: $errorBody for Q$questionId")
                    runOnUiThread {
                        Toast.makeText(this@VivaQuestionsActivity, "Upload Failed ($code): $errorBody", Toast.LENGTH_LONG).show()
                    }
                }
            }
            override fun onFailure(call: Call<com.simats.voice_viva.network.models.AnswerResponse>, t: Throwable) {
                pendingUploads.remove(questionId)
                Log.e("Viva", "Network Error: ${t.message} for Q$questionId")
                runOnUiThread {
                    Toast.makeText(this@VivaQuestionsActivity, "Network Error: ${t.message}", Toast.LENGTH_LONG).show()
                }
            }
        })
    }
    
    // Health check removed as per user request

    private fun setupVisualizer(container: LinearLayout, animators: MutableList<ValueAnimator>) {
        val barCount = 15
        val barWidth = 10
        val margin = 4
        for (i in 0 until barCount) {
            val bar = View(this)
            bar.layoutParams = LinearLayout.LayoutParams(barWidth, BASE_BAR_HEIGHT).apply { setMargins(margin, 0, margin, 0) }
            bar.background = getDrawable(R.drawable.mic_bg)
            bar.backgroundTintList = android.content.res.ColorStateList.valueOf(
                if (container.id == R.id.layout_tts_visualizer) 0xFF3B82F6.toInt() else 0xFF14B8A6.toInt()
            )
            container.addView(bar)

            // Both TTS (Blue) and STT (Green) now use the same smooth animator logic
            val animator = ValueAnimator.ofInt(BASE_BAR_HEIGHT, BASE_BAR_HEIGHT * 4).apply {
                duration = (400..700).random().toLong()
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { 
                    bar.layoutParams.height = it.animatedValue as Int
                    bar.requestLayout() 
                }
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
                
                // SUBMIT ENABLE LOGIC
                if (m > submitUnlockTimeMillis) {
                    isSubmitLocked = true
                    val timeUntil = m - submitUnlockTimeMillis
                    val uMins = (timeUntil / 1000) / 60
                    val uSecs = (timeUntil / 1000) % 60
                    tvSubmitEnabled.text = String.format(Locale.getDefault(), "Starts in %02d:%02d", uMins, uSecs)
                    tvSubmitEnabled.setTextColor(0xFF757575.toInt()) // Grey
                    
                    // Disable last button visual check if needed
                } else {
                    isSubmitLocked = false
                    tvSubmitEnabled.text = "Enabled Now"
                    tvSubmitEnabled.setTextColor(0xFF3B82F6.toInt()) // Blue
                }
            }
            override fun onFinish() { 
                tvTimer.text = "00:00"
                tvSubmitEnabled.text = "Time Up"
                // Auto submit?
                completeViva()
            }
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
                    button.backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF3B82F6.toInt())
                    button.setTextColor(0xFFFFFFFF.toInt())
                }
                answeredQuestions.contains(questionId) -> {
                    // Answered - Teal
                    button.backgroundTintList = android.content.res.ColorStateList.valueOf(0xFF14B8A6.toInt())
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
        stopAnimations(ttsAnimators, ttsContainer)
        stopAnimations(sttAnimators, sttContainer)
        countDownTimer?.cancel()
        super.onDestroy()
    }
}

package com.simats.voice_viva

import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MicGrantedActivity : AppCompatActivity() {

    private val animators = mutableListOf<ValueAnimator>()
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mic_granted)

        // Visualizer colors - Teal to match web
        val teal = android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#14b8a6"))
        val visualizerContainer = findViewById<LinearLayout>(R.id.layout_visualizer_bars)
        if (visualizerContainer != null) {
            for (i in 0 until visualizerContainer.childCount) {
                visualizerContainer.getChildAt(i).backgroundTintList = teal
            }
        }

        val btnBack = findViewById<ImageView>(R.id.btn_back_granted)
        val btnTestMic = findViewById<Button>(R.id.btn_test_mic)
        val layoutVisualizer = findViewById<LinearLayout>(R.id.layout_visualizer)
        val btnContinue = findViewById<Button>(R.id.btn_continue_viva).apply {
            backgroundTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#3B82F6"))
        }

        btnBack.setOnClickListener {
            finish()
        }

        btnTestMic.setOnClickListener {
            btnTestMic.text = "Test Mic..."
            btnTestMic.isEnabled = false
            layoutVisualizer.visibility = View.VISIBLE
            startAnimation(visualizerContainer)
            Toast.makeText(this, "Testing Microphone...", Toast.LENGTH_SHORT).show()

            // Stop testing after 5 seconds
            handler.postDelayed({
                stopAnimation()
                btnTestMic.text = "Test Mic"
                btnTestMic.isEnabled = true
                Toast.makeText(this, "Test Complete", Toast.LENGTH_SHORT).show()
            }, 5000)
        }

        btnContinue.setOnClickListener {
            val intent = Intent(this, VivaQuestionsActivity::class.java)
            intent.putExtra("SUBJECT_ID", getIntent().getStringExtra("SUBJECT_ID"))
            intent.putExtra("SUBJECT_NAME", getIntent().getStringExtra("SUBJECT_NAME"))
            startActivity(intent)
            finish()
        }
    }

    private fun startAnimation(container: LinearLayout?) {
        if (container == null) return
        
        stopAnimation()

        for (i in 0 until container.childCount) {
            val bar = container.getChildAt(i)
            val baseHeight = bar.layoutParams.height
            
            val animator = ValueAnimator.ofInt(baseHeight / 2, baseHeight * 2).apply {
                duration = (300..600).random().toLong()
                repeatCount = ValueAnimator.INFINITE
                repeatMode = ValueAnimator.REVERSE
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { animation ->
                    val layoutParams = bar.layoutParams
                    layoutParams.height = animation.animatedValue as Int
                    bar.layoutParams = layoutParams
                }
                startDelay = (0..200).random().toLong()
            }
            animator.start()
            animators.add(animator)
        }
    }

    private fun stopAnimation() {
        animators.forEach { it.cancel() }
        animators.clear()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopAnimation()
        handler.removeCallbacksAndMessages(null)
    }
}
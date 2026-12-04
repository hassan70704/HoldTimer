
package com.example.holdtimer

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import android.os.Vibrator
import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.widget.*
import android.graphics.Color
import android.media.AudioManager
import android.media.ToneGenerator
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var timerText: TextView
    private lateinit var statusText: TextView
    private lateinit var thresholdInput: EditText
    private lateinit var soundSwitch: Switch
    private lateinit var vibrationSwitch: Switch

    private var startTime = 0L
    private var running = false
    private var alarmDone = false
    private var threshold = 5.0

    private val handler = android.os.Handler()
    private val tone by lazy {
        ToneGenerator(AudioManager.STREAM_ALARM, 90)
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return

            val elapsed =
                (SystemClock.elapsedRealtime() - startTime) / 1000.0

            timerText.text = String.format(Locale.US, "%.2f", elapsed)

            if (!alarmDone && elapsed >= threshold) {
                alarmDone = true
                statusText.text = "وصلت للوقت المحدد!"

                if (soundSwitch.isChecked) {
                    tone.startTone(ToneGenerator.TONE_PROP_BEEP, 700)
                }

                if (vibrationSwitch.isChecked) {
    val vib = getSystemService(
        Context.VIBRATOR_SERVICE
    ) as Vibrator

    if (vib.hasVibrator()) {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            vib.vibrate(
                android.os.VibrationEffect.createOneShot(
                    350,
                    android.os.VibrationEffect.DEFAULT_AMPLITUDE
                )
            )
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(350L)
        }
    }
                }
            
            }

            handler.postDelayed(this, 30)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(18, 28, 42)
        window.navigationBarColor = Color.rgb(18, 28, 42)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 24, 28, 24)
            setBackgroundColor(Color.rgb(18, 28, 42))
        }

        val title = TextView(this).apply {
            text = "Hold Timer"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        root.addView(title)

        timerText = TextView(this).apply {
            text = "0.00"
            textSize = 64f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 12)
        }
        root.addView(timerText)

        statusText = TextView(this).apply {
            text = "اضغط باستمرار للبدء"
            textSize = 18f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }
        root.addView(statusText)

        val holdArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(36, 115, 160))
            setPadding(20, 30, 20, 30)
        }

        val prompt = TextView(this).apply {
            text = "اضغط واستمر في الضغط هنا"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        holdArea.addView(prompt)

        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        )
        lp.setMargins(0, 28, 0, 28)
        root.addView(holdArea, lp)

        holdArea.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    threshold = thresholdInput.text.toString()
                        .toDoubleOrNull()?.coerceAtLeast(0.1) ?: 5.0

                    running = true
                    alarmDone = false
                    startTime = SystemClock.elapsedRealtime()

                    statusText.text = "جارٍ العد…"
                    timerText.text = "0.00"

                    handler.removeCallbacks(tick)
                    handler.post(tick)
                    true
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    running = false
                    handler.removeCallbacks(tick)
                    timerText.text = "0.00"
                    statusText.text = "اضغط باستمرار للبدء"
                    true
                }

                else -> true
            }
        }

        val settingLabel = TextView(this).apply {
            text = "زمن التنبيه (ثوانٍ)"
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        root.addView(settingLabel)

        thresholdInput = EditText(this).apply {
        val prefs = getSharedPreferences("HoldTimerPrefs", MODE_PRIVATE)

thresholdInput = EditText(this).apply {
    setText(prefs.getString("threshold_seconds", "5"))
    
            textSize = 20f
            gravity = Gravity.CENTER
            inputType =
                android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.WHITE)
        }

        root.addView(
            thresholdInput,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 58
            )
        )
        thresholdInput.addTextChangedListener(
    object : android.text.TextWatcher {
        override fun beforeTextChanged(
            s: CharSequence?, start: Int, count: Int, after: Int
        ) {}

        override fun onTextChanged(
            s: CharSequence?, start: Int, before: Int, count: Int
        ) {}

        override fun afterTextChanged(
            s: android.text.Editable?
        ) {
            if (!s.isNullOrBlank()) {
                prefs.edit()
                    .putString("threshold_seconds", s.toString())
                    .apply()
            }
        }
    }
)

        soundSwitch = Switch(this).apply {
            text = "الصوت"
            isChecked = true
            setTextColor(Color.WHITE)
        }
        root.addView(soundSwitch)

        vibrationSwitch = Switch(this).apply {
            text = "الاهتزاز"
            isChecked = true
            setTextColor(Color.WHITE)
        }
        root.addView(vibrationSwitch)

        setContentView(root)
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        tone.release()
        super.onDestroy()
    }
}

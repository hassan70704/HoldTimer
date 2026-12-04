
package com.example.holdtimer

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import android.os.Vibrator
import android.os.VibrationEffect
import android.os.Build
import android.content.Context
import android.view.Gravity
import android.view.MotionEvent
import android.widget.*
import android.graphics.Color
import android.media.AudioManager
import android.media.ToneGenerator
import android.text.Editable
import android.text.TextWatcher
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

    private val prefs by lazy {
        getSharedPreferences("HoldTimerPrefs", Context.MODE_PRIVATE)
    }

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
                    try {
                        val vibrator =
                            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

                        if (vibrator.hasVibrator()) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                vibrator.vibrate(
                                    VibrationEffect.createOneShot(
                                        350,
                                        VibrationEffect.DEFAULT_AMPLITUDE
                                    )
                                )
                            } else {
                                @Suppress("DEPRECATION")
                                vibrator.vibrate(350L)
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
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
            text = "START"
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

        val settingLabel = TextView(this).apply {
            text = "زمن التنبيه (ثوانٍ)"
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        root.addView(settingLabel)

        thresholdInput = EditText(this).apply {
            textSize = 20f
            gravity = Gravity.CENTER
            inputType =
                android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.WHITE)
            setText(prefs.getString("threshold_seconds", "5"))
        }

        root.addView(
            thresholdInput,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 58
            )
        )

        thresholdInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) {
                prefs.edit()
                    .putString("threshold_seconds", s.toString())
                    .apply()
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        soundSwitch = Switch(this).apply {
            text = "الصوت"
            isChecked = prefs.getBoolean("sound_enabled", true)
            setTextColor(Color.WHITE)
        }
        root.addView(soundSwitch)

        vibrationSwitch = Switch(this).apply {
            text = "الاهتزاز"
            isChecked = prefs.getBoolean("vibration_enabled", true)
            setTextColor(Color.WHITE)
        }
        root.addView(vibrationSwitch)

        soundSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("sound_enabled", checked).apply()
        }

        vibrationSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("vibration_enabled", checked).apply()
        }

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

        setContentView(root)
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        if (::timerText.isInitialized) {
            tone.release()
        }
        super.onDestroy()
    }
}

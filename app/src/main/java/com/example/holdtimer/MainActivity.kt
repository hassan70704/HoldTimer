package com.example.holdtimer

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.Vibrator
import android.os.VibrationEffect
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.TextWatcher
import android.text.Editable
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var timerText: TextView
    private lateinit var statusText: TextView
    private lateinit var customInput: EditText
    private lateinit var startButton: Button
    private lateinit var pauseButton: Button
    private lateinit var stopButton: Button
    private lateinit var soundSwitch: Switch
    private lateinit var vibrationSwitch: Switch

    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy {
        getSharedPreferences("HoldTimerPrefs", Context.MODE_PRIVATE)
    }

    private val tone by lazy {
        ToneGenerator(AudioManager.STREAM_ALARM, 90)
    }

    private var selectedSeconds = 5.0
    private var elapsedBeforePause = 0L
    private var startTime = 0L
    private var running = false
    private var paused = false
    private var selectedPreset = "5"

    private val presetButtons = mutableMapOf<String, Button>()

    private val backgroundColor = Color.rgb(18, 28, 42)
    private val blueColor = Color.rgb(36, 115, 160)
    private val cardColor = Color.rgb(32, 44, 60)
    private val whiteColor = Color.WHITE

    private val tick = object : Runnable {
        override fun run() {
            if (!running || paused) return

            val elapsed =
                elapsedBeforePause +
                (SystemClock.elapsedRealtime() - startTime)

            if (elapsed >= (selectedSeconds * 1000).toLong()) {
                finishTimer()
                return
            }

            timerText.text = formatTime(elapsed)
            handler.postDelayed(this, 30)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor

        selectedPreset = prefs.getString("selected_preset", "5") ?: "5"
        selectedSeconds = prefs.getString("threshold_seconds", "5")
            ?.toDoubleOrNull()?.coerceAtLeast(0.1) ?: 5.0

        buildInterface()
        updatePresetAppearance()
        updateControls()
    }

    private fun buildInterface() {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(backgroundColor)
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 25, 24, 24)
        }

        scroll.addView(root)

        val title = TextView(this).apply {
            text = "Hold Timer"
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(whiteColor)
            gravity = Gravity.CENTER
        }
        root.addView(title)

        timerText = TextView(this).apply {
            text = "00:00.00"
            textSize = 55f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(whiteColor)
            gravity = Gravity.CENTER
            setPadding(0, 25, 0, 8)
        }
        root.addView(timerText)

        statusText = TextView(this).apply {
            text = "اختر الزمن ثم اضغط بدء"
            textSize = 16f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 25)
        }
        root.addView(statusText)

        val chooseLabel = makeLabel("اختر الزمن")
        root.addView(chooseLabel)

        val firstRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val secondRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val values = listOf(
            "5" to "5 ثوانٍ",
            "15" to "15 ثانية",
            "30" to "30 ثانية",
            "60" to "60 ثانية"
        )

        values.forEachIndexed { index, pair ->
            val button = Button(this).apply {
                text = pair.second
                textSize = 15f
                isAllCaps = false
                setTextColor(whiteColor)
                setOnClickListener {
                    selectPreset(pair.first)
                }
            }

            presetButtons[pair.first] = button

            val params = LinearLayout.LayoutParams(
                0, 58, 1f
            ).apply {
                setMargins(5, 5, 5, 5)
            }

            if (index < 2) {
                firstRow.addView(button, params)
            } else {
                secondRow.addView(button, params)
            }
        }

        root.addView(firstRow)
        root.addView(secondRow)

        val customCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(16, 14, 16, 14)
            setBackgroundColor(cardColor)
        }

        val customLabel = makeLabel("وقت مخصص (بالثواني)")
        customCard.addView(customLabel)

        customInput = EditText(this).apply {
            textSize = 22f
            gravity = Gravity.CENTER
            inputType =
                android.text.InputType.TYPE_CLASS_NUMBER or
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
            hint = "أدخل الزمن"
            setBackgroundColor(Color.WHITE)
            setPadding(12, 8, 12, 8)
            setText(prefs.getString("custom_seconds", "10"))
        }

        customCard.addView(
            customInput,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 55
            )
        )

        val customSelect = Button(this).apply {
            text = "استخدام الوقت المخصص"
            isAllCaps = false
            setOnClickListener {
                selectPreset("custom")
            }
        }

        customCard.addView(customSelect)
        root.addView(
            customCard,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 16, 0, 16)
            }
        )

        customInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) {
                prefs.edit()
                    .putString("custom_seconds", s.toString())
                    .apply()
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        startButton = makeButton("ابدأ", blueColor)
        root.addView(
            startButton,
            fullWidthParams(60)
        )

        startButton.setOnClickListener {
            startTimer()
        }

        val controlRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        pauseButton = makeButton("إيقاف مؤقت", Color.rgb(75, 90, 110))
        stopButton = makeButton("إيقاف", Color.rgb(170, 65, 65))

        val controlParams = LinearLayout.LayoutParams(
            0, 55, 1f
        ).apply {
            setMargins(5, 12, 5, 8)
        }

        controlRow.addView(pauseButton, controlParams)
        controlRow.addView(stopButton, controlParams)
        root.addView(controlRow)

        pauseButton.setOnClickListener {
            togglePause()
        }

        stopButton.setOnClickListener {
            stopTimer()
        }

        soundSwitch = Switch(this).apply {
            text = "الصوت"
            textSize = 16f
            setTextColor(whiteColor)
            isChecked = prefs.getBoolean("sound_enabled", true)
        }
        root.addView(soundSwitch)

        vibrationSwitch = Switch(this).apply {
            text = "الاهتزاز"
            textSize = 16f
            setTextColor(whiteColor)
            isChecked = prefs.getBoolean("vibration_enabled", true)
        }
        root.addView(vibrationSwitch)

        soundSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("sound_enabled", checked).apply()
        }

        vibrationSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("vibration_enabled", checked).apply()
        }

        setContentView(scroll)
    }

    private fun selectPreset(value: String) {
        if (running) return

        selectedPreset = value

        if (value == "custom") {
            val custom = customInput.text.toString().toDoubleOrNull()

            if (custom == null || custom <= 0) {
                statusText.text = "أدخل وقتًا صحيحًا أكبر من صفر"
                return
            }

            selectedSeconds = custom
        } else {
            selectedSeconds = value.toDouble()
        }

        prefs.edit()
            .putString("selected_preset", value)
            .putString("threshold_seconds", selectedSeconds.toString())
            .apply()

        updatePresetAppearance()
        statusText.text = "الوقت المحدد: ${selectedSeconds} ثانية"
    }

    private fun updatePresetAppearance() {
        presetButtons.forEach { (value, button) ->
            button.setBackgroundColor(
                if (selectedPreset == value) blueColor else cardColor
            )
        }
    }

    private fun startTimer() {
        if (running) return

        if (selectedPreset == "custom") {
            val custom = customInput.text.toString().toDoubleOrNull()

            if (custom == null || custom <= 0) {
                statusText.text = "أدخل وقتًا صحيحًا أكبر من صفر"
                return
            }

            selectedSeconds = custom
        }

        elapsedBeforePause = 0L
        startTime = SystemClock.elapsedRealtime()
        running = true
        paused = false

        timerText.text = "00:00.00"
        statusText.text = "جارٍ العد..."
        updateControls()

        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    private fun togglePause() {
        if (!running) return

        if (!paused) {
            elapsedBeforePause +=
                SystemClock.elapsedRealtime() - startTime

            paused = true
            handler.removeCallbacks(tick)

            timerText.text = formatTime(elapsedBeforePause)
            statusText.text = "المؤقت متوقف مؤقتًا"
        } else {
            startTime = SystemClock.elapsedRealtime()
            paused = false

            statusText.text = "جارٍ العد..."
            handler.removeCallbacks(tick)
            handler.post(tick)
        }

        updateControls()
    }

    private fun stopTimer() {
        running = false
        paused = false
        elapsedBeforePause = 0L

        handler.removeCallbacks(tick)

        timerText.text = "00:00.00"
        statusText.text = "تم إيقاف المؤقت"

        updateControls()
    }

    private fun finishTimer() {
        running = false
        paused = false
        elapsedBeforePause = 0L

        handler.removeCallbacks(tick)

        timerText.text = "00:00.00"
        statusText.text = "انتهى الوقت!"

        updateControls()
        playAlert()
    }

    private fun playAlert() {
        if (soundSwitch.isChecked) {
            try {
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 700)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        if (vibrationSwitch.isChecked) {
            try {
                val vibrator =
                    getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

                if (vibrator.hasVibrator()) {
                    if (android.os.Build.VERSION.SDK_INT >= 26) {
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

    private fun updateControls() {
        startButton.isEnabled = !running
        startButton.alpha = if (running) 0.5f else 1f

        pauseButton.isEnabled = running
        pauseButton.text = if (paused) "استكمال" else "إيقاف مؤقت"

        stopButton.isEnabled = running
        stopButton.alpha = if (running) 1f else 0.5f

        presetButtons.values.forEach {
            it.isEnabled = !running
        }

        customInput.isEnabled = !running
    }

    private fun formatTime(milliseconds: Long): String {
        val totalSeconds = milliseconds / 1000.0
        val minutes = (totalSeconds / 60).toInt()
        val seconds = totalSeconds % 60

        return String.format(
            Locale.US,
            "%02d:%05.2f",
            minutes,
            seconds
        )
    }

    private fun makeLabel(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 16f
            setTextColor(whiteColor)
            gravity = Gravity.CENTER
            setPadding(0, 5, 0, 10)
        }
    }

    private fun makeButton(value: String, color: Int): Button {
        return Button(this).apply {
            text = value
            textSize = 17f
            isAllCaps = false
            setTextColor(whiteColor)
            setBackgroundColor(color)
        }
    }

    private fun fullWidthParams(height: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            height
        ).apply {
            setMargins(0, 8, 0, 8)
        }
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        try {
            tone.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        super.onDestroy()
    }
}

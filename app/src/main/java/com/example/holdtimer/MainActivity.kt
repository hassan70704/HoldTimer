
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
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.text.InputType
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var timerText: TextView
    private lateinit var statusText: TextView
    private lateinit var customInput: EditText
    private lateinit var startButton: TextView
    private lateinit var pauseButton: TextView
    private lateinit var stopButton: TextView
    private lateinit var soundSwitch: Switch
    private lateinit var vibrationSwitch: Switch

    private val handler = Handler(Looper.getMainLooper())

    private val prefs by lazy {
        getSharedPreferences("HoldTimerPrefs", Context.MODE_PRIVATE)
    }

    private var selectedSeconds = 5.0
    private var selectedPreset = "5"
    private var elapsedBeforePause = 0L
    private var startTime = 0L
    private var running = false
    private var paused = false

    private val presetViews = mutableMapOf<String, TextView>()

    private val bg = Color.rgb(15, 25, 40)
    private val card = Color.rgb(29, 43, 61)
    private val blue = Color.rgb(36, 132, 190)
    private val blueDark = Color.rgb(27, 91, 133)
    private val white = Color.WHITE
    private val muted = Color.rgb(166, 181, 197)
    private val grey = Color.rgb(66, 82, 101)
    private val red = Color.rgb(166, 65, 70)

    private val tone by lazy {
        ToneGenerator(AudioManager.STREAM_ALARM, 90)
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!running || paused) return

            val elapsed = elapsedBeforePause +
                SystemClock.elapsedRealtime() - startTime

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

        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0

        selectedPreset = prefs.getString("selected_preset", "5") ?: "5"
        selectedSeconds = prefs.getString("threshold_seconds", "5")
            ?.toDoubleOrNull()?.coerceAtLeast(0.1) ?: 5.0

        buildInterface()
        updatePresetAppearance()
        updateControls()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun makeText(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }
    }

    private fun makeAction(
        value: String,
        color: Int,
        textSize: Float = 18f
    ): TextView {
        return makeText(value, textSize, white, true).apply {
            background = rounded(color, 14)
            isClickable = true
            isFocusable = true
        }
    }

    private fun params(
        width: Int,
        height: Int,
        weight: Float = 0f
    ): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(width, height, weight)
    }

    private fun buildInterface() {

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
            clipToPadding = false
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(18), dp(20), dp(24))
        }

        scroll.addView(root)

        val title = makeText("HOLD TIMER", 25f, white, true)
        root.addView(title, params(-1, dp(48)))

        timerText = makeText("00:00.00", 58f, white, false).apply {
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            includeFontPadding = false
        }

        root.addView(timerText, params(-1, dp(115)))

        statusText = makeText(
            "اختر الزمن ثم اضغط بدء",
            15f,
            muted
        )
        root.addView(statusText, params(-1, dp(38)))

        val chooseLabel = makeText("اختر الزمن", 18f, white, true)
        root.addView(
            chooseLabel,
            LinearLayout.LayoutParams(-1, dp(48))
        )

        val firstRow = makePresetRow(
            listOf("5" to "5 ثوانٍ", "15" to "15 ثانية")
        )
        val secondRow = makePresetRow(
            listOf("30" to "30 ثانية", "60" to "60 ثانية")
        )

        root.addView(firstRow)
        root.addView(secondRow)

        val customCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(14), dp(16), dp(16))
            background = rounded(card, 16)
        }

        val customLabel = makeText(
            "وقت مخصص (بالثواني)",
            17f,
            white,
            true
        )
        customCard.addView(customLabel, params(-1, dp(38)))

        customInput = EditText(this).apply {
            textSize = 20f
            gravity = Gravity.CENTER
            inputType = InputType.TYPE_CLASS_NUMBER or
                InputType.TYPE_NUMBER_FLAG_DECIMAL
            setTextColor(Color.rgb(25, 35, 48))
            setHintTextColor(Color.GRAY)
            hint = "أدخل الزمن بالثواني"
            setSingleLine(true)
            background = rounded(Color.WHITE, 10)
            setPadding(dp(12), 0, dp(12), 0)
            setText(prefs.getString("custom_seconds", "10"))
        }

        customCard.addView(
            customInput,
            LinearLayout.LayoutParams(-1, dp(48)).apply {
                setMargins(0, dp(8), 0, dp(10))
            }
        )

        val customButton = makeAction(
            "استخدام الوقت المخصص",
            grey,
            16f
        )

        customCard.addView(customButton, params(-1, dp(48)))

        customButton.setOnClickListener {
            selectPreset("custom")
            hideKeyboard()
        }

        customInput.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                statusText.text = "أدخل الوقت ثم اضغط استخدام الوقت المخصص"
            }
        }

        customInput.addTextChangedListener(object :
            android.text.TextWatcher {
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

            override fun afterTextChanged(
                s: android.text.Editable?
            ) {}
        })

        root.addView(
            customCard,
            LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, dp(16), 0, dp(16))
            }
        )

        startButton = makeAction("ابدأ", blue, 20f)
        root.addView(
            startButton,
            LinearLayout.LayoutParams(-1, dp(58)).apply {
                setMargins(0, dp(2), 0, dp(8))
            }
        )

        startButton.setOnClickListener {
            hideKeyboard()
            startTimer()
        }

        val controlRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        pauseButton = makeAction("إيقاف مؤقت", grey, 16f)
        stopButton = makeAction("إيقاف", red, 16f)

        controlRow.addView(
            pauseButton,
            LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                setMargins(0, dp(5), dp(5), dp(8))
            }
        )

        controlRow.addView(
            stopButton,
            LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                setMargins(dp(5), dp(5), 0, dp(8))
            }
        )

        root.addView(controlRow)

        pauseButton.setOnClickListener { togglePause() }
        stopButton.setOnClickListener { stopTimer() }

        soundSwitch = Switch(this).apply {
            text = "الصوت"
            textSize = 17f
            setTextColor(white)
            isChecked = prefs.getBoolean("sound_enabled", true)
            textDirection = View.TEXT_DIRECTION_RTL
        }

        vibrationSwitch = Switch(this).apply {
            text = "الاهتزاز"
            textSize = 17f
            setTextColor(white)
            isChecked = prefs.getBoolean("vibration_enabled", true)
            textDirection = View.TEXT_DIRECTION_RTL
        }

        root.addView(soundSwitch, params(-1, dp(48)))
        root.addView(vibrationSwitch, params(-1, dp(48)))

        soundSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("sound_enabled", checked).apply()
        }

        vibrationSwitch.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("vibration_enabled", checked).apply()
        }

        setContentView(scroll)
    }

    private fun makePresetRow(
        items: List<Pair<String, String>>
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        items.forEach { (value, label) ->
            val item = makeAction(label, card, 16f).apply {
                setPadding(dp(4), 0, dp(4), 0)
            }

            presetViews[value] = item

            item.setOnClickListener {
                selectPreset(value)
            }

            row.addView(
                item,
                LinearLayout.LayoutParams(0, dp(54), 1f).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
            )
        }

        return row
    }

    private fun selectPreset(value: String) {
        if (running) return

        val newSeconds = if (value == "custom") {
            customInput.text.toString().toDoubleOrNull()
        } else {
            value.toDoubleOrNull()
        }

        if (newSeconds == null || newSeconds <= 0) {
            statusText.text = "أدخل وقتًا صحيحًا أكبر من صفر"
            return
        }

        selectedPreset = value
        selectedSeconds = newSeconds

        prefs.edit()
            .putString("selected_preset", value)
            .putString("threshold_seconds", selectedSeconds.toString())
            .apply()

        updatePresetAppearance()
        statusText.text = "الوقت المحدد: ${selectedSeconds} ثانية"
    }

    private fun updatePresetAppearance() {
        presetViews.forEach { (value, view) ->
            val selected = selectedPreset == value
            view.background = rounded(
                if (selected) blue else card,
                12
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
            } catch (_: Exception) {}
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
            } catch (_: Exception) {}
        }
    }

    private fun updateControls() {
        startButton.isEnabled = !running
        startButton.alpha = if (running) 0.5f else 1f

        pauseButton.isEnabled = running
        pauseButton.text = if (paused) "استكمال" else "إيقاف مؤقت"
        pauseButton.alpha = if (running) 1f else 0.5f

        stopButton.isEnabled = running
        stopButton.alpha = if (running) 1f else 0.5f

        presetViews.values.forEach {
            it.isEnabled = !running
            it.alpha = if (running) 0.5f else 1f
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

    private fun hideKeyboard() {
        try {
            val imm = getSystemService(
                Context.INPUT_METHOD_SERVICE
            ) as InputMethodManager
            imm.hideSoftInputFromWindow(customInput.windowToken, 0)
            customInput.clearFocus()
        } catch (_: Exception) {}
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        try {
            tone.release()
        } catch (_: Exception) {}
        super.onDestroy()
    }
}

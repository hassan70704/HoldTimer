
package com.example.holdtimer

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.Vibrator
import android.os.VibrationEffect
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.text.InputType
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var timerText: TextView
    private lateinit var statusText: TextView
    private lateinit var customButton: TextView
    private lateinit var gearButton: TextView
    private lateinit var startButton: TextView
    private lateinit var soundText: TextView
    private lateinit var vibrationText: TextView
    private lateinit var soundPickerText: TextView

    private val handler = Handler(Looper.getMainLooper())

    private val prefs by lazy {
        getSharedPreferences("HoldTimerPrefs", Context.MODE_PRIVATE)
    }

    private var selectedSeconds = 5.0
    private var customSeconds = 10.0
    private var selectedPreset = "5"

    private var elapsedBeforePause = 0L
    private var startTime = 0L

    private var running = false
    private var paused = false
    private var finished = false

    private var soundEnabled = true
    private var vibrationEnabled = true

    private var selectedSoundUri: String? = null
    private var ringtone: Ringtone? = null

    private val presetViews = mutableMapOf<String, TextView>()

    private val bg = Color.rgb(15, 25, 40)
    private val card = Color.rgb(29, 43, 61)
    private val blue = Color.rgb(36, 132, 190)
    private val white = Color.WHITE
    private val muted = Color.rgb(166, 181, 197)
    private val grey = Color.rgb(66, 82, 101)
    private val green = Color.rgb(35, 175, 100)
    private val red = Color.rgb(220, 65, 70)

    companion object {
        private const val SOUND_REQUEST = 1001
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

        customSeconds = prefs.getString("custom_seconds", "10")
            ?.toDoubleOrNull()?.coerceAtLeast(0.1) ?: 10.0

        soundEnabled = prefs.getBoolean("sound_enabled", true)
        vibrationEnabled = prefs.getBoolean("vibration_enabled", true)
        selectedSoundUri = prefs.getString("sound_uri", null)

        buildInterface()
        updatePresetAppearance()
        updateSoundAppearance()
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
        size: Float = 18f
    ): TextView {
        return makeText(value, size, white, true).apply {
            background = rounded(color, 14)
            isClickable = true
            isFocusable = true
        }
    }

    private fun params(
        width: Int,
        height: Int,
        weight: Float = 0f
    ) = LinearLayout.LayoutParams(width, height, weight)

    private fun buildInterface() {

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
            clipToPadding = false
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(48), dp(20), dp(28))
        }

        scroll.addView(root)

        // APP NAME

        val logo = makeText("H", 28f, blue, true).apply {
            background = rounded(card, 14)
        }

        val brandName = makeText("HOLDIX", 27f, white, true)

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        brandRow.addView(
            logo,
            LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                setMargins(0, 0, dp(10), 0)
            }
        )

        brandRow.addView(brandName, params(-2, dp(48)))
        root.addView(brandRow, params(-1, dp(55)))

        root.addView(
            makeText("PRECISION TIMER", 10f, muted, true),
            params(-1, dp(24))
        )

        // TIMER

        timerText = makeText("00:00.00", 58f, white).apply {
            typeface = Typeface.create(
                "sans-serif-light",
                Typeface.NORMAL
            )
            includeFontPadding = false
        }

        root.addView(timerText, params(-1, dp(115)))

        statusText = makeText(
            "اختر الزمن ثم اضغط ابدأ",
            15f,
            muted
        )

        root.addView(statusText, params(-1, dp(38)))

        root.addView(
            makeText("اختر الزمن", 18f, white, true),
            params(-1, dp(45))
        )

        // PRESETS ROW 1

        root.addView(
            makePresetRow(
                listOf(
                    "5" to "5 ثوانٍ",
                    "15" to "15 ثانية"
                )
            )
        )

        // PRESETS ROW 2: 30 + CUSTOM

        val secondRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val thirtyButton = makeAction("30 ثانية", card, 16f)
        presetViews["30"] = thirtyButton

        thirtyButton.setOnClickListener {
            selectPreset("30")
        }

        secondRow.addView(
            thirtyButton,
            LinearLayout.LayoutParams(0, dp(54), 1f).apply {
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
        )

        val customContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(card, 12)
        }

        customButton = makeText("مخصص", 16f, white, true).apply {
            isClickable = true
            isFocusable = true
        }

        gearButton = makeText("⚙", 21f, white, true).apply {
            isClickable = true
            isFocusable = true
            background = rounded(grey, 10)
        }

        customContainer.addView(
            customButton,
            LinearLayout.LayoutParams(0, dp(54), 1f).apply {
                setMargins(dp(3), dp(3), dp(2), dp(3))
            }
        )

        customContainer.addView(
            gearButton,
            LinearLayout.LayoutParams(dp(40), dp(44)).apply {
                setMargins(0, dp(3), dp(4), dp(3))
            }
        )

        customButton.setOnClickListener {
            selectPreset("custom")
        }

        gearButton.setOnClickListener {
            if (!running && !paused) showCustomDialog()
        }

        secondRow.addView(
            customContainer,
            LinearLayout.LayoutParams(0, dp(60), 1f).apply {
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
        )

        root.addView(secondRow)

        // MAIN BUTTON

        startButton = makeAction("ابدأ", green, 20f)

        root.addView(
            startButton,
            LinearLayout.LayoutParams(-1, dp(60)).apply {
                setMargins(0, dp(20), 0, dp(12))
            }
        )

        startButton.setOnClickListener {
            hideKeyboard()

            when {
                finished -> restartImmediately()
                running && !paused -> pauseTimer()
                paused -> resumeTimer()
                else -> startTimer()
            }
        }

        // SOUND AND VIBRATION AS TEXT ONLY

        val notificationRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        soundText = makeText("الصوت: تشغيل", 16f, green, true).apply {
            isClickable = true
            isFocusable = true
        }

        vibrationText = makeText("الاهتزاز: تشغيل", 16f, green, true).apply {
            isClickable = true
            isFocusable = true
        }

        notificationRow.addView(
            soundText,
            LinearLayout.LayoutParams(0, dp(42), 1f)
        )

        notificationRow.addView(
            vibrationText,
            LinearLayout.LayoutParams(0, dp(42), 1f)
        )

        root.addView(notificationRow)

        soundText.setOnClickListener {
            soundEnabled = !soundEnabled

            prefs.edit()
                .putBoolean("sound_enabled", soundEnabled)
                .apply()

            updateSoundAppearance()
        }

        vibrationText.setOnClickListener {
            vibrationEnabled = !vibrationEnabled

            prefs.edit()
                .putBoolean("vibration_enabled", vibrationEnabled)
                .apply()

            updateSoundAppearance()
        }

        // SELECT SOUND AS SMALL TEXT

        soundPickerText = makeText(
            "Select Sound",
            13f,
            muted,
            false
        ).apply {
            isClickable = true
            isFocusable = true
        }

        root.addView(
            soundPickerText,
            LinearLayout.LayoutParams(-1, dp(34)).apply {
                setMargins(0, dp(2), 0, dp(8))
            }
        )

        soundPickerText.setOnClickListener {
            chooseNotificationSound()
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

            val item = makeAction(label, card, 16f)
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

    // CUSTOM TIME WINDOW

    private fun showCustomDialog() {

        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or
                InputType.TYPE_NUMBER_FLAG_DECIMAL
            textSize = 20f
            gravity = Gravity.CENTER
            setSingleLine(true)
            setText(customSeconds.toString())
            selectAll()
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(12), dp(24), dp(4))
        }

        container.addView(
            makeText("أدخل الوقت بالثواني", 15f, Color.DKGRAY),
            params(-1, dp(38))
        )

        container.addView(input, params(-1, dp(52)))

        val dialog = AlertDialog.Builder(this)
            .setTitle("تعديل الوقت المخصص")
            .setView(container)
            .setPositiveButton("حفظ", null)
            .setNegativeButton("إلغاء", null)
            .create()

        dialog.setOnShowListener {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {

                    val value = input.text.toString().toDoubleOrNull()

                    if (value == null || value <= 0) {
                        input.error = "أدخل وقتًا صحيحًا"
                        return@setOnClickListener
                    }

                    customSeconds = value

                    prefs.edit()
                        .putString("custom_seconds", value.toString())
                        .apply()

                    if (selectedPreset == "custom") {
                        selectedSeconds = value

                        prefs.edit()
                            .putString(
                                "threshold_seconds",
                                value.toString()
                            )
                            .apply()

                        timerText.text = "00:00.00"
                        statusText.text = "الوقت المحدد: $value ثانية"
                    }

                    dialog.dismiss()
                }
        }

        dialog.show()
    }

    private fun selectPreset(value: String) {

        if (running || paused) return

        val seconds = if (value == "custom") {
            customSeconds
        } else {
            value.toDoubleOrNull()
        }

        if (seconds == null || seconds <= 0) {
            statusText.text = "أدخل وقتًا صحيحًا"
            return
        }

        selectedPreset = value
        selectedSeconds = seconds
        finished = false

        prefs.edit()
            .putString("selected_preset", value)
            .putString("threshold_seconds", seconds.toString())
            .apply()

        timerText.text = "00:00.00"
        statusText.text = "الوقت المحدد: $seconds ثانية"

        updatePresetAppearance()
        updateControls()
    }

    private fun updatePresetAppearance() {

        presetViews.forEach { (value, view) ->
            view.background = rounded(
                if (selectedPreset == value) blue else card,
                12
            )
        }

        customButton.setTextColor(
            if (selectedPreset == "custom") Color.WHITE else white
        )

        customContainerBackground()
    }

    private fun customContainerBackground() {
        // The custom option uses the same card style as the presets.
        customButton.background = rounded(
            if (selectedPreset == "custom") blue else card,
            10
        )
    }

    // TIMER

    private fun startTimer() {

        if (running) return

        elapsedBeforePause = 0L
        startTime = SystemClock.elapsedRealtime()

        running = true
        paused = false
        finished = false

        timerText.text = "00:00.00"
        statusText.text = "جارٍ العد..."

        updateControls()

        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    private fun pauseTimer() {

        if (!running || paused) return

        elapsedBeforePause +=
            SystemClock.elapsedRealtime() - startTime

        paused = true

        handler.removeCallbacks(tick)

        timerText.text = formatTime(elapsedBeforePause)
        statusText.text = "المؤقت متوقف مؤقتًا"

        updateControls()
    }

    private fun resumeTimer() {

        if (!paused) return

        startTime = SystemClock.elapsedRealtime()

        paused = false
        running = true

        statusText.text = "جارٍ العد..."

        updateControls()

        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    private fun finishTimer() {

        running = false
        paused = false
        finished = true

        elapsedBeforePause = 0L

        handler.removeCallbacks(tick)

        timerText.text = formatTime(
            (selectedSeconds * 1000).toLong()
        )

        statusText.text = "انتهى الوقت!"

        updateControls()
        playAlert()
    }

    private fun restartImmediately() {

        handler.removeCallbacks(tick)

        elapsedBeforePause = 0L
        startTime = SystemClock.elapsedRealtime()

        running = true
        paused = false
        finished = false

        timerText.text = "00:00.00"
        statusText.text = "جارٍ العد..."

        updateControls()
        handler.post(tick)
    }

    // TEXT COLORS

    private fun updateSoundAppearance() {

        soundText.text = if (soundEnabled) {
            "الصوت: تشغيل"
        } else {
            "الصوت: إيقاف"
        }

        soundText.setTextColor(
            if (soundEnabled) green else red
        )

        vibrationText.text = if (vibrationEnabled) {
            "الاهتزاز: تشغيل"
        } else {
            "الاهتزاز: إيقاف"
        }

        vibrationText.setTextColor(
            if (vibrationEnabled) green else red
        )
    }

    // SOUND PICKER

    private fun chooseNotificationSound() {

        try {

            val intent = Intent(
                RingtoneManager.ACTION_RINGTONE_PICKER
            ).apply {

                putExtra(
                    RingtoneManager.EXTRA_RINGTONE_TYPE,
                    RingtoneManager.TYPE_NOTIFICATION
                )

                putExtra(
                    RingtoneManager.EXTRA_RINGTONE_TITLE,
                    "Select Sound"
                )

                putExtra(
                    RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT,
                    true
                )

                putExtra(
                    RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT,
                    false
                )

                putExtra(
                    RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                    selectedSoundUri?.let { Uri.parse(it) }
                )
            }

            startActivityForResult(intent, SOUND_REQUEST)

        } catch (_: Exception) {
            Toast.makeText(
                this,
                "تعذر فتح قائمة الأصوات",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    @Deprecated("Deprecated")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == SOUND_REQUEST && resultCode == RESULT_OK) {

            val uri: Uri? = data?.getParcelableExtra(
                RingtoneManager.EXTRA_RINGTONE_PICKED_URI
            )

            selectedSoundUri = uri?.toString()

            prefs.edit()
                .putString("sound_uri", selectedSoundUri)
                .apply()

            Toast.makeText(
                this,
                "تم حفظ صوت التنبيه",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun playAlert() {

        if (soundEnabled) {

            try {

                val uri = selectedSoundUri?.let {
                    Uri.parse(it)
                } ?: RingtoneManager.getDefaultUri(
                    RingtoneManager.TYPE_NOTIFICATION
                )

                ringtone?.stop()

                ringtone = RingtoneManager.getRingtone(this, uri)
                ringtone?.play()

            } catch (_: Exception) {}
        }

        if (vibrationEnabled) {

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

    // BUTTON STATES

    private fun updateControls() {

        startButton.text = when {
            finished -> "ابدأ من جديد"
            paused -> "استمرار"
            running -> "إيقاف مؤقت"
            else -> "ابدأ"
        }

        startButton.background = rounded(
            when {
                running && !paused -> red
                paused -> blue
                else -> green
            },
            14
        )

        val canChangeTime = !running && !paused

        presetViews.values.forEach {
            it.isEnabled = canChangeTime
            it.alpha = if (canChangeTime) 1f else 0.5f
        }

        customButton.isEnabled = canChangeTime
        gearButton.isEnabled = canChangeTime
        customButton.alpha = if (canChangeTime) 1f else 0.5f
        gearButton.alpha = if (canChangeTime) 1f else 0.5f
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

            imm.hideSoftInputFromWindow(
                currentFocus?.windowToken,
                0
            )

            currentFocus?.clearFocus()

        } catch (_: Exception) {}
    }

    override fun onDestroy() {

        running = false
        handler.removeCallbacks(tick)

        try {
            ringtone?.stop()
        } catch (_: Exception) {}

        super.onDestroy()
    }
}

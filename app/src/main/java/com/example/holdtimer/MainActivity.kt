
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
    private lateinit var soundButton: TextView
    private lateinit var vibrationButton: TextView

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
    private val green = Color.rgb(35, 155, 90)
    private val red = Color.rgb(190, 65, 70)

    companion object {
        private const val SOUND_PICKER_REQUEST = 1001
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
        updateControls()
        updateSoundButtons()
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

            if (bold) {
                typeface = Typeface.DEFAULT_BOLD
            }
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

            setPadding(
                dp(20),
                dp(34),
                dp(20),
                dp(24)
            )
        }

        scroll.addView(root)

        // HOLDIX BRAND

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val logo = makeText("H", 29f, blue, true).apply {
            background = rounded(card, 14)
        }

        brandRow.addView(
            logo,
            LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                setMargins(0, 0, dp(10), 0)
            }
        )

        val brandName = makeText("HOLDIX", 27f, white, true)

        brandRow.addView(
            brandName,
            params(-2, dp(48))
        )

        root.addView(brandRow, params(-1, dp(55)))

        val subtitle = makeText(
            "PRECISION TIMER",
            11f,
            muted,
            true
        )

        root.addView(subtitle, params(-1, dp(27)))

        // TIMER

        timerText = makeText(
            "00:00.00",
            58f,
            white
        ).apply {
            typeface = Typeface.create(
                "sans-serif-light",
                Typeface.NORMAL
            )
            includeFontPadding = false
        }

        root.addView(timerText, params(-1, dp(115)))

        statusText = makeText(
            "اختر الزمن ثم اضغط بدء",
            15f,
            muted
        )

        root.addView(statusText, params(-1, dp(38)))

        val chooseLabel = makeText(
            "اختر الزمن",
            18f,
            white,
            true
        )

        root.addView(chooseLabel, params(-1, dp(48)))

        root.addView(
            makePresetRow(
                listOf(
                    "5" to "5 ثوانٍ",
                    "15" to "15 ثانية"
                )
            )
        )

        root.addView(
            makePresetRow(
                listOf(
                    "30" to "30 ثانية"
                )
            )

        )

        // CUSTOM BUTTON IN PLACE OF 60 SECONDS

        val customContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(card, 12)
        }

        customButton = makeText(
            "مخصص",
            16f,
            white,
            true
        ).apply {
            isClickable = true
            isFocusable = true
        }

        gearButton = makeText(
            "⚙",
            23f,
            white,
            true
        ).apply {
            isClickable = true
            isFocusable = true
            background = rounded(grey, 10)
        }

        customContainer.addView(
            customButton,
            LinearLayout.LayoutParams(0, dp(54), 1f).apply {
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
        )

        customContainer.addView(
            gearButton,
            LinearLayout.LayoutParams(dp(46), dp(46)).apply {
                setMargins(0, dp(3), dp(4), dp(3))
            }
        )

        customButton.setOnClickListener {
            selectPreset("custom")
        }

        gearButton.setOnClickListener {
            showCustomDialog()
        }

        root.addView(
            customContainer,
            LinearLayout.LayoutParams(-1, dp(60)).apply {
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
        )

        // MAIN CONTROL BUTTON

        startButton = makeAction("ابدأ", blue, 20f)

        root.addView(
            startButton,
            LinearLayout.LayoutParams(-1, dp(62)).apply {
                setMargins(0, dp(20), 0, dp(14))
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

        // SOUND AND VIBRATION TEXT BUTTONS

        val notificationLabel = makeText(
            "التنبيهات",
            17f,
            white,
            true
        )

        root.addView(
            notificationLabel,
            params(-1, dp(40))
        )

        val notificationRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        soundButton = makeAction("الصوت", green, 16f)
        vibrationButton = makeAction("الاهتزاز", green, 16f)

        notificationRow.addView(
            soundButton,
            LinearLayout.LayoutParams(0, dp(50), 1f).apply {
                setMargins(0, dp(4), dp(5), dp(8))
            }
        )

        notificationRow.addView(
            vibrationButton,
            LinearLayout.LayoutParams(0, dp(50), 1f).apply {
                setMargins(dp(5), dp(4), 0, dp(8))
            }
        )

        root.addView(notificationRow)

        soundButton.setOnClickListener {
            soundEnabled = !soundEnabled

            prefs.edit()
                .putBoolean("sound_enabled", soundEnabled)
                .apply()

            updateSoundButtons()
        }

        vibrationButton.setOnClickListener {
            vibrationEnabled = !vibrationEnabled

            prefs.edit()
                .putBoolean("vibration_enabled", vibrationEnabled)
                .apply()

            updateSoundButtons()
        }

        // CHOOSE PHONE SOUND

        val soundPickerButton = makeAction(
            "اختيار صوت التنبيه من الهاتف",
            grey,
            15f
        )

        root.addView(
            soundPickerButton,
            LinearLayout.LayoutParams(-1, dp(48)).apply {
                setMargins(0, dp(8), 0, dp(8))
            }
        )

        soundPickerButton.setOnClickListener {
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

    // CUSTOM TIME DIALOG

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

        val label = makeText(
            "أدخل الوقت بالثواني",
            15f,
            Color.DKGRAY
        )

        container.addView(label, params(-1, dp(38)))

        container.addView(
            input,
            params(-1, dp(52))
        )

        val dialog = AlertDialog.Builder(this)
            .setTitle("تعديل الوقت المخصص")
            .setView(container)
            .setPositiveButton("حفظ", null)
            .setNegativeButton("إلغاء", null)
            .create()

        dialog.setOnShowListener {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {

                    val value = input.text.toString()
                        .toDoubleOrNull()

                    if (value == null || value <= 0) {
                        input.error = "أدخل وقتًا صحيحًا أكبر من صفر"
                        return@setOnClickListener
                    }

                    customSeconds = value

                    prefs.edit()
                        .putString(
                            "custom_seconds",
                            customSeconds.toString()
                        )
                        .apply()

                    if (selectedPreset == "custom") {
                        selectedSeconds = customSeconds

                        prefs.edit()
                            .putString(
                                "threshold_seconds",
                                selectedSeconds.toString()
                            )
                            .apply()

                        timerText.text = "00:00.00"
                        statusText.text =
                            "الوقت المحدد: $customSeconds ثانية"
                    }

                    customButton.text = "مخصص"

                    dialog.dismiss()
                }
        }

        dialog.show()
    }

    private fun selectPreset(value: String) {

        if (running || paused) return

        val newSeconds = if (value == "custom") {
            customSeconds
        } else {
            value.toDoubleOrNull()
        }

        if (newSeconds == null || newSeconds <= 0) {
            statusText.text = "أدخل وقتًا صحيحًا"
            return
        }

        selectedPreset = value
        selectedSeconds = newSeconds
        finished = false

        prefs.edit()
            .putString("selected_preset", value)
            .putString(
                "threshold_seconds",
                selectedSeconds.toString()
            )
            .apply()

        updatePresetAppearance()

        timerText.text = "00:00.00"
        statusText.text =
            "الوقت المحدد: $selectedSeconds ثانية"

        updateControls()
    }

    private fun updatePresetAppearance() {

        presetViews.forEach { (value, view) ->

            val selected = selectedPreset == value

            view.background = rounded(
                if (selected) blue else card,
                12
            )
        }

        customButton.background = rounded(
            if (selectedPreset == "custom") blue else card,
            10
        )
    }

    // TIMER FUNCTIONS

    private fun startTimer() {

        if (running) return

        if (selectedPreset == "custom") {
            selectedSeconds = customSeconds
        }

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

    // RESET AND START IMMEDIATELY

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

    // SOUND SETTINGS

    private fun updateSoundButtons() {

        soundButton.text = if (soundEnabled) {
            "الصوت: تشغيل"
        } else {
            "الصوت: إيقاف"
        }

        soundButton.background = rounded(
            if (soundEnabled) green else red,
            14
        )

        vibrationButton.text = if (vibrationEnabled) {
            "الاهتزاز: تشغيل"
        } else {
            "الاهتزاز: إيقاف"
        }

        vibrationButton.background = rounded(
            if (vibrationEnabled) green else red,
            14
        )
    }

    // PHONE SOUND PICKER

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
                    "اختر صوت التنبيه"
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
                    selectedSoundUri?.let {
                        Uri.parse(it)
                    }
                )
            }

            startActivityForResult(
                intent,
                SOUND_PICKER_REQUEST
            )

        } catch (_: Exception) {
            Toast.makeText(
                this,
                "تعذر فتح قائمة الأصوات",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == SOUND_PICKER_REQUEST &&
            resultCode == RESULT_OK
        ) {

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

                ringtone = RingtoneManager.getRingtone(
                    this,
                    uri
                )

                ringtone?.play()

            } catch (_: Exception) {}
        }

        if (vibrationEnabled) {

            try {
                val vibrator =
                    getSystemService(Context.VIBRATOR_SERVICE)
                        as Vibrator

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

    // UI CONTROL

    private fun updateControls() {

        startButton.text = when {
            finished -> "ابدأ من جديد"
            paused -> "استمرار"
            running -> "إيقاف مؤقت"
            else -> "ابدأ"
        }

        startButton.background = rounded(
            when {
                finished -> grey
                paused -> blue
                running -> grey
                else -> blue
            },
            14
        )

        val canChangeTime = !running && !paused

        presetViews.values.forEach {
            it.isEnabled = canChangeTime
            it.alpha = if (canChangeTime) 1f else 0.5f
        }

        customButton.isEnabled = canChangeTime
        customButton.alpha = if (canChangeTime) 1f else 0.5f

        gearButton.isEnabled = canChangeTime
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

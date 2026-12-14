package com.treceanimasbenditas.app

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.treceanimasbenditas.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: PrayerRepository
    private lateinit var prayerPlayer: PrayerPlayer
    private var fontSize: Float = 18f

    private val dayCheckboxes = mutableListOf<CheckBox>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = PrayerRepository(this)

        binding.prayerText.textSize = fontSize

        prayerPlayer = PrayerPlayer(
            context = this,
            progressBar = binding.audioProgress,
            currentTimeText = binding.audioCurrentTime,
            totalTimeText = binding.audioTotalTime,
            onStateChange = { }
        )
        prayerPlayer.initialize(R.string.prayer_body)

        setupFontControls()
        setupAudioControls()
        setupDaysGrid()
        setupResetButton()
        setupKeepScreenOnSwitch()
        setupReminderSwitch()
        setupTimePicker()
        setupShareButton()

        updateDaysProgress()
        requestNotificationPermissionIfNeeded()
    }

    private fun setupFontControls() {
        binding.fontDecreaseBtn.setOnClickListener {
            fontSize = (fontSize - 2f).coerceIn(14f, 30f)
            binding.prayerText.textSize = fontSize
            repository.setFontSize(fontSize)
        }

        binding.fontIncreaseBtn.setOnClickListener {
            fontSize = (fontSize + 2f).coerceIn(14f, 30f)
            binding.prayerText.textSize = fontSize
            repository.setFontSize(fontSize)
        }

        val savedSize = repository.getFontSize()
        if (savedSize > 0) {
            fontSize = savedSize
            binding.prayerText.textSize = fontSize
        }
    }

    private fun setupAudioControls() {
        binding.btnPlayPause.setOnClickListener {
            if (prayerPlayer.isPlaying()) {
                prayerPlayer.pause()
                binding.btnPlayPause.text = getString(R.string.btn_play)
            } else {
                prayerPlayer.play()
                binding.btnPlayPause.text = getString(R.string.btn_pause)
            }
        }

        binding.btnStop.setOnClickListener {
            prayerPlayer.stop()
            binding.btnPlayPause.text = getString(R.string.btn_play)
        }
    }

    private fun setupDaysGrid() {
        binding.daysGrid.removeAllViews()
        dayCheckboxes.clear()

        val size = resources.getDimensionPixelSize(R.dimen.day_checkbox_size)

        for (i in 1..13) {
            val cb = CheckBox(this)
            cb.text = getString(R.string.day_label, i)
            cb.textSize = 16f
            cb.isChecked = repository.isDayChecked(i)

            val params = androidx.gridlayout.widget.GridLayout.LayoutParams()
            params.width = size
            params.height = size
            params.setGravity(android.view.Gravity.CENTER)
            cb.layoutParams = params

            cb.setOnCheckedChangeListener { _, isChecked ->
                repository.setDayChecked(i, isChecked)
                updateDaysProgress()
            }

            binding.daysGrid.addView(cb)
            dayCheckboxes.add(cb)
        }

        updateDaysProgress()
    }

    private fun updateDaysProgress() {
        val count = repository.getCheckedDaysCount()
        binding.daysProgressText.text = getString(R.string.days_progress, count)
        if (count >= 13) {
            binding.daysProgressText.setTextColor(
                ContextCompat.getColor(this, R.color.color_success)
            )
            Toast.makeText(this, getString(R.string.days_completed), Toast.LENGTH_LONG).show()
        } else {
            binding.daysProgressText.setTextColor(
                ContextCompat.getColor(this, R.color.text_primary)
            )
        }
    }

    private fun setupResetButton() {
        binding.btnResetDays.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.dialog_reset_title))
                .setMessage(getString(R.string.dialog_reset_message))
                .setPositiveButton(getString(R.string.dialog_reset_confirm)) { _, _ ->
                    repository.resetAllDays()
                    setupDaysGrid()
                    updateDaysProgress()
                }
                .setNegativeButton(getString(R.string.dialog_reset_cancel)) { _, _ -> }
                .show()
        }
    }

    private fun setupKeepScreenOnSwitch() {
        binding.switchKeepScreenOn.isChecked = repository.isKeepScreenOn()
        binding.switchKeepScreenOn.setOnCheckedChangeListener { _, isChecked ->
            repository.setKeepScreenOn(isChecked)
            updateKeepScreenOn(isChecked)
        }
        updateKeepScreenOn(repository.isKeepScreenOn())
    }

    private fun updateKeepScreenOn(enabled: Boolean) {
        val window = window
        if (enabled) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun setupReminderSwitch() {
        binding.switchDailyReminder.isChecked = repository.isReminderEnabled()
        binding.switchDailyReminder.setOnCheckedChangeListener { _, isChecked ->
            repository.setReminderEnabled(isChecked)
            if (isChecked) {
                val hour = repository.getReminderHour()
                val minute = repository.getReminderMinute()
                ReminderScheduler.scheduleReminder(this, hour, minute)
            } else {
                ReminderScheduler.cancelReminder(this)
            }
        }
    }

    private fun setupTimePicker() {
        val savedHour = repository.getReminderHour()
        val savedMinute = repository.getReminderMinute()
        binding.timePicker.text = String.format("%02d:%02d", savedHour, savedMinute)

        binding.timePicker.setOnClickListener {
            val picker = android.app.TimePickerDialog(this) { _, hourOfDay, minute ->
                binding.timePicker.text = String.format("%02d:%02d", hourOfDay, minute)
                repository.setReminderHour(hourOfDay)
                repository.setReminderMinute(minute)
                if (repository.isReminderEnabled()) {
                    ReminderScheduler.scheduleReminder(this, hourOfDay, minute)
                }
            }
            picker.setTitle(getString(R.string.reminder_time_label))
            picker.updateTime(savedHour, savedMinute)
            picker.show()
        }
    }

    private fun setupShareButton() {
        binding.btnShare.setOnClickListener {
            val fullText = getString(R.string.prayer_title) + "\n\n" +
                getString(R.string.prayer_body) + "\n\n" +
                getString(R.string.instructions_title) + "\n" +
                getString(R.string.instructions_body)
            val sendIntent = Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_subject))
                putExtra(Intent.EXTRA_TEXT, fullText)
                type = "text/plain"
            }
            try {
                startActivity(Intent.createChooser(sendIntent, getString(R.string.share_chooser)))
            } catch (e: Exception) {
                Toast.makeText(this, "No se pudo compartir", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1002
                )
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1002 && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            if (repository.isReminderEnabled()) {
                ReminderScheduler.scheduleReminder(
                    this,
                    repository.getReminderHour(),
                    repository.getReminderMinute()
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        prayerPlayer.pause()
        binding.btnPlayPause.text = getString(R.string.btn_play)
    }

    override fun onStop() {
        super.onStop()
        prayerPlayer.stop()
        binding.btnPlayPause.text = getString(R.string.btn_play)
    }

    override fun onDestroy() {
        prayerPlayer.release()
        super.onDestroy()
    }
}
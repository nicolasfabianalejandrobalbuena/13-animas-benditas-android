package com.treceanimasbenditas.app

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.speech.tts.TextToSpeech
import android.widget.ProgressBar
import android.widget.TextView
import java.util.Locale

class PrayerPlayer(
    private val context: Context,
    private val progressBar: ProgressBar?,
    private val currentTimeText: TextView?,
    private val totalTimeText: TextView?,
    private val onStateChange: ((String) -> Unit)?
) {

    private var mediaPlayer: MediaPlayer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsMode = false
    private var isPlaying = false
    private var isPaused = false
    private var ttsText: String? = null
    private var ttsUtteranceId = "prayer_tts"
    private val handler = Handler()
    private var progressRunnable: Runnable? = null
    private var prayerTextResId: Int = 0

    fun initialize(textResId: Int) {
        prayerTextResId = textResId
        stop()
        releaseMediaPlayer()
        releaseTts()

        val audioResId = context.resources.getIdentifier(
            "oracion_13_animas", "raw", context.packageName
        )

        if (audioResId != 0) {
            try {
                mediaPlayer = MediaPlayer.create(context, audioResId)
                if (mediaPlayer != null) {
                    isTtsMode = false
                    setupMediaPlayerListeners()
                    onStateChange?.invoke(context.getString(R.string.audio_ready))
                    return
                }
            } catch (e: Exception) {
            }
        }

        isTtsMode = true
        initTextToSpeech()
    }

    private fun setupMediaPlayerListeners() {
        mediaPlayer?.setOnCompletionListener {
            isPlaying = false
            isPaused = false
            stopProgressUpdates()
            progressBar?.progress = 0
            currentTimeText?.text = "0:00"
            onStateChange?.invoke(context.getString(R.string.audio_stopped))
        }

        mediaPlayer?.setOnErrorListener { _, _, _ ->
            isPlaying = false
            isPaused = false
            stopProgressUpdates()
            onStateChange?.invoke(context.getString(R.string.audio_error))
            initTextToSpeech()
            true
        }
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val langAvailable = textToSpeech?.setLanguage(Locale("es", "ES"))
                    ?: TextToSpeech.LANG_MISSING_DATA
                if (langAvailable == TextToSpeech.LANG_MISSING_DATA ||
                    langAvailable == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    textToSpeech?.setLanguage(Locale.getDefault())
                }
                onStateChange?.invoke(context.getString(R.string.audio_tts_fallback))
            }
        }
    }

    fun play() {
        if (isTtsMode) {
            playTts()
        } else {
            playMediaPlayer()
        }
    }

    private fun playMediaPlayer() {
        try {
            if (isPaused) {
                mediaPlayer?.start()
                isPlaying = true
                startProgressUpdates()
                onStateChange?.invoke(context.getString(R.string.audio_playing))
            } else {
                mediaPlayer?.seekTo(0)
                mediaPlayer?.start()
                isPlaying = true
                isPaused = true
                startProgressUpdates()
                onStateChange?.invoke(context.getString(R.string.audio_playing))
            }
        } catch (e: Exception) {
            onStateChange?.invoke(context.getString(R.string.audio_error))
        }
    }

    private fun playTts() {
        if (textToSpeech == null) {
            initTextToSpeech()
            return
        }
        val fullText = context.resources.getString(prayerTextResId)
        ttsText = fullText
        isPlaying = true
        isPaused = true
        textToSpeech?.speak(
            fullText,
            TextToSpeech.QUEUE_FLUSH,
            null,
            ttsUtteranceId
        )
        onStateChange?.invoke(context.getString(R.string.audio_playing))
        startProgressUpdates()
    }

    fun pause() {
        try {
            if (isTtsMode) {
                textToSpeech?.stop()
            } else {
                mediaPlayer?.pause()
            }
            isPlaying = false
            stopProgressUpdates()
            onStateChange?.invoke(context.getString(R.string.audio_paused))
        } catch (e: Exception) {
        }
    }

    fun stop() {
        try {
            if (isTtsMode) {
                textToSpeech?.stop()
            } else {
                mediaPlayer?.stop()
                mediaPlayer?.seekTo(0)
            }
        } catch (e: Exception) {
        }
        isPlaying = false
        isPaused = false
        stopProgressUpdates()
        progressBar?.progress = 0
        currentTimeText?.text = "0:00"
        onStateChange?.invoke(context.getString(R.string.audio_stopped))
    }

    fun isPlaying(): Boolean = isPlaying

    private fun startProgressUpdates() {
        stopProgressUpdates()
        if (isTtsMode) {
            progressRunnable = object : Runnable {
                override fun run() {
                    if (isPlaying) {
                        val current = progressBar?.progress ?: 0
                        val max = progressBar?.max ?: 100
                        if (current < max) {
                            progressBar?.progress = current + 1
                            val seconds = (current * 60 / max).toInt()
                            currentTimeText?.text = formatTime(seconds)
                            handler.postDelayed(this, 1000)
                        } else {
                            isPlaying = false
                            onStateChange?.invoke(context.getString(R.string.audio_stopped))
                        }
                    }
                }
            }
        } else {
            progressRunnable = object : Runnable {
                override fun run() {
                    if (isPlaying) {
                        mediaPlayer?.let { mp ->
                            progressBar?.max = mp.duration
                            progressBar?.progress = mp.currentPosition
                            currentTimeText?.text = formatTime(mp.currentPosition / 1000)
                            totalTimeText?.text = formatTime(mp.duration / 1000)
                            handler.postDelayed(this, 500)
                        }
                    }
                }
            }
        }
        handler.postDelayed(progressRunnable!!, 500)
    }

    private fun stopProgressUpdates() {
        handler.removeCallbacks(progressRunnable)
        progressRunnable = null
    }

    private fun formatTime(seconds: Int): String {
        val min = seconds / 60
        val sec = seconds % 60
        return "$min:${sec.toString().padStart(2, '0')}"
    }

    private fun releaseMediaPlayer() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (e: Exception) {
        }
        mediaPlayer = null
    }

    private fun releaseTts() {
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (e: Exception) {
        }
        textToSpeech = null
    }

    fun release() {
        stop()
        stopProgressUpdates()
        releaseMediaPlayer()
        releaseTts()
    }
}
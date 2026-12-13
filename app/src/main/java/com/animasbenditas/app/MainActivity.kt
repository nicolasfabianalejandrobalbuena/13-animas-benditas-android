package com.animasbenditas.app

import android.content.Context
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private const val TAG = "AnimasBenditas"
private const val UTTERANCE_ID = "oracion_13_animas"

private val PrayerText = """
    ORACIÓN A LAS 13 ÁNIMAS BENDITAS PARA PETICIONES IMPOSIBLES

    Oh, mis 13 almas benditas,
    Sabidas y entendidas,
    A vosotras vengo a rogar.
    Por el amor de Dios,
    Que atendáis mi petición.

    Mis 13 Almas Benditas,
    Sabidas y entendidas,
    A vosotras os pido,
    Por la sangre que derramó,
    El Sagrado Cuerpo de Jesús
    Que oigas mis peticiones y ores por mí.

    Mi Señor Jesucristo,
    Protégeme con tus brazos.
    Guárdame en tu corazón.
    Que me protejan tus ojos.

    Oh, Dios de bondad,
    Vos, que sois mi abogado,
    En la vida y en la muerte,
    Os ruego que atendáis mi súplica.
    Y me libres de mis males.
    Y me dé suerte en la vida.
    Ocultadme de mis enemigos.
    Que, teniendo ojos, no me vean.
    Y que cuando me presenten,
    Pierdan las fuerzas.
    Y las ganas de causar mal.

    Mis 13 Almas Benditas,
    Sabidas y entendidas,
    Os traigo esta solicitud.
    Esto que resulta imposible para mí.
    Pues sé que vosotras podéis lograrla.
    Por el amor de Dios,
    Orad y alcanzad esta gracia para mí:
    Sanación total a mi primo Agustín y sus familias, abrir sus caminos y el mío en general con mucha fe.
    Y yo decir (Nicolás),
    Vuestra fiel devota,
    Divulgaré esta oración.
    Para que recen por nosotras cientos de personas
    Y podáis llegar al cielo.
    Así sea. Así será.
""".trimIndent()

private class PrayerProgressStore(context: Context) {
    private val preferences = context.getSharedPreferences("prayer_progress", Context.MODE_PRIVATE)

    fun load(): Result<Set<Int>> {
        return try {
            Result.success((1..13).filterTo(mutableSetOf()) { day ->
                preferences.getBoolean("day_$day", false)
            })
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo leer el progreso", exception)
            Result.failure(exception)
        }
    }

    fun setDay(day: Int, prayed: Boolean): Result<Boolean> {
        return try {
            Result.success(preferences.edit().putBoolean("day_$day", prayed).commit())
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo guardar el día $day", exception)
            Result.failure(exception)
        }
    }

    fun reset(): Result<Boolean> {
        return try {
            Result.success(preferences.edit().clear().commit())
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo reiniciar el progreso", exception)
            Result.failure(exception)
        }
    }
}

private class PrayerAudioController(context: Context) {
    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var waitingForTts = false
    private var sourceIsTts = false
    private var estimatedDurationMs = 0

    var isPlaying by mutableStateOf(false)
        private set
    var currentPositionMs by mutableIntStateOf(0)
        private set
    var durationMs by mutableIntStateOf(0)
        private set
    var sourceLabel by mutableStateOf("Audio local disponible al agregar el MP3; se usará voz en español como respaldo.")
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    private val progressUpdater = object : Runnable {
        override fun run() {
            try {
                if (!isPlaying) return
                if (sourceIsTts) {
                    currentPositionMs = (currentPositionMs + 500).coerceAtMost(durationMs)
                } else {
                    currentPositionMs = player?.currentPosition ?: 0
                }
                handler.postDelayed(this, 500)
            } catch (exception: Exception) {
                Log.e(TAG, "No se pudo actualizar el progreso del audio", exception)
                stop()
            }
        }
    }

    fun togglePlayback() {
        if (isPlaying) {
            pause()
        } else {
            start()
        }
    }

    private fun start() {
        errorMessage = null
        try {
            val resourceId = appContext.resources.getIdentifier(
                "oracion_13_animas",
                "raw",
                appContext.packageName
            )
            if (resourceId != 0) {
                val localPlayer = player ?: MediaPlayer.create(appContext, resourceId)?.also {
                    player = it
                    it.setOnCompletionListener {
                        isPlaying = false
                        currentPositionMs = durationMs
                        handler.removeCallbacks(progressUpdater)
                    }
                }
                if (localPlayer != null) {
                    sourceIsTts = false
                    sourceLabel = "Reproduciendo audio local"
                    durationMs = localPlayer.duration.coerceAtLeast(0)
                    localPlayer.start()
                    isPlaying = true
                    handler.removeCallbacks(progressUpdater)
                    handler.post(progressUpdater)
                    return
                }
            }
            sourceIsTts = true
            sourceLabel = "Voz en español (respaldo sin MP3)"
            startTextToSpeech()
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo iniciar el audio", exception)
            errorMessage = "No se pudo iniciar la reproducción. Comprueba que haya un motor de voz en español instalado."
            isPlaying = false
        }
    }

    private fun startTextToSpeech() {
        try {
            val existing = textToSpeech
            if (existing != null && ttsReady) {
                speakPrayer(existing)
                return
            }
            waitingForTts = true
            if (existing == null) {
                textToSpeech = TextToSpeech(appContext) { status ->
                    try {
                        val engine = textToSpeech
                        if (status == TextToSpeech.SUCCESS && engine != null) {
                            ttsReady = true
                            if (waitingForTts) speakPrayer(engine)
                        } else {
                            waitingForTts = false
                            errorMessage = "El motor de voz en español no está disponible en este dispositivo."
                        }
                    } catch (exception: Exception) {
                        Log.e(TAG, "Error al preparar la voz", exception)
                        waitingForTts = false
                        errorMessage = "No se pudo preparar la lectura en voz alta."
                    }
                }
            }
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo crear TextToSpeech", exception)
            waitingForTts = false
            errorMessage = "No se pudo iniciar la lectura en voz alta."
        }
    }

    private fun speakPrayer(engine: TextToSpeech) {
        try {
            waitingForTts = false
            val languageResult = engine.setLanguage(Locale("es", "ES"))
            if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                languageResult == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                errorMessage = "Instala los datos de voz en español para escuchar la oración sin conexión."
                return
            }
            val offlineSpanishVoice = engine.voices.firstOrNull {
                it.locale.language == "es" && !it.isNetworkConnectionRequired
            }
            if (offlineSpanishVoice == null) {
                errorMessage = "Instala una voz de español sin conexión para escuchar la oración."
                return
            }
            engine.voice = offlineSpanishVoice
            engine.setSpeechRate(0.9f)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    handler.post {
                        isPlaying = true
                        currentPositionMs = 0
                        durationMs = estimatedDurationMs
                        handler.removeCallbacks(progressUpdater)
                        handler.post(progressUpdater)
                    }
                }

                override fun onDone(utteranceId: String?) {
                    handler.post {
                        isPlaying = false
                        currentPositionMs = durationMs
                        handler.removeCallbacks(progressUpdater)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    handler.post {
                        isPlaying = false
                        handler.removeCallbacks(progressUpdater)
                        errorMessage = "La lectura en voz alta no pudo completarse."
                    }
                }
            })
            estimatedDurationMs = ((PrayerText.length / 14.0) * 1000).toInt().coerceAtLeast(1)
            durationMs = estimatedDurationMs
            currentPositionMs = 0
            val result = engine.speak(PrayerText, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
            if (result == TextToSpeech.ERROR) {
                errorMessage = "El motor de voz rechazó la oración."
            }
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo leer la oración", exception)
            errorMessage = "No se pudo leer la oración en voz alta."
        }
    }

    fun pause() {
        try {
            if (sourceIsTts) {
                textToSpeech?.stop()
            } else {
                player?.pause()
            }
            isPlaying = false
            handler.removeCallbacks(progressUpdater)
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo pausar el audio", exception)
            errorMessage = "No se pudo pausar la reproducción."
        }
    }

    fun stop() {
        try {
            if (sourceIsTts) {
                textToSpeech?.stop()
            } else {
                player?.pause()
                player?.seekTo(0)
            }
            isPlaying = false
            currentPositionMs = 0
            handler.removeCallbacks(progressUpdater)
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo detener el audio", exception)
            errorMessage = "No se pudo detener la reproducción."
        }
    }

    fun onPause() {
        pause()
    }

    fun onStop() {
        try {
            releasePlayer()
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo liberar el reproductor al detener la actividad", exception)
        }
    }

    fun onDestroy() {
        try {
            stop()
            releasePlayer()
            textToSpeech?.shutdown()
            textToSpeech = null
            ttsReady = false
        } catch (exception: Exception) {
            Log.e(TAG, "No se pudo liberar el audio", exception)
        }
    }

    private fun releasePlayer() {
        player?.setOnCompletionListener(null)
        player?.release()
        player = null
        durationMs = 0
        currentPositionMs = 0
        isPlaying = false
        handler.removeCallbacks(progressUpdater)
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var audioController: PrayerAudioController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audioController = PrayerAudioController(applicationContext)
        setContent {
            AnimasBenditasTheme {
                PrayerScreen(audioController)
            }
        }
    }

    override fun onPause() {
        audioController.onPause()
        super.onPause()
    }

    override fun onStop() {
        audioController.onStop()
        super.onStop()
    }

    override fun onDestroy() {
        audioController.onDestroy()
        super.onDestroy()
    }
}

@Composable
private fun AnimasBenditasTheme(content: @Composable () -> Unit) {
    val parchment = Color(0xFFFFF9F0)
    val wine = Color(0xFF632E37)
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = wine,
            onPrimary = Color.White,
            secondary = Color(0xFFD09A39),
            background = parchment,
            surface = Color(0xFFFFFDF9),
            onSurface = Color(0xFF30251F)
        ),
        content = content
    )
}

@Composable
private fun PrayerScreen(audio: PrayerAudioController) {
    val context = LocalContext.current
    val store = remember { PrayerProgressStore(context.applicationContext) }
    val initialProgress = remember { store.load() }
    var prayedDays by remember { mutableStateOf(initialProgress.getOrDefault(emptySet())) }
    var storageError by remember {
        mutableStateOf(if (initialProgress.isFailure) "No se pudo leer el progreso guardado." else null)
    }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var prayerFontSize by rememberSaveable { mutableFloatStateOf(20f) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = "13 Ánimas Benditas",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Oración para peticiones imposibles",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        AudioCard(audio)

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "La oración",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tamaño de letra", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.size(8.dp))
                    OutlinedButton(
                        onClick = { prayerFontSize = (prayerFontSize - 2f).coerceAtLeast(16f) },
                        modifier = Modifier.size(44.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) { Text("A−") }
                    Spacer(Modifier.size(6.dp))
                    OutlinedButton(
                        onClick = { prayerFontSize = (prayerFontSize + 2f).coerceAtMost(30f) },
                        modifier = Modifier.size(44.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) { Text("A+") }
                }
                Text(
                    text = PrayerText,
                    fontSize = prayerFontSize.sp,
                    lineHeight = (prayerFontSize * 1.55f).sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF6EFE4))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "INDICACIONES DEL REZO:",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text("• Rezar 13 Padrenuestros y 13 Avemarías durante 13 días consecutivos.")
                Text("• Para ayudar a las ánimas benditas, se puede encender una vela blanca para darles luz.")
                Text("• Una vez conseguida la petición, se publica una nota de agradecimiento y se propaga la oración a quien más la necesite.")
            }
        }

        ProgressSection(
            prayedDays = prayedDays,
            storageError = storageError,
            onToggleDay = { day ->
                val nextValue = day !in prayedDays
                val result = store.setDay(day, nextValue)
                if (result.getOrNull() == true) {
                    prayedDays = prayedDays.toMutableSet().apply {
                        if (nextValue) add(day) else remove(day)
                    }
                    storageError = null
                } else {
                    result.exceptionOrNull()?.let { Log.e(TAG, "No se pudo guardar el día $day", it) }
                    storageError = "No se pudo guardar el cambio. Inténtalo de nuevo."
                }
            },
            onReset = { showResetDialog = true }
        )
        Spacer(Modifier.height(8.dp))
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reiniciar los 13 días") },
            text = { Text("¿Estás seguro de reiniciar el conteo?") },
            confirmButton = {
                TextButton(onClick = {
                    val result = store.reset()
                    if (result.getOrNull() == true) {
                        prayedDays = emptySet()
                        storageError = null
                    } else {
                        result.exceptionOrNull()?.let { Log.e(TAG, "No se pudo reiniciar el progreso", it) }
                        storageError = "No se pudo reiniciar el conteo."
                    }
                    showResetDialog = false
                }) { Text("Reiniciar") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun AudioCard(audio: PrayerAudioController) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF6EFE4))) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Escuchar la oración", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(audio.sourceLabel, style = MaterialTheme.typography.bodySmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = audio::togglePlayback,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text(if (audio.isPlaying) "Pausar" else "Reproducir") }
                OutlinedButton(onClick = audio::stop, modifier = Modifier.weight(1f)) {
                    Text("Detener")
                }
            }
            LinearProgressIndicator(
                progress = {
                    if (audio.durationMs > 0) {
                    (audio.currentPositionMs.toFloat() / audio.durationMs).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatTime(audio.currentPositionMs), style = MaterialTheme.typography.labelSmall)
                Text(formatTime(audio.durationMs), style = MaterialTheme.typography.labelSmall)
            }
            audio.errorMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ProgressSection(
    prayedDays: Set<Int>,
    storageError: String?,
    onToggleDay: (Int) -> Unit,
    onReset: () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Progreso de los 13 días", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Días rezados: ${prayedDays.size} / 13", style = MaterialTheme.typography.titleMedium)
            (1..13 step 4).forEach { start ->
                val end = (start + 3).coerceAtMost(13)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (start..end).forEach { day ->
                        if (day in prayedDays) {
                            Button(
                                onClick = { onToggleDay(day) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Día $day") }
                        } else {
                            OutlinedButton(
                                onClick = { onToggleDay(day) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Día $day") }
                        }
                    }
                    repeat(4 - (end - start + 1)) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            storageError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onReset) { Text("Reiniciar los 13 días") }
        }
    }
}

private fun formatTime(milliseconds: Int): String {
    val totalSeconds = (milliseconds / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

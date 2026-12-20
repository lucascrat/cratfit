package com.fitcrat.app.run

import com.fitcrat.app.i18n.tr
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.Looper
import android.speech.tts.TextToSpeech
import java.util.Locale
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.fitcrat.app.FitCratApp
import com.fitcrat.app.MainActivity
import com.fitcrat.app.R
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.location.LocationRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Serviço em primeiro plano: mantém o GPS e o cronômetro rodando com a tela apagada
 * ou o app em segundo plano. O estado fica no RunTracker.
 */
class RunTrackingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val client by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private val tracker get() = (application as FitCratApp).container.runTracker
    private val prefs get() = (application as FitCratApp).container.records
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var loop: kotlinx.coroutines.Job? = null

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (l in result.locations) {
                tracker.onLocation(
                    RoutePoint(
                        lat = l.latitude,
                        lng = l.longitude,
                        timestamp = l.time,
                        speed = if (l.hasSpeed()) l.speed.toDouble() else null,
                        altitude = if (l.hasAltitude()) l.altitude else null,
                        accuracy = if (l.hasAccuracy()) l.accuracy else null,
                    )
                )
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannel()
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(tr("Gravando atividade…")),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
        )
        if (loop?.isActive == true) return START_NOT_STICKY // já gravando (ex.: retomou uma pausa)
        if (!startLocationUpdates()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (prefs.voiceCues && tts == null) {
            tts = TextToSpeech(this) { status ->
                ttsReady = status == TextToSpeech.SUCCESS && tts?.let { com.fitcrat.app.voice.VoiceService.configure(it, this) } == true
                if (ttsReady) waiting?.let { waiting = null; speak(it) }
            }
        }
        val guide = (application as FitCratApp).container.coach.guide
        loop = scope.launch {
            var n = 0
            var announced = tracker.state.value.splits.size
            var wasAutoPaused = false
            // começo do treino guiado: diz a primeira etapa
            guide.state.value?.takeIf { it.runId == tracker.state.value.id && it.index == 0 && tracker.state.value.elapsedSec < 3 }
                ?.let { speak(tr("Treino de hoje: {0}. ", it.session.type.label) + com.fitcrat.app.run.coach.CoachText.say(it.session.steps.first())) }
            while (isActive) {
                delay(1000)
                tracker.tick()
                val s = tracker.state.value
                if (!s.isActive) { stopSelf(); break }
                if (s.splits.size > announced) {
                    announced = s.splits.size
                    // no treino guiado com etapas, a voz é só a do treinador
                    if (guide.state.value?.takeIf { it.runId == s.id && it.session.steps.size > 1 } == null) speak(VoiceCues.split(s))
                }
                if (s.phase == RunPhase.Running) guide.onTick(s).forEach(::speak)
                if (s.autoPaused != wasAutoPaused) {
                    wasAutoPaused = s.autoPaused
                    speak(if (s.autoPaused) tr("Pausa automática") else tr("Retomando"))
                }
                if (++n % 5 == 0) updateNotification(s)
            }
        }
        return START_NOT_STICKY
    }

    private fun startLocationUpdates(): Boolean {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return false
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .build()
        return try {
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun updateNotification(s: RunState) {
        val text = "%.2f km • %s".format(s.distanceM / 1000.0, RunMath.formatDuration(s.elapsedSec)) +
            when { s.phase == RunPhase.Paused -> tr(" (pausado)"); s.autoPaused -> tr(" (pausa automática)"); else -> "" }
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("FitCrat")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .build()
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, tr("Atividade em andamento"), NotificationManager.IMPORTANCE_LOW)
        )
    }

    private var waiting: String? = null

    private fun speak(text: String) {
        if (!prefs.voiceCues) return
        if (ttsReady) tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "cue") else waiting = text // a voz demora a ligar: guarda a última frase
    }

    override fun onDestroy() {
        tts?.shutdown()
        tts = null
        client.removeLocationUpdates(callback)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "run_tracking"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, RunTrackingService::class.java))
        }
    }
}

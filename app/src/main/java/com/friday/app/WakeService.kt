package com.friday.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.speech.tts.TextToSpeech
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.util.Locale

class WakeService : Service(), RecognitionListener {

    private var speechService: SpeechService? = null
    private var tts: TextToSpeech? = null
    private var lastHit = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel("friday", "Friday", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val n = buildNotification("Friday sun raha hai...")
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(1, n)
        }

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
        }

        StorageService.unpack(this, "model", "model",
            { model: Model ->
                val rec = Recognizer(model, 16000.0f, "[\"hey friday\", \"friday\", \"[unk]\"]")
                speechService = SpeechService(rec, 16000.0f)
                speechService?.startListening(this)
            },
            { e -> updateNotification("Model error: " + e.message) }
        )
    }

    private fun buildNotification(text: String): Notification {
        val b = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, "friday") else Notification.Builder(this)
        return b.setContentTitle("Friday")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java).notify(1, buildNotification(text))
    }

    private fun check(json: String, key: String) {
        val text = JSONObject(json).optString(key, "")
        if (text.contains("friday")) {
            val now = System.currentTimeMillis()
            if (now - lastHit > 3000) {
                lastHit = now
                updateNotification("Haan sir?")
                tts?.speak("Haan sir?", TextToSpeech.QUEUE_FLUSH, null, "wake")
            }
        }
    }

    override fun onPartialResult(hypothesis: String) = check(hypothesis, "partial")
    override fun onResult(hypothesis: String) = check(hypothesis, "text")
    override fun onFinalResult(hypothesis: String) {}
    override fun onError(e: Exception) { updateNotification("Error: " + e.message) }
    override fun onTimeout() {}

    override fun onDestroy() {
        speechService?.stop()
        speechService?.shutdown()
        tts?.shutdown()
        super.onDestroy()
    }
}

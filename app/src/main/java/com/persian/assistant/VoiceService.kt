package com.persian.assistant

import android.app.*
import android.content.*
import android.media.AudioManager
import android.os.*
import org.json.JSONObject
import org.vosk.*
import org.vosk.android.*

class VoiceService : Service(), RecognitionListener {
    private var speechService: SpeechService? = null
    private var cpuLock: PowerManager.WakeLock? = null

    private fun log(msg: String) {
        sendBroadcast(Intent("APP_LOG").putExtra("msg", msg))
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        log("در حال آماده‌سازی مدل فارسی...")
        startNotif()
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        cpuLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "App:CPU")
        cpuLock?.acquire()
        TtsHelper.init(this)
        StorageService.unpack(this, "model-fa", "model", { model ->
            val g = "[\"بیدار شو\",\"گوشی روشن\",\"صدا زیاد\",\"صدا کم\",\"عکس بگیر\",\"اسکرین شات\",\"[unk]\"]"
            val rec = Recognizer(model, 16000.0f, g)
            speechService = SpeechService(rec, 16000.0f)
            speechService?.startListening(this)
            log("فعال شد! در حال گوش دادن...")
            TtsHelper.speak(this, "دستیار صوتی فعال شد")
        }, { e -> log("خطا در مدل: ${e.message}") })
        return START_STICKY
    }
    override fun onResult(h: String?) {
        val t = JSONObject(h ?: return).optString("text")
        if (t.isBlank()) return
        log("شنیده شد: $t")
        when {
            "بیدار شو" in t || "گوشی روشن" in t -> wakeScreen()
            "صدا زیاد" in t -> changeVol(AudioManager.ADJUST_RAISE, "صدا زیاد شد")
            "صدا کم" in t -> changeVol(AudioManager.ADJUST_LOWER, "صدا کم شد")
            "عکس بگیر" in t || "اسکرین شات" in t -> {
                AccService.instance?.takeShot()
                TtsHelper.speak(this, "اسکرین شات گرفته شد")
            }
        }
    }

    private fun wakeScreen() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        @Suppress("DEPRECATION")
        val wl = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "App:Screen")
        wl.acquire(5000); wl.release()
        TtsHelper.speak(this, "بله، در خدمتم")
    }

    private fun changeVol(dir: Int, msg: String) {
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, 0)
        TtsHelper.speak(this, msg)
    }
    private fun startNotif() {
        val chId = "voice_ch"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(chId, "Voice", NotificationManager.IMPORTANCE_LOW))
        val notif = Notification.Builder(this, chId).setContentTitle("دستیار صوتی فعال است").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        startForeground(1, notif)
    }
    override fun onPartialResult(h: String?) {}
    override fun onFinalResult(h: String?) {}
    override fun onError(e: Exception?) { log("خطای صدا: ${e?.message}") }
    override fun onTimeout() {}
    override fun onBind(i: Intent?) = null
    override fun onDestroy() {
        speechService?.stop(); cpuLock?.release(); super.onDestroy()
    }
}

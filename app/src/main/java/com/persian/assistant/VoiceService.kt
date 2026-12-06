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
    private var lastCmdTime = 0L
    private var awakeUntil = 0L

    private fun log(msg: String) {
        sendBroadcast(Intent("APP_LOG").putExtra("msg", msg))
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (speechService != null) return START_STICKY
        log("در حال آماده‌سازی مدل فارسی...")
        startNotif()
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        cpuLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "App:CPU")
        cpuLock?.acquire()
        TtsHelper.init(this)
        StorageService.unpack(this, "model-fa", "model", { model ->
            val g = "[\"رها\",\"بیدار شو\",\"روشن شو\",\"صدا زیاد\",\"صدا کم\",\"اسکرین شات\",\"سلام\",\"خوبی\",\"بله\",\"نه\",\"چطور\",\"امروز\",\"گوشی\",\"[unk]\"]"
            val rec = Recognizer(model, 16000.0f, g)
            speechService = SpeechService(rec, 16000.0f)
            speechService?.startListening(this)
            log("فعال شد! بگو: رها...")
            TtsHelper.speak(this, "رها آماده است")
        }, { e -> log("خطا در مدل: ${e.message}") })
        return START_STICKY
    }
    override fun onResult(h: String?) {
        if (TtsHelper.isSpeaking) return
        val now = System.currentTimeMillis()
        if (now - lastCmdTime < 2000) return
        val t = JSONObject(h ?: return).optString("text").trim()
        if (t.isBlank() || t == "[unk]") return
        log("شنیده شد: $t")

        val hasRaha = t.contains("رها")
        val cmd = t.replace("رها", "").trim()

        if (hasRaha && cmd.isBlank()) {
            awakeUntil = now + 6000
            lastCmdTime = now
            TtsHelper.speak(this, "جانم")
            return
        }

        if (!hasRaha && now > awakeUntil) return

        when {
            cmd == "بیدار شو" || cmd == "روشن شو" -> {
                awakeUntil = 0; lastCmdTime = now; wakeScreen()
            }
            cmd == "صدا زیاد" -> {
                awakeUntil = 0; lastCmdTime = now; changeVol(AudioManager.ADJUST_RAISE, "صدا زیاد شد")
            }
            cmd == "صدا کم" -> {
                awakeUntil = 0; lastCmdTime = now; changeVol(AudioManager.ADJUST_LOWER, "صدا کم شد")
            }
            cmd == "اسکرین شات" -> {
                awakeUntil = 0; lastCmdTime = now
                AccService.instance?.takeShot()
                TtsHelper.speak(this, "انجام شد")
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
        val notif = Notification.Builder(this, chId).setContentTitle("دستیار صوتی رها فعال است").setSmallIcon(android.R.drawable.ic_btn_speak_now).build()
        startForeground(1, notif)
    }
    override fun onPartialResult(h: String?) {}
    override fun onFinalResult(h: String?) {}
    override fun onError(e: Exception?) {}
    override fun onTimeout() {}
    override fun onBind(i: Intent?) = null
    override fun onDestroy() {
        speechService?.stop(); cpuLock?.release(); super.onDestroy()
    }
}

package com.persian.assistant
import android.app.*
import android.content.*
import android.os.*
import org.json.JSONObject
import org.vosk.*
import org.vosk.android.*

class VoiceService : Service(), RecognitionListener {
    private var speechService: SpeechService? = null
    private var cpuLock: PowerManager.WakeLock? = null
    private var lastCmdTime = 0L; private var awakeUntil = 0L
    private fun log(m: String) { sendBroadcast(Intent("APP_LOG").putExtra("msg", m)) }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (speechService != null) return START_STICKY
        log("در حال ساخت موتور اختصاصی آفلاین...")
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("voice_ch", "موتور آفلاین رها", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, "voice_ch").setContentTitle("موتور آفلاین رها فعال است").setSmallIcon(android.R.drawable.ic_btn_speak_now).build())
        cpuLock = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "App:CPU").apply { acquire() }
        TtsHelper.init(this); TtsHelper.onSpeakingStateChanged = { speechService?.setPause(it) }
        StorageService.unpack(this, "model-fa", "model", { model ->
            val rec = Recognizer(model, 16000.0f, OfflineAssistantCore.buildCustomGrammarJson(this))
            speechService = SpeechService(rec, 16000.0f); speechService?.startListening(this)
            log("✅ موتور اختصاصی آفلاین فعال شد!"); TtsHelper.speak(this, "موتور اختصاصی آفلاین آماده است.")
        }, { e -> log("خطا: ${e.message}") })
        return START_STICKY
    }
    override fun onPartialResult(h: String?) {
        if (TtsHelper.isSpeaking || h.isNullOrBlank()) return
        val p = JSONObject(h).optString("partial").replace("[unk]", "").trim(); if (p.isNotBlank()) log("شنیدن: $p")
    }
    override fun onResult(h: String?) {
        if (TtsHelper.isSpeaking || h.isNullOrBlank()) return
        val now = System.currentTimeMillis(); if (now - lastCmdTime < 1200) return
        val raw = JSONObject(h).optString("text").replace("[unk]", "").replace(Regex("\\s+"), " ").trim(); if (raw.isBlank()) return
        log("شنیده شد: $raw")
        val norm = OfflineAssistantCore.normalizePersian(raw)
        val hasWake = norm.contains("رها") || norm.contains("اراد") || norm.contains("دستیار")
        val cmd = norm.replaceFirst("رها","").replaceFirst("اراد","").replaceFirst("دستیار","").trim()
        if (hasWake && cmd.isBlank()) { awakeUntil = now + 7000; lastCmdTime = now; TtsHelper.speak(this, "جانم"); return }
        if (!hasWake && now > awakeUntil && !OfflineAssistantCore.isActionKeyword(norm)) return
        awakeUntil = 0; lastCmdTime = now
        val reply = OfflineAssistantCore.executeCommand(this, cmd); log("پاسخ: $reply"); TtsHelper.speak(this, reply)
    }
    override fun onFinalResult(h: String?) { onResult(h) }
    override fun onError(e: Exception?) {}
    override fun onTimeout() {}
    override fun onBind(i: Intent?) = null
    override fun onDestroy() { TtsHelper.onSpeakingStateChanged = null; speechService?.stop(); cpuLock?.release(); super.onDestroy() }
}

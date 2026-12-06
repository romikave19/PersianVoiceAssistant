package com.persian.assistant
import android.content.Context
import android.net.Uri
import android.provider.ContactsContract.PhoneLookup
import android.speech.tts.*
import java.util.Locale

object TtsHelper {
    private var tts: TextToSpeech? = null
    @Volatile var isSpeaking = false
    var onSpeakingStateChanged: ((Boolean) -> Unit)? = null

    fun init(c: Context) {
        if (tts != null) return
        tts = TextToSpeech(c.applicationContext) { st ->
            if (st == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale("fa"))
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts?.language = Locale.getDefault()
                tts?.setSpeechRate(0.95f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) { isSpeaking = true; onSpeakingStateChanged?.invoke(true) }
                    override fun onDone(id: String?) { isSpeaking = false; onSpeakingStateChanged?.invoke(false) }
                    override fun onError(id: String?) { isSpeaking = false; onSpeakingStateChanged?.invoke(false) }
                })
            }
        }
    }

    fun speak(c: Context, t: String) {
        init(c); isSpeaking = true; onSpeakingStateChanged?.invoke(true)
        tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "RAHA_TTS")
    }

    fun getName(c: Context, n: String?): String {
        if (n.isNullOrBlank()) return "ناشناس"
        return try {
            c.contentResolver.query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(n)), arrayOf(PhoneLookup.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else n
            } ?: n
        } catch (_: Exception) { n }
    }
}

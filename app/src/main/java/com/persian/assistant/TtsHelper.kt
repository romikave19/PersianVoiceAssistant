package com.persian.assistant
import android.content.*
import android.net.Uri
import android.provider.ContactsContract.PhoneLookup
import android.speech.tts.TextToSpeech
import java.util.Locale

object TtsHelper {
    private var tts: TextToSpeech? = null
    fun init(c: Context) {
        if (tts != null) return
        tts = TextToSpeech(c.applicationContext) {
            if (it == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale("fa"))
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED)
                    tts?.language = Locale.getDefault()
            }
        }
    }
    fun speak(c: Context, t: String) {
        init(c)
        tts?.speak(t, TextToSpeech.QUEUE_ADD, null, "m")
    }
    fun getName(c: Context, n: String?): String {
        if (n.isNullOrBlank()) return "ناشناس"
        return try {
            val u = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(n))
            val p = arrayOf(PhoneLookup.DISPLAY_NAME)
            c.contentResolver.query(u, p, null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else n
            } ?: n
        } catch (e: Exception) { n }
    }
}

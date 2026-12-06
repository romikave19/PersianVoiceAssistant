package com.persian.assistant

import android.content.*
import android.provider.Telephony
import android.telephony.TelephonyManager

class SmsCallReceiver : BroadcastReceiver() {
    companion object { private var lastState = "" }
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            if (msgs.isNotEmpty()) {
                val sender = TtsHelper.getName(ctx, msgs[0].originatingAddress)
                val body = msgs.joinToString("") { it.messageBody ?: "" }
                TtsHelper.speak(ctx, "پیامک جدید از $sender. متن پیام: $body")
            }
        }
        else if (intent.action == TelephonyManager.ACTION_PHONE_STATE_CHANGED) {
            val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: ""
            if (state == TelephonyManager.EXTRA_STATE_RINGING && lastState != state) {
                val num = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                val caller = TtsHelper.getName(ctx, num)
                TtsHelper.speak(ctx, "تماس ورودی از $caller")
            }
            lastState = state
        }
    }
}

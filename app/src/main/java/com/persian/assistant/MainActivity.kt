package com.persian.assistant

import android.Manifest
import android.content.Intent
import android.os.*
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val perms = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_SMS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_CONTACTS
        )
        ActivityCompat.requestPermissions(this, perms, 1)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 100, 50, 50)
        }
        val btnStart = Button(this).apply {
            text = "۱. شروع دستیار صوتی آفلاین"
            setOnClickListener {
                startForegroundService(Intent(this@MainActivity, VoiceService::class.java))
            }
        }
        val btnAcc = Button(this).apply {
            text = "۲. فعال‌سازی دسترسی اسکرین‌شات"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        layout.addView(btnStart)
        layout.addView(btnAcc)
        setContentView(layout)
    }
}

package com.persian.assistant

import android.Manifest
import android.content.*
import android.os.*
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {
    private lateinit var tvStatus: TextView
    private val rx = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            tvStatus.text = i?.getStringExtra("msg") ?: ""
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val perms = mutableListOf(
            Manifest.permission.RECORD_AUDIO, Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_SMS, Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS
        )
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        ActivityCompat.requestPermissions(this, perms.toTypedArray(), 1)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 80, 50, 50)
        }
        tvStatus = TextView(this).apply {
            text = "وضعیت: آماده برای شروع"
            textSize = 18f
            setPadding(0, 0, 0, 40)
        }
        val btnStart = Button(this).apply {
            text = "۱. شروع دستیار صوتی آفلاین"
            setOnClickListener {
                tvStatus.text = "در حال استارت سرویس..."
                startForegroundService(Intent(this@MainActivity, VoiceService::class.java))
            }
        }
        val btnAcc = Button(this).apply {
            text = "۲. فعال‌سازی دسترسی اسکرین‌شات"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        layout.addView(tvStatus); layout.addView(btnStart); layout.addView(btnAcc)
        setContentView(layout)
        registerReceiver(rx, IntentFilter("APP_LOG"), RECEIVER_EXPORTED)
    }
    override fun onDestroy() { unregisterReceiver(rx); super.onDestroy() }
}

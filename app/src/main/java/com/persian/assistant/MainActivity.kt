package com.persian.assistant
import android.Manifest
import android.content.*
import android.graphics.Color
import android.os.*
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat

class MainActivity : AppCompatActivity() {
    private lateinit var tvStatus: TextView
    private val rx = object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) { tvStatus.text = i?.getStringExtra("msg") ?: "" } }
    override fun onCreate(b: Bundle?) {
        super.onCreate(b); reqPerms()
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(45, 70, 45, 50); setBackgroundColor(Color.parseColor("#0F172A")) }
        tvStatus = TextView(this).apply { text = "وضعیت: آماده برای شروع موتور آفلاین"; textSize = 18f; setTextColor(Color.WHITE); setPadding(20, 20, 20, 30) }
        val b1 = Button(this).apply { text = "۱. شروع موتور اختصاصی آفلاین"; setOnClickListener { tvStatus.text = "در حال استارت..."; startForegroundService(Intent(this@MainActivity, VoiceService::class.java)) } }
        val b2 = Button(this).apply { text = "۲. تایید مجوزهای تماس، پیامک و مخاطبین"; setOnClickListener { reqPerms() } }
        val b3 = Button(this).apply { text = "۳. تنظیمات دسترسی‌پذیری"; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } }
        val guide = TextView(this).apply { text = "\nدستورات آفلاین:\n• به [نام] زنگ بزن / تماس با شماره...\n• به [نام] پیام بده سلام خوبی\n• پیام‌های جدید را بخوان\n• ساعت چنده؟\n• [نام] را مسدود کن / آزاد کن\n• ذخیره مخاطب [نام] با شماره ...\n• تماس ورودی: جواب بده / رد کن / ساکت / بلندگو"; textSize = 14f; setTextColor(Color.parseColor("#CBD5E1")); setPadding(10, 25, 10, 10) }
        layout.addView(tvStatus); layout.addView(b1); layout.addView(b2); layout.addView(b3); layout.addView(guide); setContentView(layout)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(rx, IntentFilter("APP_LOG"), RECEIVER_EXPORTED) else @Suppress("DEPRECATION") registerReceiver(rx, IntentFilter("APP_LOG"))
    }
    private fun reqPerms() {
        val p = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS, Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS)
        if (Build.VERSION.SDK_INT >= 26) p.add(Manifest.permission.ANSWER_PHONE_CALLS)
        if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
        ActivityCompat.requestPermissions(this, p.toTypedArray(), 1)
    }
    override fun onDestroy() { unregisterReceiver(rx); super.onDestroy() }
}

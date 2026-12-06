package com.persian.assistant
import android.Manifest
import android.annotation.SuppressLint
import android.content.*
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.*
import android.telecom.TelecomManager
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import org.json.JSONArray
import java.util.Calendar

object OfflineAssistantCore {
    fun normalizePersian(t: String) = t.replace('ي', 'ی').replace('ك', 'ک').replace('آ', 'ا').replace("‌", " ").replace(Regex("\\s+"), " ").trim()

    fun buildCustomGrammarJson(ctx: Context): String {
        val phrases = LinkedHashSet<String>()
        phrases.addAll(listOf("رها","آراد","دستیار","ساعت","چنده","الان","زنگ","بزن","به","تماس","بگیر","با","شماره","پیام","پیامک","بده","بفرست","بخوان","بخون","جدید","آخرین","را","رو","بگو","سلام","خوبی","کجایی","کار","دارم","فوری","مهم","بله","نه","باشه","ممنون","مسدود","کن","بلاک","آزاد","رفع","مسدودی","قبلی","ذخیره","مخاطب","ثبت","پاسخ","جواب","وصل","رد","قطع","ساکت","سایلنت","بلندگو","اسپیکر","روشن","خاموش","صفر","یک","دو","سه","چهار","پنج","شش","هفت","هشت","نه","مادر","پدر","مامان","بابا","همسر","داداش","آبجی","خانه","[unk]"))
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            try {
                ctx.contentResolver.query(ContactsContract.Contacts.CONTENT_URI, arrayOf(ContactsContract.Contacts.DISPLAY_NAME), null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME); var cnt = 0
                    while (c.moveToNext() && cnt < 450) {
                        val clean = (c.getString(idx) ?: "").replace(Regex("[^\\p{L}\\s]"), "").trim()
                        if (clean.length >= 2) { phrases.add(clean); clean.split(" ").forEach { if (it.length >= 2) phrases.add(it) }; cnt++ }
                    }
                }
            } catch (_: Exception) {}
        }
        return JSONArray().apply { phrases.forEach { put(it) } }.toString()
    }

    fun isActionKeyword(raw: String): Boolean {
        val cmd = normalizePersian(raw)
        return listOf("ساعت","زنگ بزن","تماس","شماره بگیر","پیام","پیامک","پاسخ","جواب","وصل کن","رد کن","قطع کن","ساکت","سایلنت","بلندگو","اسپیکر","مسدود","بلاک","ازاد کن","رفع مسدود","ذخیره","ثبت مخاطب").any { cmd.contains(it) }
    }
    fun executeCommand(ctx: Context, rawSpeech: String): String {
        val cmd = normalizePersian(rawSpeech)
        val spk = cmd.contains("بلندگو") || cmd.contains("اسپیکر")
        return when {
            cmd.contains("ساعت") -> {
                val cal = Calendar.getInstance(); val h = cal.get(Calendar.HOUR_OF_DAY); val m = cal.get(Calendar.MINUTE)
                if (m == 0) "ساعت الان $h است." else "ساعت الان $h و $m دقیقه است."
            }
            cmd.contains("پاسخ") || cmd.contains("جواب") || cmd.contains("وصل کن") -> answerIncomingCall(ctx, spk)
            spk && !cmd.contains("زنگ") && !cmd.contains("تماس") -> setSpeaker(ctx, !(cmd.contains("خاموش") || cmd.contains("ببند") || cmd.contains("قطع")))
            cmd.contains("رد کن") || cmd.contains("قطع کن") -> rejectOrEndCall(ctx)
            cmd.contains("ساکت") || cmd.contains("سایلنت") || cmd.contains("بی صدا") -> silenceIncomingCall(ctx)
            cmd.contains("رفع مسدود") || cmd.contains("ازاد کن") || cmd.contains("انبلاک") -> {
                val num = extractPhoneNumber(cmd)
                if (num.length >= 4) unblockNumber(ctx, num) else {
                    val name = cmd.replace("رفع مسدودی","").replace("ازاد کن","").replace("انبلاک کن","").replace("انبلاک","").replace("مخاطب","").replace("شماره","").replace("را","").replace("رو","").trim()
                    findContact(ctx, name)?.let { unblockNumber(ctx, it.second); "مخاطب ${it.first} از مسدودی خارج شد." } ?: "مخاطب $name پیدا نشد."
                }
            }
            cmd.contains("مسدود") || cmd.contains("بلاک") -> {
                val num = extractPhoneNumber(cmd)
                if (num.length >= 4) blockNumber(ctx, num)
                else if (cmd.contains("اخرین") || cmd.contains("قبلی")) getLastCallNumber(ctx)?.let { blockNumber(ctx, it) } ?: "آخرین تماس پیدا نشد."
                else {
                    val name = cmd.replace("مسدود کن","").replace("بلاک کن","").replace("مسدود","").replace("بلاک","").replace("مخاطب","").replace("شماره","").replace("را","").replace("رو","").trim()
                    findContact(ctx, name)?.let { blockNumber(ctx, it.second); "مخاطب ${it.first} مسدود شد." } ?: "مخاطب $name پیدا نشد."
                }
            }
            cmd.contains("ذخیره") || cmd.contains("ثبت مخاطب") -> {
                val num = extractPhoneNumber(cmd)
                val name = cmd.replace("ذخیره مخاطب","").replace("ذخیره","").replace("ثبت مخاطب","").replace("با شماره","").replace("شماره","").replace(Regex("[0-9۰-۹+\\s]+")," ").trim()
                if (name.isNotEmpty() && num.length >= 4) saveNewContact(ctx, name, num) else "بگویید: ذخیره مخاطب علی با شماره ۰۹۱۲..."
            }
            (cmd.contains("پیام") || cmd.contains("پیامک")) && (cmd.contains("بخوان") || cmd.contains("بخون") || cmd.contains("جدید") || cmd.contains("اخر")) -> {
                val target = cmd.replace("اخرین","").replace("جدید","").replace("پیامهای","").replace("پیام های","").replace("پیام","").replace("پیامک","").replace("را بخوان","").replace("رو بخون","").replace("بخوان","").replace("بخون","").replace("از","").trim()
                if (target.isEmpty() || target == "ها") readRecentSms(ctx, 3) else readSmsFromTarget(ctx, target, 3)
            }
            cmd.contains("پیام بده") || cmd.contains("پیامک به") || cmd.contains("ارسال پیام") || cmd.contains("پیام بفرست") -> {
                val cleaned = cmd.replace("ارسال پیامک به","").replace("ارسال پیام به","").replace("پیام بفرست به","").replace("پیامک به","").replace("پیام بده به","").replaceFirst("به ","").trim()
                val sep = listOf(" پیام بده "," بگو "," متن "," بنویس ").firstOrNull { cleaned.contains(it) }
                if (sep != null) {
                    val parts = cleaned.split(sep, limit = 2); val rec = parts[0].trim(); val body = parts[1].trim()
                    val num = extractPhoneNumber(rec)
                    if (num.length >= 4) sendSms(ctx, num, body)
                    else findContact(ctx, rec)?.let { sendSms(ctx, it.second, body); "پیامک به ${it.first} ارسال شد." } ?: "مخاطب $rec پیدا نشد."
                } else "بگویید: به علی پیام بده سلام خوبی"
            }
            cmd.contains("زنگ بزن") || cmd.contains("تماس") || cmd.contains("شماره بگیر") -> {
                val num = extractPhoneNumber(cmd)
                if (num.length >= 3) makeCall(ctx, num, spk) else {
                    val name = cmd.replace("روی بلندگو","").replace("زنگ بزن به","").replace("زنگ بزن","").replace("تماس بگیر با","").replace("تماس بگیر","").replace("تماس با","").replace("تماس","").replace("شماره بگیر","").replace("با","").replace("به","").trim()
                    findContact(ctx, name)?.let { makeCall(ctx, it.second, spk, it.first) } ?: "مخاطب $name پیدا نشد."
                }
            }
            else -> "متوجه نشدم. بگویید: به علی زنگ بزن، پیام بخوان، مسدود کن، ذخیره مخاطب یا ساعت چنده."
        }
    }
    private fun extractPhoneNumber(raw: String): String {
        val map = mapOf("صفر" to "0","یک" to "1","دو" to "2","سه" to "3","چهار" to "4","پنج" to "5","شش" to "6","شیش" to "6","هفت" to "7","هشت" to "8","نه" to "9")
        var s = normalizePersian(raw); map.forEach { (w, d) -> s = s.replace(Regex("\\b$w\\b"), d) }
        val pd = "۰۱۲۳۴۵۶۷۸۹"; val sb = StringBuilder()
        for (ch in s) { val i = pd.indexOf(ch); if (i >= 0) sb.append(i) else if (ch in '0'..'9' || ch == '+') sb.append(ch) }
        return sb.toString()
    }
    private fun findContact(ctx: Context, qName: String): Pair<String, String>? {
        if (qName.isBlank() || ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        val q = normalizePersian(qName)
        ctx.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { c ->
            var part: Pair<String, String>? = null
            while (c.moveToNext()) {
                val name = c.getString(0) ?: continue; val num = c.getString(1)?.replace(Regex("[\\s-]"), "") ?: continue
                val n = normalizePersian(name); if (n == q) return Pair(name, num); if (n.contains(q) || q.contains(n)) part = Pair(name, num)
            }
            return part
        }; return null
    }
    private fun makeCall(ctx: Context, num: String, spk: Boolean, name: String? = null): String {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) return "مجوز تماس ندارید."
        ctx.startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(num)}")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
        if (spk) setSpeaker(ctx, true); return "در حال تماس با ${name ?: num}"
    }
    @SuppressLint("MissingPermission") private fun answerIncomingCall(ctx: Context, spk: Boolean): String {
        if (Build.VERSION.SDK_INT >= 26 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED) {
            @Suppress("DEPRECATION") (ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).acceptRingingCall()
            if (spk) setSpeaker(ctx, true); return "تماس پاسخ داده شد."
        }; return "مجوز پاسخ ندارید."
    }
    @SuppressLint("MissingPermission") private fun rejectOrEndCall(ctx: Context): String {
        if (Build.VERSION.SDK_INT >= 28 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED) {
            @Suppress("DEPRECATION") (ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).endCall(); return "تماس قطع شد."
        }; return "مجوز قطع تماس ندارید."
    }
    @SuppressLint("MissingPermission") private fun silenceIncomingCall(ctx: Context): String {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
            (ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).silenceRinger(); return "زنگ ساکت شد."
        }; return "مجوز ندارید."
    }
    private fun setSpeaker(ctx: Context, on: Boolean): String {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager; am.mode = AudioManager.MODE_IN_CALL; am.isSpeakerphoneOn = on
        return if (on) "بلندگو روشن شد." else "بلندگو خاموش شد."
    }
    private fun blockNumber(ctx: Context, num: String) = try {
        if (BlockedNumberContract.canCurrentUserBlockNumbers(ctx)) {
            ctx.contentResolver.insert(BlockedNumberContract.BlockedNumbers.CONTENT_URI, ContentValues().apply { put(BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER, num) })
            "شماره $num مسدود شد."
        } else "برنامه را پیش‌فرض تماس کنید تا مسدودسازی کار کند."
    } catch (e: Exception) { "خطا: ${e.message}" }
    private fun unblockNumber(ctx: Context, num: String) = try {
        if (BlockedNumberContract.canCurrentUserBlockNumbers(ctx) && BlockedNumberContract.unblock(ctx, num) > 0) "شماره $num آزاد شد." else "در لیست مسدودی نبود."
    } catch (e: Exception) { "خطا: ${e.message}" }
    @SuppressLint("MissingPermission") private fun getLastCallNumber(ctx: Context): String? {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED) return null
        ctx.contentResolver.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.NUMBER), null, null, "${CallLog.Calls.DATE} DESC LIMIT 1")?.use { if (it.moveToFirst()) return it.getString(0) }
        return null
    }
    private fun saveNewContact(ctx: Context, name: String, num: String) = try {
        val ops = arrayListOf(
            ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI).withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null).withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null).build(),
            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI).withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0).withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE).withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, name).build(),
            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI).withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0).withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE).withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, num).withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE).build()
        ); ctx.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops); "مخاطب $name ذخیره شد."
    } catch (e: Exception) { "خطا: ${e.message}" }
    private fun sendSms(ctx: Context, num: String, body: String) = try {
        val sm = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java) else @Suppress("DEPRECATION") SmsManager.getDefault()
        sm.sendMultipartTextMessage(num, null, sm.divideMessage(body), null, null); "پیامک ارسال شد."
    } catch (e: Exception) { "خطا در پیامک: ${e.message}" }
    private fun readRecentSms(ctx: Context, lim: Int): String {
        val list = mutableListOf<String>()
        ctx.contentResolver.query(Uri.parse("content://sms/inbox"), arrayOf("address","body"), null, null, "date DESC LIMIT $lim")?.use {
            var i = 1; while (it.moveToNext()) { list.add("پیام $i از ${TtsHelper.getName(ctx, it.getString(0))}: ${it.getString(1) ?: ""}"); i++ }
        }; return if (list.isEmpty()) "پیامک جدیدی نیست." else list.joinToString(" . ")
    }
    private fun readSmsFromTarget(ctx: Context, q: String, lim: Int): String {
        val num = extractPhoneNumber(q); val c = if (num.length < 4) findContact(ctx, q) else null
        val tNum = if (num.length >= 4) num else c?.second ?: return "مخاطب $q پیدا نشد."
        val last8 = extractPhoneNumber(tNum).takeLast(8); val list = mutableListOf<String>()
        ctx.contentResolver.query(Uri.parse("content://sms/inbox"), arrayOf("body"), "address LIKE ?", arrayOf("%$last8"), "date DESC LIMIT $lim")?.use {
            var i = 1; while (it.moveToNext()) { list.add("پیام $i: ${it.getString(0) ?: ""}"); i++ }
        }; return if (list.isEmpty()) "پیامکی از ${c?.first ?: tNum} نیست." else list.joinToString(" . ")
    }
}

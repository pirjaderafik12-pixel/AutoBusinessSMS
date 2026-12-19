package com.example.autobusinesssms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import android.util.Log
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val prefs = context.getSharedPreferences("AutoSmsPrefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("is_enabled", false)) return

        val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        if (!number.isNullOrEmpty()) {
            prefs.edit().putString("saved_number", number).apply()
        }

        val lastState = prefs.getInt("last_state", TelephonyManager.CALL_STATE_IDLE)
        val isIncoming = prefs.getBoolean("is_incoming", false)
        val sendOnAnswered = prefs.getBoolean("send_on_answered", true)

        val state = when (stateStr) {
            TelephonyManager.EXTRA_STATE_RINGING -> TelephonyManager.CALL_STATE_RINGING
            TelephonyManager.EXTRA_STATE_OFFHOOK -> TelephonyManager.CALL_STATE_OFFHOOK
            else -> TelephonyManager.CALL_STATE_IDLE
        }

        if (lastState == state) return

        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                prefs.edit().putBoolean("is_incoming", true).apply()
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                if (lastState != TelephonyManager.CALL_STATE_RINGING) {
                    prefs.edit().putBoolean("is_incoming", false).apply()
                }
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                val targetNumber = prefs.getString("saved_number", null)
                val message = prefs.getString("sms_text", "") ?: ""

                if (!targetNumber.isNullOrEmpty() && message.isNotBlank()) {
                    val shouldSend = (lastState == TelephonyManager.CALL_STATE_RINGING) ||
                            (isIncoming && lastState == TelephonyManager.CALL_STATE_OFFHOOK && sendOnAnswered)

                    if (shouldSend && canSendToday(context, targetNumber)) {
                        sendAutoSms(context, targetNumber, message)
                    }
                }

                prefs.edit()
                    .putBoolean("is_incoming", false)
                    .remove("saved_number")
                    .apply()
            }
        }

        prefs.edit().putInt("last_state", state).apply()
    }

    private fun canSendToday(context: Context, phoneNumber: String): Boolean {
        val logPrefs = context.getSharedPreferences("SentSmsDailyLog", Context.MODE_PRIVATE)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val lastDate = logPrefs.getString("log_date", "")

        // जर तारीख बदलली असेल, तर कालची यादी साफ करा
        if (lastDate != today) {
            logPrefs.edit().clear().putString("log_date", today).apply()
        }

        // नंबरच्या शेवटचे १० अंक तपासा (म्हणजे +91 असो वा नसो, एकच नंबर धरला जाईल)
        val normalized = phoneNumber.replace(Regex("[^0-9]"), "").takeLast(10)
        return !logPrefs.getBoolean(normalized, false)
    }

    private fun markSentToday(context: Context, phoneNumber: String) {
        val logPrefs = context.getSharedPreferences("SentSmsDailyLog", Context.MODE_PRIVATE)
        val normalized = phoneNumber.replace(Regex("[^0-9]"), "").takeLast(10)
        logPrefs.edit().putBoolean(normalized, true).apply()
    }

    private fun sendAutoSms(context: Context, phoneNumber: String, message: String) {
        try {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }

            val parts = smsManager.divideMessage(message)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(phoneNumber, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(phoneNumber, null, message, null, null)
            }

            // मेसेज यशस्वीरित्या पाठवल्यानंतरच आजच्या यादीत नंबर सेव्ह करा
            markSentToday(context, phoneNumber)
        } catch (e: Exception) {
            Log.e("CallReceiver", "SMS Error: ${e.message}")
            Toast.makeText(context, "SMS एरर: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}

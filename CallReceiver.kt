package com.example.autobusinesssms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import android.util.Log

class CallReceiver : BroadcastReceiver() {

    companion object {
        private var lastState = TelephonyManager.CALL_STATE_IDLE
        private var isIncoming = false
        private var savedNumber: String? = null
        private var lastSentTime = 0L
        private var lastSentNumber = ""
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val prefs = context.getSharedPreferences("AutoSmsPrefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("is_enabled", false)) return

        val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        if (!number.isNullOrEmpty()) {
            savedNumber = number
        }

        val state = when (stateStr) {
            TelephonyManager.EXTRA_STATE_RINGING -> TelephonyManager.CALL_STATE_RINGING
            TelephonyManager.EXTRA_STATE_OFFHOOK -> TelephonyManager.CALL_STATE_OFFHOOK
            else -> TelephonyManager.CALL_STATE_IDLE
        }

        if (lastState == state) return

        val sendOnAnswered = prefs.getBoolean("send_on_answered", true)

        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                isIncoming = true
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                // कॉल उचलला गेला किंवा आपण स्वतः आउटगोइंग कॉल केला
                if (lastState != TelephonyManager.CALL_STATE_RINGING) {
                    isIncoming = false
                }
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                val targetNumber = savedNumber
                if (!targetNumber.isNullOrEmpty()) {
                    // केस 1: मिस कॉल (रिंग झाली आणि डायरेक्ट कट झाला)
                    if (lastState == TelephonyManager.CALL_STATE_RINGING) {
                        sendAutoSms(context, targetNumber, prefs.getString("sms_text", "") ?: "")
                    }
                    // केस 2: इनकमिंग कॉल उचलला, बोलून झाल्यावर कट झाला
                    else if (isIncoming && lastState == TelephonyManager.CALL_STATE_OFFHOOK && sendOnAnswered) {
                        sendAutoSms(context, targetNumber, prefs.getString("sms_text", "") ?: "")
                    }
                }
                isIncoming = false
                savedNumber = null
            }
        }

        lastState = state
    }

    private fun sendAutoSms(context: Context, phoneNumber: String, message: String) {
        if (message.isBlank()) return

        // एकाच नंबरवर 60 सेकंदात पुन्हा मेसेज जाऊ नये म्हणून सुरक्षा
        val now = System.currentTimeMillis()
        if (phoneNumber == lastSentNumber && (now - lastSentTime) < 60_000) return

        try {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }

            // मेसेज मोठा असल्यास आपोआप तुकड्यांमध्ये पाठवतो
            val parts = smsManager.divideMessage(message)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(phoneNumber, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(phoneNumber, null, message, null, null)
            }

            lastSentNumber = phoneNumber
            lastSentTime = now
        } catch (e: Exception) {
            Log.e("CallReceiver", "SMS Error: ${e.message}")
        }
    }
}

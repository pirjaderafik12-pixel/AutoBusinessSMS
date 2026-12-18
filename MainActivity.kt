package com.example.autobusinesssms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val PERMISSION_CODE = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("AutoSmsPrefs", Context.MODE_PRIVATE)

        val switchEnable = findViewById<Switch>(R.id.switchEnable)
        val switchAnswered = findViewById<Switch>(R.id.switchAnsweredCalls)
        val editMessage = findViewById<EditText>(R.id.editMessage)
        val btnSave = findViewById<Button>(R.id.btnSave)
        val btnPermissions = findViewById<Button>(R.id.btnPermissions)

        // जुन्या सेव्ह केलेल्या सेटिंग्ज दाखवणे
        switchEnable.isChecked = prefs.getBoolean("is_enabled", false)
        switchAnswered.isChecked = prefs.getBoolean("send_on_answered", true)
        editMessage.setText(
            prefs.getString("sms_text", "नमस्कार! संपर्क साधल्याबद्दल धन्यवाद. आम्ही लवकरच आपल्याशी बोलू.")
        )

        switchEnable.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("is_enabled", isChecked).apply()
            val msg = if (isChecked) "ऑटो SMS चालू झाले" else "ऑटो SMS बंद झाले"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        switchAnswered.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("send_on_answered", isChecked).apply()
        }

        btnSave.setOnClickListener {
            val text = editMessage.text.toString().trim()
            if (text.isEmpty()) {
                Toast.makeText(this, "कृपया मेसेज टाका", Toast.LENGTH_SHORT).show()
            } else {
                prefs.edit().putString("sms_text", text).apply()
                Toast.makeText(this, "मेसेज सेव्ह झाला!", Toast.LENGTH_SHORT).show()
            }
        }

        btnPermissions.setOnClickListener {
            requestNeededPermissions()
        }
    }

    private fun requestNeededPermissions() {
        val permissions = arrayOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.SEND_SMS
        )

        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            Toast.makeText(this, "सर्व परवानग्या आधीच दिल्या आहेत!", Toast.LENGTH_SHORT).show()
        } else {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), PERMISSION_CODE)
        }
    }
}

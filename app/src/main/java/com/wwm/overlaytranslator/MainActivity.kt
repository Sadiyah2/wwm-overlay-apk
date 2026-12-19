package com.wwm.overlaytranslator

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var projectionManager: MediaProjectionManager

    private val projectionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                saveSettings()
                val serviceIntent = Intent(this, OverlayService::class.java).apply {
                    putExtra(OverlayService.EXTRA_RESULT_CODE, result.resultCode)
                    putExtra(OverlayService.EXTRA_DATA, result.data)
                }
                startForegroundService(serviceIntent)
                finish()
            } else {
                Toast.makeText(this, "Screen capture ခွင့်ပြုချက် လိုအပ်ပါတယ်", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        loadSettings()

        findViewById<Button>(R.id.btnStartOverlay).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
                Toast.makeText(this, "Display over other apps ကို ဖွင့်ပေးပါ", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
        }
    }

    private fun saveSettings() {
        val prefs = getSharedPreferences("wwm_prefs", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("api_key", findViewById<EditText>(R.id.etApiKey).text.toString())
            .putString("base_url", findViewById<EditText>(R.id.etBaseUrl).text.toString())
            .putString("model", findViewById<EditText>(R.id.etModel).text.toString())
            .apply()
    }

    private fun loadSettings() {
        val prefs = getSharedPreferences("wwm_prefs", Context.MODE_PRIVATE)
        findViewById<EditText>(R.id.etApiKey).setText(prefs.getString("api_key", ""))
        findViewById<EditText>(R.id.etBaseUrl).setText(
            prefs.getString("base_url", "https://api.mixroute.ai/v1")
        )
        findViewById<EditText>(R.id.etModel).setText(
            prefs.getString("model", "gpt-4o-mini")
        )
    }
}

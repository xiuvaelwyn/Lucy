package com.arth.lucy

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.WebSettings
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.activity.result.contract.ActivityResultContracts
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView

    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var backupJson = ""

    private val pickFile = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        fileCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        fileCallback = null
    }

    private val saveFile = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            contentResolver.openOutputStream(uri)?.use { it.write(backupJson.toByteArray()) }
            Toast.makeText(this, "Backup disimpan", Toast.LENGTH_SHORT).show()
        }
    }

    inner class Bridge {
        @JavascriptInterface
        fun exportJson(json: String) {
            runOnUiThread {
                backupJson = json
                saveFile.launch("lucy-backup.json")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val btnOverlay = Button(this).apply {
            text = "Hidupkan Lucy Floating Overlay"
            setBackgroundColor(0xFFE11D48.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setOnClickListener { checkOverlayAndStart() }
        }

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.mediaPlaybackRequiresUserGesture = false
            webViewClient = WebViewClient()
            webChromeClient = object : WebChromeClient() {
                override fun onShowFileChooser(view: WebView, callback: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                    fileCallback?.onReceiveValue(null)
                    fileCallback = callback
                    val type = p.acceptTypes.firstOrNull()?.takeIf { it.isNotEmpty() } ?: "*/*"
                    pickFile.launch(type)
                    return true
                }
            }
            addJavascriptInterface(Bridge(), "LucyBridge")
            loadUrl("file:///android_asset/lucy_assistant.html")
        }

        val btnStop = Button(this).apply {
            text = "Matikan Lucy"
            setOnClickListener { stopService(Intent(this@MainActivity, FloatingLucyService::class.java)) }
        }

        root.addView(btnOverlay)
        root.addView(btnStop)
        root.addView(webView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
    }

    private fun checkOverlayAndStart() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Sila benarkan 'Display over other apps' untuk Lucy", Toast.LENGTH_LONG).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } else {
            val serviceIntent = Intent(this, FloatingLucyService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            Toast.makeText(this, "Lucy dah muncul atas skrin!", Toast.LENGTH_SHORT).show()
        }
    }
}

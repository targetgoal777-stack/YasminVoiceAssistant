package com.yasmin.voiceassistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var web: WebView
    private var speech: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val executor = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("yasmin_private", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.allowFileAccess = true
        web.settings.allowContentAccess = false
        web.webChromeClient = WebChromeClient()
        web.webViewClient = WebViewClient()
        web.addJavascriptInterface(Bridge(), "Android")
        setContentView(web)
        web.loadUrl("file:///android_asset/index.html")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
    }

    inner class Bridge {
        @JavascriptInterface fun getApiKey(): String = prefs.getString("gemini_key", "") ?: ""
        @JavascriptInterface fun saveApiKey(key: String) {
            prefs.edit().putString("gemini_key", key.trim()).apply()
        }
        @JavascriptInterface fun speak(text: String) {
            runOnUiThread { tts?.speak(text.take(2500), TextToSpeech.QUEUE_FLUSH, null, "yasmin-tts") }
        }
        @JavascriptInterface fun listen() {
            runOnUiThread { beginListening() }
        }
        @JavascriptInterface fun openApp(app: String): String {
            val packageName = when (app.lowercase(Locale.ROOT).trim()) {
                "youtube" -> "com.google.android.youtube"
                "chrome", "browser" -> "com.android.chrome"
                "whatsapp" -> "com.whatsapp"
                "camera" -> "com.android.camera2"
                "settings" -> "com.android.settings"
                "maps", "google maps" -> "com.google.android.apps.maps"
                "gmail" -> "com.google.android.gm"
                "play store" -> "com.android.vending"
                "calculator" -> "com.google.android.calculator"
                else -> return "I can only open supported apps from the built-in list."
            }
            runOnUiThread {
                val launch = packageManager.getLaunchIntentForPackage(packageName)
                if (launch != null) startActivity(launch)
                else sendJs("appResult", "That app is not installed.")
            }
            return "Opening $app."
        }
        @JavascriptInterface fun askGemini(prompt: String, callbackId: String) {
            val key = getApiKey()
            if (key.isBlank()) {
                sendJsCallback(callbackId, null, "Add your Gemini API key in Settings first.")
                return
            }
            executor.execute {
                try {
                    val endpoint = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent")
                    val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 20000
                        readTimeout = 30000
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                        setRequestProperty("x-goog-api-key", key)
                    }
                    val body = JSONObject().put(
                        "contents",
                        org.json.JSONArray().put(
                            JSONObject().put("parts", org.json.JSONArray().put(JSONObject().put("text", prompt.take(12000))))
                        )
                    ).toString()
                    conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                    val code = conn.responseCode
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val raw = stream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    if (code !in 200..299) throw Exception("Gemini API error ($code). Check your key, quota, and model access.")
                    val json = JSONObject(raw)
                    val answer = json.getJSONArray("candidates").getJSONObject(0)
                        .getJSONObject("content").getJSONArray("parts").getJSONObject(0).optString("text")
                    sendJsCallback(callbackId, answer, null)
                } catch (e: Exception) {
                    sendJsCallback(callbackId, null, e.message ?: "Request failed.")
                }
            }
        }
    }

    private fun beginListening() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 41)
            sendJs("voiceStatus", "Allow microphone access, then tap the mic again.")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            sendJs("voiceStatus", "Speech recognition is not available on this device.")
            return
        }
        speech?.destroy()
        speech = SpeechRecognizer.createSpeechRecognizer(this)
        speech?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { sendJs("voiceStatus", "Listening…") }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { sendJs("voiceStatus", "Thinking…") }
            override fun onError(error: Int) { sendJs("voiceStatus", "I couldn't hear that. Please try again.") }
            override fun onResults(results: Bundle?) {
                val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                sendJs("voiceResult", words)
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        speech?.startListening(intent)
    }

    private fun sendJs(function: String, value: String) {
        val encoded = JSONObject.quote(value)
        runOnUiThread { web.evaluateJavascript("window.nativeEvent && window.nativeEvent('$function',$encoded)", null) }
    }
    private fun sendJsCallback(id: String, result: String?, error: String?) {
        val payload = JSONObject().put("id", id).put("result", result).put("error", error)
        runOnUiThread { web.evaluateJavascript("window.nativeCallback && window.nativeCallback(${payload})", null) }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) sendJs("voiceStatus", "Microphone ready. Tap the mic.")
    }
    override fun onDestroy() {
        speech?.destroy()
        tts?.stop()
        tts?.shutdown()
        executor.shutdown()
        web.destroy()
        super.onDestroy()
    }
}

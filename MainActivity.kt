package com.pardhan.ultron

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var prefs: SharedPreferences
    private lateinit var am: AudioManager
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var sr: SpeechRecognizer? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = 0xFF06070B.toInt()
        window.navigationBarColor = 0xFF06070B.toInt()
        prefs = getSharedPreferences("ultron", MODE_PRIVATE)
        am = getSystemService(AUDIO_SERVICE) as AudioManager
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 1)

        tts = TextToSpeech(this) { ttsReady = it == TextToSpeech.SUCCESS }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = js("onNativeSpeak(true)")
            override fun onDone(id: String?) = js("onNativeSpeak(false)")
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) = js("onNativeSpeak(false)")
        })

        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        web = WebView(this)
        setContentView(web)
        web.setBackgroundColor(0xFF06070B.toInt())
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.settings.setGeolocationEnabled(true)
        web.addJavascriptInterface(Bridge(), "AndroidSpeech")
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(r.url)

            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (r.url.host == "appassets.androidplatform.net") return false
                openExternal(r.url.toString())
                return true
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(o: String, cb: GeolocationPermissions.Callback) {
                cb.invoke(o, true, false)
            }
        }
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html")
    }

    private fun openExternal(url: String) {
        try {
            val i = if (url.startsWith("intent:")) Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
            else Intent(Intent.ACTION_VIEW, Uri.parse(url))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(i)
        } catch (e: Exception) { }
    }

    private fun js(code: String) = runOnUiThread { web.evaluateJavascript(code, null) }

    private fun mute(on: Boolean) {
        try {
            for (s in intArrayOf(AudioManager.STREAM_NOTIFICATION, AudioManager.STREAM_SYSTEM))
                am.adjustStreamVolume(s, if (on) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE, 0)
        } catch (e: Exception) { }
    }

    private fun killRecognizer() {
        try { sr?.destroy() } catch (e: Exception) { }
        sr = null
        mute(false)
    }

    private fun startListen(lang: String) {
        killRecognizer()
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            js("onNativeError(" + JSONObject.quote("Microphone permission do: Settings > Apps > Ultron AI > Permissions") + ")"); return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            js("onNativeError(" + JSONObject.quote("Is phone me Google voice recognition nahi mila. Google app install/update karo.") + ")"); return
        }
        tts?.stop()
        mute(true)
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        sr = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onPartialResults(p: Bundle?) {
                val t = p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
                js("onNativeResult(" + JSONObject.quote(t) + ")")
            }
            override fun onResults(p: Bundle?) {
                val t = p?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: ""
                killRecognizer()
                js("onNativeResult(" + JSONObject.quote(t) + ");onNativeEnd()")
            }
            override fun onError(e: Int) {
                killRecognizer()
                when (e) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT -> js("onNativeEnd()")
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        js("onNativeError(" + JSONObject.quote("Voice ke liye internet chahiye.") + ")")
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        js("onNativeError(" + JSONObject.quote("Microphone permission do.") + ")")
                    else -> js("onNativeError(" + JSONObject.quote("Voice error $e") + ")")
                }
            }
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        r.startListening(i)
    }

    inner class Bridge {
        @JavascriptInterface fun get(k: String): String? = prefs.getString(k, null)
        @JavascriptInterface fun put(k: String, v: String) { prefs.edit().putString(k, v).apply() }
        @JavascriptInterface fun clear() { prefs.edit().clear().apply() }
        @JavascriptInterface fun paste(): String {
            val c = (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
            return if (c != null && c.itemCount > 0) c.getItemAt(0).coerceToText(this@MainActivity).toString() else ""
        }
        @JavascriptInterface fun speak(t: String, lg: String, pitch: Double, rate: Double) {
            runOnUiThread {
                val s = tts ?: return@runOnUiThread
                if (!ttsReady) return@runOnUiThread
                s.setLanguage(if (lg.startsWith("hi")) Locale("hi", "IN") else Locale("en", "IN"))
                s.setPitch(pitch.toFloat()); s.setSpeechRate(rate.toFloat())
                s.speak(t, TextToSpeech.QUEUE_FLUSH, null, "u" + System.nanoTime())
            }
        }
        @JavascriptInterface fun stopSpeak() { runOnUiThread { tts?.stop() } }
        @JavascriptInterface fun listen(lang: String) { runOnUiThread { startListen(lang) } }
        @JavascriptInterface fun stopListen() { runOnUiThread { try { sr?.stopListening() } catch (e: Exception) { } } }
    }

    override fun onPause() { super.onPause(); killRecognizer() }

    override fun onDestroy() {
        killRecognizer()
        tts?.shutdown()
        super.onDestroy()
    }
}

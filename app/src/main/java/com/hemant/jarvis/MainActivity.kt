package com.hemant.jarvis

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var tvStatus: TextView
    private lateinit var tts: TextToSpeech
    private var isTtsReady = false

    // अपनी Gemini API Key यहाँ डालें (अभी सुरक्षित रखने के लिए इसे ऐसे ही रहने दें)
    private val GEMINI_API_KEY = "YOUR_GEMINI_API_KEY_HERE"

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = matches?.get(0) ?: return@registerForActivityResult
            tvStatus.text = "आपने कहा: $spokenText"
            handleCommand(spokenText)
        }
    }

    private val audioPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceInput()
        else Toast.makeText(this, "माइक की परमिशन ज़रूरी है", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_main)

            tvStatus = findViewById(R.id.tvStatus)
            val btnSpeak = findViewById<Button>(R.id.btnSpeak)
            val btnAccessibility = findViewById<Button>(R.id.btnAccessibility)

            try {
                tts = TextToSpeech(this, this)
            } catch (e: Exception) {
                tvStatus.text = "TTS लोड नहीं हुआ, लेकिन ऐप तैयार है!"
            }

            btnSpeak.setOnClickListener {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                    == PackageManager.PERMISSION_GRANTED
                ) {
                    startVoiceInput()
                } else {
                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }

            btnAccessibility.setOnClickListener {
                try {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    Toast.makeText(this, "Jarvis को ON करें", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "Settings खोलने में दिक्कत आई", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale("hi", "IN")
            isTtsReady = true
        }
    }

    private fun speak(text: String) {
        runOnUiThread {
            tvStatus.text = text
            if (isTtsReady) {
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
            }
        }
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "बोलिए, Jarvis सुन रहा है...")
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Voice input उपलब्ध नहीं है", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleCommand(rawText: String) {
        val cmd = rawText.lowercase(Locale.getDefault())

        when {
            cmd.contains("torch on") || cmd.contains("टॉर्च चालू") || cmd.contains("लाइट चालू") -> {
                toggleTorch(true)
            }
            cmd.contains("torch off") || cmd.contains("टॉर्च बंद") || cmd.contains("लाइट बंद") -> {
                toggleTorch(false)
            }
            cmd.contains("whatsapp business") || cmd.contains("व्हाट्सएप बिजनेस") -> {
                openApp("com.whatsapp.w4b", "WhatsApp Business")
            }
            cmd.contains("whatsapp") || cmd.contains("व्हाट्सएप") -> {
                openApp("com.whatsapp", "WhatsApp")
            }
            cmd.contains("youtube") || cmd.contains("यूट्यूब") -> {
                openApp("com.google.android.youtube", "YouTube")
            }
            cmd.contains("back") || cmd.contains("पीछे") || cmd.contains("बैक") -> {
                val service = JarvisAccessibilityService.instance
                if (service != null) {
                    service.goBack()
                    speak("पीछे जा रहा हूँ")
                } else {
                    speak("कृपया पहले Accessibility परमिशन ऑन करें")
                }
            }
            cmd.contains("home") || cmd.contains("होम") -> {
                val service = JarvisAccessibilityService.instance
                if (service != null) {
                    service.goHome()
                    speak("होम स्क्रीन पर जा रहा हूँ")
                } else {
                    speak("कृपया पहले Accessibility परमिशन ऑन करें")
                }
            }
            cmd.contains("scroll") || cmd.contains("नीचे") || cmd.contains("स्क्रॉल") -> {
                val service = JarvisAccessibilityService.instance
                if (service != null) {
                    service.scrollDown()
                    speak("नीचे स्क्रॉल कर रहा हूँ")
                } else {
                    speak("कृपया पहले Accessibility परमिशन ऑन करें")
                }
            }
            cmd.contains("screenshot") || cmd.contains("स्क्रीनशॉट") -> {
                val service = JarvisAccessibilityService.instance
                if (service != null) {
                    service.takeScreenshot()
                    speak("स्क्रीनशॉट ले लिया")
                } else {
                    speak("कृपया पहले Accessibility परमिशन ऑन करें")
                }
            }
            else -> {
                askGemini(rawText)
            }
        }
    }

    private fun toggleTorch(turnOn: Boolean) {
        try {
            val camManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = camManager.cameraIdList[0]
            camManager.setTorchMode(cameraId, turnOn)
            speak(if (turnOn) "टॉर्च चालू कर दी है" else "टॉर्च बंद कर दी है")
        } catch (e: Exception) {
            speak("टॉर्च कंट्रोल करने में दिक्कत आई")
        }
    }

    private fun openApp(packageName: String, appName: String) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) {
            startActivity(intent)
            speak("$appName खोल रहा हूँ")
        } else {
            speak("$appName आपके फ़ोन में नहीं मिला")
        }
    }

    private fun askGemini(prompt: String) {
        if (GEMINI_API_KEY == "YOUR_GEMINI_API_KEY_HERE" || GEMINI_API_KEY.isBlank()) {
            speak("Gemini API Key सेट नहीं है। कृपया MainActivity.kt में अपनी Key डालें।")
            return
        }
        speak("सोच रहा हूँ...")
        thread {
            try {
                val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=$GEMINI_API_KEY")
                val conn = url.openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true

                val body = JSONObject().apply {
                    put("contents", JSONArray().put(
                        JSONObject().put("parts", JSONArray().put(
                            JSONObject().put("text", "छोटे और सरल हिंदी में जवाब दो: $prompt")
                        ))
                    ))
                }

                OutputStreamWriter(conn.outputStream).use { it.write(body.toString()) }
                val response = conn.inputStream.bufferedReader().readText()
                val json = JSONObject(response)
                val reply = json.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
                    .replace("*", "")
                speak(reply)
            } catch (e: Exception) {
                speak("Gemini से जुड़ने में समस्या आई")
            }
        }
    }

    override fun onDestroy() {
        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
        super.onDestroy()
    }
}

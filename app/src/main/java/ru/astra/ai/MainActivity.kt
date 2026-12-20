package ru.astra.ai

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.widget.*
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("astra", MODE_PRIVATE) }
    private lateinit var output: TextView
    private lateinit var endpoint: EditText
    private lateinit var model: EditText
    private lateinit var key: EditText
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = 1; setPadding(24, 32, 24, 24); setBackgroundColor(0xFF090B14.toInt()) }
        fun label(s: String) = TextView(this).apply { text = s; textSize = 17f; setTextColor(-1); setPadding(0, 12, 0, 8) }
        root.addView(label("ASTRA AI"))
        output = label("Готова к работе")
        root.addView(output)
        val listen = Button(this).apply { text = "🎙 Сказать команду"; setOnClickListener { listen() } }
        root.addView(listen)
        endpoint = EditText(this).apply { hint = "API endpoint"; setText(prefs.getString("endpoint", "https://api.openai.com/v1/chat/completions")) }
        model = EditText(this).apply { hint = "Модель"; setText(prefs.getString("model", "gpt-4o-mini")) }
        key = EditText(this).apply { hint = "API key"; setText(prefs.getString("key", "")); inputType = 129 }
        root.addView(label("Настройки онлайн-ИИ")); root.addView(endpoint); root.addView(model); root.addView(key)
        root.addView(Button(this).apply { text = "Сохранить"; setOnClickListener { save(); output.text = "Настройки сохранены" } })
        root.addView(Button(this).apply { text = "Включить управление приложениями"; setOnClickListener { startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) } })
        setContentView(ScrollView(this).apply { addView(root) })
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 1)
    }
    private fun save() { prefs.edit().putString("endpoint", endpoint.text.toString()).putString("model", model.text.toString()).putString("key", key.text.toString()).apply() }
    private fun listen() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
        }
        try { startActivityForResult(i, 2) } catch (_: Exception) { output.text = "Распознавание речи недоступно" }
    }
    @Deprecated("Legacy activity result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 2 && resultCode == RESULT_OK) data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { ask(it) }
    }
    private fun ask(command: String) {
        save()
        val token = prefs.getString("key", "").orEmpty()
        if (token.isBlank()) { output.text = "Сначала укажи API key"; return }
        output.text = "Обрабатываю: $command"
        thread {
            try {
                val c = (URL(prefs.getString("endpoint", "")).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 20000; readTimeout = 30000; doOutput = true
                    setRequestProperty("Content-Type", "application/json"); setRequestProperty("Authorization", "Bearer $token")
                }
                val prompt = "Ты Астра, помощник Android. Верни JSON: {action: open_app|tap_text|type_text|none,value:string,reply:string}. Важные действия не выполняй без подтверждения."
                val body = JSONObject().put("model", prefs.getString("model", "gpt-4o-mini")).put("messages", JSONArray().put(JSONObject().put("role", "system").put("content", prompt)).put(JSONObject().put("role", "user").put("content", command)))
                c.outputStream.use { it.write(body.toString().toByteArray()) }
                val raw = (if (c.responseCode in 200..299) c.inputStream else c.errorStream).bufferedReader().use { it.readText() }
                if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}: $raw")
                val content = JSONObject(raw).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
                val result = JSONObject(content.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim())
                runOnUiThread { execute(result) }
            } catch (e: Exception) { runOnUiThread { output.text = "Ошибка: ${e.message}" } }
        }
    }
    private fun execute(o: JSONObject) {
        val value = o.optString("value"); val reply = o.optString("reply")
        when (o.optString("action")) {
            "open_app" -> {
                val pm = packageManager
                val app = pm.getInstalledApplications(0).firstOrNull { pm.getApplicationLabel(it).toString().contains(value, true) }
                val intent = app?.let { pm.getLaunchIntentForPackage(it.packageName) }
                if (intent != null) { startActivity(intent); output.text = reply } else output.text = "Приложение не найдено: $value"
            }
            "tap_text" -> output.text = if (AstraAccessibilityService.instance?.clickText(value) == true) reply else "Не удалось нажать элемент"
            "type_text" -> output.text = if (AstraAccessibilityService.instance?.typeText(value) == true) reply else "Нет активного поля ввода"
            else -> output.text = reply
        }
    }
}
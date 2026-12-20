package ru.astra.ai

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var output: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 32, 24, 24)
            setBackgroundColor(0xFF090B14.toInt())
        }

        fun label(value: String) = TextView(this).apply {
            text = value
            textSize = 17f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 12, 0, 8)
        }

        root.addView(label("ASTRA"))
        output = label("Готова к работе. API не требуется.")
        root.addView(output)

        root.addView(Button(this).apply {
            text = "🎙 Сказать команду"
            setOnClickListener { listen() }
        })
        root.addView(Button(this).apply {
            text = "Включить управление приложениями"
            setOnClickListener {
                startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })
        root.addView(label("Команды:"))
        root.addView(label("• Открой Telegram\n• Запусти Happ\n• Нажми Настройки\n• Введи Привет\n• Помощь"))

        setContentView(ScrollView(this).apply { addView(root) })

        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 1)
        }
    }

    private fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажите команду для Астры")
        }
        try {
            startActivityForResult(intent, 2)
        } catch (_: Exception) {
            output.text = "На телефоне нет доступного сервиса распознавания речи."
        }
    }

    @Deprecated("Legacy activity result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 2 && resultCode == RESULT_OK) {
            val command = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (command != null) handleCommand(command)
        }
    }

    private fun handleCommand(raw: String) {
        val command = raw.trim()
        val normalized = command.lowercase(Locale("ru", "RU"))
        output.text = "Вы сказали: $command"

        when {
            normalized in listOf("привет", "здравствуй", "здравствуй астра", "привет астра") ->
                output.text = "Привет! Я Астра. Чем помочь?"

            normalized.contains("помощ") || normalized.contains("что ты умеешь") ->
                output.text = "Я умею открывать приложения, нажимать видимые элементы и вводить текст. Скажи, например: «Открой Telegram»."

            normalized.startsWithAny("открой ", "открыть ", "запусти ", "запустить ") -> {
                val appName = command.substringAfter(' ').trim()
                openApp(appName)
            }

            normalized.startsWithAny("нажми ", "нажать ") -> {
                val target = command.substringAfter(' ').trim()
                val blocked = listOf("удали", "удалить", "отправь", "отправить", "оплати", "оплатить", "купить", "позвони", "позвонить", "подтвердить", "подтверди")
                if (blocked.any { target.lowercase(Locale("ru", "RU")).contains(it) }) {
                    output.text = "Это важное действие. Выполни его вручную и проверь перед подтверждением."
                } else {
                    val success = AstraAccessibilityService.instance?.clickText(target) == true
                    output.text = if (success) "Нажала: $target" else "Не удалось найти элемент «$target». Проверь, включена ли служба Астры."
                }
            }

            normalized.startsWithAny("введи ", "напечатай ", "набери ") -> {
                val value = command.substringAfter(' ').trim()
                val success = AstraAccessibilityService.instance?.typeText(value) == true
                output.text = if (success) "Текст введён." else "Не найдено активное поле ввода. Сначала открой его."
            }

            else -> output.text = "Пока не знаю такую команду. Скажи «Помощь», чтобы увидеть список."
        }
    }

    private fun openApp(name: String) {
        if (name.isBlank()) {
            output.text = "Скажи название приложения."
            return
        }
        val pm = packageManager
        val app = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .firstOrNull { pm.getApplicationLabel(it).toString().contains(name, ignoreCase = true) }
        val launchIntent = app?.let { pm.getLaunchIntentForPackage(it.packageName) }
        if (launchIntent != null) {
            startActivity(launchIntent)
            output.text = "Открываю ${pm.getApplicationLabel(app)}."
        } else {
            output.text = "Не нашла приложение «$name»."
        }
    }

    private fun String.startsWithAny(vararg prefixes: String): Boolean =
        prefixes.any { startsWith(it, ignoreCase = true) }
}

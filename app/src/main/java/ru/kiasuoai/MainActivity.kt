package ru.kiasuoai

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

private enum class Tab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Home("Главная", Icons.Default.Home), Grades("Оценки", Icons.Default.School),
    Schedule("Расписание", Icons.Default.CalendarMonth), Tasks("Задания", Icons.Default.MenuBook),
    Assistant("ИИ", Icons.Default.AutoAwesome), Settings("Настройки", Icons.Default.Settings)
}
private data class Grade(val subject: String, val mark: Int, val date: String)
private data class Task(val subject: String, val text: String, val done: Boolean)
private data class ChatMessage(val text: String, val user: Boolean)
private const val PREFS = "kiasuo_ai"
private const val DIARY = "https://pwa.kiasuo.ru/"
private const val KEY_ALIAS = "kiasuo_ai_api_key"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
private fun readGrades(c: Context): List<Grade> = try {
    val a = JSONArray(prefs(c).getString("grades", "[]"))
    (0 until a.length()).map { i -> a.getJSONObject(i).let { Grade(it.getString("s"), it.getInt("m"), it.getString("d")) } }
} catch (_: Exception) { emptyList() }
private fun writeGrades(c: Context, list: List<Grade>) {
    val a = JSONArray()
    list.forEach { a.put(JSONObject().put("s", it.subject).put("m", it.mark).put("d", it.date)) }
    prefs(c).edit().putString("grades", a.toString()).apply()
}
private fun readTasks(c: Context): List<Task> = try {
    val a = JSONArray(prefs(c).getString("tasks", "[]"))
    (0 until a.length()).map { i -> a.getJSONObject(i).let { Task(it.getString("s"), it.getString("t"), it.optBoolean("done")) } }
} catch (_: Exception) { emptyList() }
private fun writeTasks(c: Context, list: List<Task>) {
    val a = JSONArray()
    list.forEach { a.put(JSONObject().put("s", it.subject).put("t", it.text).put("done", it.done)) }
    prefs(c).edit().putString("tasks", a.toString()).apply()
}

private fun getSecretKey(): javax.crypto.SecretKey {
    val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    val existing = store.getKey(KEY_ALIAS, null) as? javax.crypto.SecretKey
    if (existing != null) return existing
    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
    generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setRandomizedEncryptionRequired(true).build())
    return generator.generateKey()
}
private fun encryptSecret(value: String): String {
    if (value.isBlank()) return ""
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
    val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
    return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
}
private fun decryptSecret(value: String): String {
    if (value.isBlank()) return ""
    return try {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        val iv = bytes.copyOfRange(0, 12)
        val data = bytes.copyOfRange(12, bytes.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(data), Charsets.UTF_8)
    } catch (_: Exception) { "" }
}

private fun sendAiRequest(endpoint: String, model: String, apiKey: String, history: List<ChatMessage>): String {
    require(apiKey.isNotBlank()) { "Сначала добавь API-ключ в настройках." }
    val url = URL(endpoint.trim())
    val connection = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15000
        readTimeout = 45000
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Authorization", "Bearer $apiKey")
    }
    try {
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", "Ты полезный и понятный школьный помощник. Отвечай по-русски, объясняй просто и не выдумывай факты."))
        history.takeLast(16).forEach { messages.put(JSONObject().put("role", if (it.user) "user" else "assistant").put("content", it.text)) }
        val body = JSONObject().put("model", model).put("messages", messages).put("temperature", 0.6)
        connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = stream.bufferedReader().use { it.readText() }
        if (code !in 200..299) throw IllegalStateException("Ошибка API ($code): " + JSONObject(response).optString("error", response).toString().take(240))
        val root = JSONObject(response)
        return root.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
    } finally { connection.disconnect() }
}

@Composable
private fun App() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(Tab.Home) }
    val grades = remember { mutableStateListOf<Grade>().apply { addAll(readGrades(context)) } }
    val tasks = remember { mutableStateListOf<Task>().apply { addAll(readTasks(context)) } }
    val chat = remember { mutableStateListOf<ChatMessage>() }
    var sending by remember { mutableStateOf(false) }
    var chatError by remember { mutableStateOf("") }
    val average by remember { derivedStateOf { if (grades.isEmpty()) null else grades.map { it.mark }.average() } }
    MaterialTheme(colorScheme = darkColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF9BB8FF),
        secondary = androidx.compose.ui.graphics.Color(0xFFB9A6FF),
        background = androidx.compose.ui.graphics.Color(0xFF10131B),
        surface = androidx.compose.ui.graphics.Color(0xFF191E29)
    )) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(selected = tab == t, onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label, fontSize = 9.sp, maxLines = 1) })
                }
            }
        }) { pad ->
            Column(Modifier.fillMaxSize().padding(pad)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("KIASUO AI", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(tab.label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = { tab = Tab.Settings }) { Icon(Icons.Default.Settings, "Настройки") }
                }
                when (tab) {
                    Tab.Home -> HomeScreen(average, grades.size, tasks.count { !it.done }, { openDiary(context) },
                        { tab = Tab.Grades }, { tab = Tab.Tasks })
                    Tab.Grades -> GradesScreen(grades,
                        { g -> grades.add(0, g); writeGrades(context, grades) },
                        { i -> grades.removeAt(i); writeGrades(context, grades) })
                    Tab.Schedule -> SimpleScreen("Расписание", "Войти в КИАСУО можно через официальный сайт. Автоматическое чтение расписания пока недоступно без документированного API.",
                        "Открыть официальный дневник", { openDiary(context) })
                    Tab.Tasks -> TasksScreen(tasks,
                        { t -> tasks.add(0, t); writeTasks(context, tasks) },
                        { i -> tasks[i] = tasks[i].copy(done = !tasks[i].done); writeTasks(context, tasks) },
                        { i -> tasks.removeAt(i); writeTasks(context, tasks) })
                    Tab.Assistant -> ChatScreen(chat, sending, chatError, { message ->
                        if (!sending && message.isNotBlank()) {
                            chat.add(ChatMessage(message, true)); chatError = ""; sending = true
                            val history = chat.toList()
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    try {
                                        val p = prefs(context)
                                        val key = decryptSecret(p.getString("api_key_enc", "") ?: "")
                                        sendAiRequest(p.getString("api_endpoint", "https://openrouter.ai/api/v1/chat/completions") ?: "",
                                            p.getString("ai_model", "openai/gpt-4o-mini") ?: "", key, history)
                                    } catch (e: Exception) { "Не удалось получить ответ: ${e.message ?: "проверь настройки и интернет"}" }
                                }
                                chat.add(ChatMessage(result, false)); sending = false
                            }
                        }
                    }, { tab = Tab.Settings })
                    Tab.Settings -> SettingsScreen(context)
                }
            }
        }
    }
}
private fun openDiary(c: Context) { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DIARY))) }

@Composable
private fun HomeScreen(avg: Double?, count: Int, pending: Int, open: () -> Unit, grades: () -> Unit, tasks: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Card(shape = RoundedCornerShape(22.dp)) { Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Твой школьный помощник", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Открывай дневник или веди свои записи.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = open, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.OpenInBrowser, null); Spacer(Modifier.width(8.dp)); Text("Войти в КИАСУО") }
        } } }
        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Card(onClick = grades, modifier = Modifier.weight(1f)) { Column(Modifier.padding(16.dp)) {
                Icon(Icons.Default.Star, null, tint = MaterialTheme.colorScheme.primary)
                Text(avg?.let { "%.2f".format(it) } ?: "—", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text("Средний балл", style = MaterialTheme.typography.bodySmall)
            } }
            Card(onClick = tasks, modifier = Modifier.weight(1f)) { Column(Modifier.padding(16.dp)) {
                Icon(Icons.Default.MenuBook, null, tint = MaterialTheme.colorScheme.primary)
                Text(pending.toString(), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text("Незакрытых заданий", style = MaterialTheme.typography.bodySmall)
            } }
        } }
        item { Text("$count оценок добавлено вручную", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item { InfoCard("Синхронизация", "Пока записи хранятся на телефоне. Для синхронизации нужны официальные API или разрешённая интеграция КИАСУО.") }
    }
}

@Composable
private fun GradesScreen(list: List<Grade>, add: (Grade) -> Unit, delete: (Int) -> Unit) {
    var dialog by remember { mutableStateOf(false) }
    val avg = remember(list) { if (list.isEmpty()) null else list.map { it.mark }.average() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column { Text("Средний балл", style = MaterialTheme.typography.titleMedium); Text(avg?.let { "%.2f".format(it) } ?: "—") }
            FilledTonalButton(onClick = { dialog = true }) { Icon(Icons.Default.Add, null); Text("Добавить") }
        }
        if (list.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Оценок пока нет") }
        else LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(list) { i, g -> Card { Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(g.subject, fontWeight = FontWeight.SemiBold); Text(g.date, style = MaterialTheme.typography.bodySmall) }
                Text(g.mark.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                IconButton(onClick = { delete(i) }) { Icon(Icons.Default.DeleteOutline, "Удалить") }
            } } }
        }
    }
    if (dialog) GradeDialog({ dialog = false }, { add(it); dialog = false })
}
@Composable
private fun GradeDialog(close: () -> Unit, save: (Grade) -> Unit) {
    var subject by remember { mutableStateOf("") }; var mark by remember { mutableStateOf("5") }; var date by remember { mutableStateOf("") }
    val valid = subject.isNotBlank() && mark.toIntOrNull() in 2..5
    AlertDialog(onDismissRequest = close, title = { Text("Добавить оценку") }, text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(subject, { subject = it }, label = { Text("Предмет") }, singleLine = true)
        OutlinedTextField(mark, { mark = it.filter(Char::isDigit).take(1) }, label = { Text("Оценка 2–5") }, singleLine = true)
        OutlinedTextField(date, { date = it }, label = { Text("Дата (необязательно)") }, singleLine = true)
    } }, confirmButton = { TextButton(enabled = valid, onClick = { save(Grade(subject.trim(), mark.toInt(), date.ifBlank { "Дата не указана" })) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } })
}

@Composable
private fun TasksScreen(list: List<Task>, add: (Task) -> Unit, toggle: (Int) -> Unit, delete: (Int) -> Unit) {
    var dialog by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Домашние задания", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            FilledTonalButton(onClick = { dialog = true }) { Icon(Icons.Default.Add, null); Text("Добавить") }
        }
        if (list.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Список пуст — добавь задание") }
        else LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(list) { i, task -> Card { Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(task.done, { toggle(i) })
                Column(Modifier.weight(1f)) { Text(task.subject, fontWeight = FontWeight.SemiBold); Text(task.text); if (task.done) Text("Выполнено", color = MaterialTheme.colorScheme.primary) }
                IconButton(onClick = { delete(i) }) { Icon(Icons.Default.DeleteOutline, "Удалить") }
            } } }
        }
    }
    if (dialog) TaskDialog({ dialog = false }, { add(it); dialog = false })
}
@Composable
private fun TaskDialog(close: () -> Unit, save: (Task) -> Unit) {
    var subject by remember { mutableStateOf("") }; var text by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = close, title = { Text("Новое задание") }, text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(subject, { subject = it }, label = { Text("Предмет") }, singleLine = true)
        OutlinedTextField(text, { text = it }, label = { Text("Что задали") }, minLines = 3)
    } }, confirmButton = { TextButton(enabled = subject.isNotBlank() && text.isNotBlank(), onClick = { save(Task(subject.trim(), text.trim(), false)) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } })
}

@Composable
private fun ChatScreen(messages: List<ChatMessage>, sending: Boolean, error: String, send: (String) -> Unit, settings: () -> Unit) {
    var input by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        if (messages.isEmpty()) InfoCard("ИИ-помощник", "Добавь API-ключ в настройках. Чат поддерживает API с форматом OpenAI Chat Completions.")
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(messages) { _, msg ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (msg.user) Arrangement.End else Arrangement.Start) {
                    Surface(color = if (msg.user) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp), modifier = Modifier.widthIn(max = 300.dp)) {
                        Text(msg.text, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            if (sending) item { Text("ИИ отвечает…", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, modifier = Modifier.weight(1f), placeholder = { Text("Напиши сообщение…") }, maxLines = 4)
            IconButton(onClick = { settings() }) { Icon(Icons.Default.Settings, "Настройки") }
            IconButton(enabled = !sending && input.isNotBlank(), onClick = { val m = input.trim(); input = ""; send(m) }) { Icon(Icons.Default.Send, "Отправить") }
        }
    }
}

@Composable
private fun SettingsScreen(context: Context) {
    val p = remember { prefs(context) }
    var endpoint by remember { mutableStateOf(p.getString("api_endpoint", "https://openrouter.ai/api/v1/chat/completions") ?: "") }
    var model by remember { mutableStateOf(p.getString("ai_model", "openai/gpt-4o-mini") ?: "") }
    var key by remember { mutableStateOf(decryptSecret(p.getString("api_key_enc", "") ?: "")) }
    var saved by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Внешний вид", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        item { InfoCard("Тема", "Сейчас используется тёмная тема. Настройка светлой темы добавится позже.") }
        item { Text("ИИ-помощник", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        item { OutlinedTextField(key, { key = it; saved = false }, modifier = Modifier.fillMaxWidth(), label = { Text("API-ключ") }, visualTransformation = PasswordVisualTransformation(), singleLine = true) }
        item { OutlinedTextField(endpoint, { endpoint = it; saved = false }, modifier = Modifier.fillMaxWidth(), label = { Text("API endpoint") }, supportingText = { Text("Полный URL совместимого Chat Completions API") }) }
        item { OutlinedTextField(model, { model = it; saved = false }, modifier = Modifier.fillMaxWidth(), label = { Text("Модель") }, singleLine = true) }
        item { Button(onClick = {
            p.edit().putString("api_key_enc", encryptSecret(key)).putString("api_endpoint", endpoint.trim())
                .putString("ai_model", model.trim()).apply(); saved = true
        }, modifier = Modifier.fillMaxWidth(), enabled = endpoint.startsWith("https://") && model.isNotBlank()) { Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text("Сохранить настройки") } }
        if (saved) item { Text("Настройки сохранены на устройстве.", color = MaterialTheme.colorScheme.primary) }
        item { Text("Безопасность", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        item { InfoCard("Хранение ключа", "Ключ шифруется Android Keystore и хранится только на этом телефоне. Не отправляй его в чат и не публикуй в GitHub. Запросы отправляются напрямую на указанный API.") }
        item { Text("КИАСУО", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        item { InfoCard("Официальный вход", "Авторизация выполняется на официальном сайте через ЕСИА. Автоматическая синхронизация появится только после подтверждения доступного официального интерфейса интеграции.") }
        item { OutlinedButton(onClick = { openDiary(context) }, modifier = Modifier.fillMaxWidth()) { Text("Открыть официальный КИАСУО") } }
    }
}
@Composable
private fun SimpleScreen(title: String, body: String, button: String, action: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        InfoCard(title, body)
        Button(onClick = action, modifier = Modifier.fillMaxWidth()) { Text(button) }
    }
}
@Composable
private fun InfoCard(title: String, body: String) {
    Card(shape = RoundedCornerShape(18.dp)) { Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } }
}

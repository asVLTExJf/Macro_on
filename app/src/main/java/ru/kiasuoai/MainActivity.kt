package ru.kiasuoai

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private enum class Tab(val label: String, val icon: ImageVector) {
    Home("Главная", Icons.Default.Home), Grades("Оценки", Icons.Default.School),
    Schedule("Расписание", Icons.Default.CalendarMonth), Tasks("Задания", Icons.Default.MenuBook),
    Assistant("ИИ", Icons.Default.AutoAwesome)
}
private data class Grade(val subject: String, val mark: Int, val date: String)
private data class Task(val subject: String, val text: String, val done: Boolean)
private const val PREFS = "kiasuo_ai"
private const val DIARY = "https://pwa.kiasuo.ru/"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

private fun readGrades(c: Context): List<Grade> = try {
    val a = JSONArray(c.getSharedPreferences(PREFS, 0).getString("grades", "[]"))
    (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Grade(o.getString("s"), o.getInt("m"), o.getString("d"))
    }
} catch (_: Exception) { emptyList() }

private fun writeGrades(c: Context, list: List<Grade>) {
    val a = JSONArray()
    list.forEach { a.put(JSONObject().put("s", it.subject).put("m", it.mark).put("d", it.date)) }
    c.getSharedPreferences(PREFS, 0).edit().putString("grades", a.toString()).apply()
}

private fun readTasks(c: Context): List<Task> = try {
    val a = JSONArray(c.getSharedPreferences(PREFS, 0).getString("tasks", "[]"))
    (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Task(o.getString("s"), o.getString("t"), o.optBoolean("done"))
    }
} catch (_: Exception) { emptyList() }

private fun writeTasks(c: Context, list: List<Task>) {
    val a = JSONArray()
    list.forEach { a.put(JSONObject().put("s", it.subject).put("t", it.text).put("done", it.done)) }
    c.getSharedPreferences(PREFS, 0).edit().putString("tasks", a.toString()).apply()
}

@Composable
private fun App() {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(Tab.Home) }
    val grades = remember { mutableStateListOf<Grade>().apply { addAll(readGrades(context)) } }
    val tasks = remember { mutableStateListOf<Task>().apply { addAll(readTasks(context)) } }
    val avg = if (grades.isEmpty()) null else grades.map { it.mark }.average()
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
                        label = { Text(t.label, fontSize = 10.sp) })
                }
            }
        }) { pad ->
            LazyColumn(Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Text("KIASUO AI", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Твой школьный помощник", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item {
                    when (tab) {
                        Tab.Home -> Home(avg, grades.size, tasks.count { !it.done }, { openDiary(context) },
                            { tab = Tab.Grades }, { tab = Tab.Tasks })
                        Tab.Grades -> Grades(grades,
                            { g -> grades.add(0, g); writeGrades(context, grades) },
                            { i -> grades.removeAt(i); writeGrades(context, grades) })
                        Tab.Schedule -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Empty("Расписание пока не загружено", "Актуальное расписание можно открыть в официальном дневнике.")
                            Button(onClick = { openDiary(context) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.OpenInBrowser, null); Spacer(Modifier.width(8.dp)); Text("Открыть КИАСУО")
                            }
                        }
                        Tab.Tasks -> Tasks(tasks,
                            { t -> tasks.add(0, t); writeTasks(context, tasks) },
                            { i -> tasks[i] = tasks[i].copy(done = !tasks[i].done); writeTasks(context, tasks) },
                            { i -> tasks.removeAt(i); writeTasks(context, tasks) })
                        Tab.Assistant -> Empty("ИИ-помощник", "Подключение ИИ-сервиса будет отдельным этапом. Не вставляй API-ключи в приложение.")
                    }
                }
                item {
                    Text("Локальные записи хранятся на телефоне. Автоматическая синхронизация с КИАСУО пока не подключена.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun openDiary(c: Context) {
    c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DIARY)))
}

@Composable
private fun Home(avg: Double?, count: Int, pending: Int, open: () -> Unit, grades: () -> Unit, tasks: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Добро пожаловать!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("Открой дневник или веди свои школьные записи здесь.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = open, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.OpenInBrowser, null); Spacer(Modifier.width(8.dp)); Text("Открыть КИАСУО")
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Card(onClick = grades, modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Star, null, tint = MaterialTheme.colorScheme.primary)
                    Text(avg?.let { "%.2f".format(it) } ?: "—", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("Средний балл", style = MaterialTheme.typography.bodySmall)
                }
            }
            Card(onClick = tasks, modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.MenuBook, null, tint = MaterialTheme.colorScheme.primary)
                    Text(pending.toString(), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("Незакрытых заданий", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Text(count.toString() + " оценок добавлено вручную", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Empty("Важно", "Приложение пока не считывает оценки и задания автоматически. Введённые записи не являются данными из дневника.")
    }
}

@Composable
private fun Grades(list: List<Grade>, add: (Grade) -> Unit, delete: (Int) -> Unit) {
    var dialog by remember { mutableStateOf(false) }
    val avg = if (list.isEmpty()) null else list.map { it.mark }.average()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Оценки", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Средний балл: " + (avg?.let { "%.2f".format(it) } ?: "—"))
            }
            FilledTonalButton(onClick = { dialog = true }) { Icon(Icons.Default.Add, null); Text("Добавить") }
        }
        if (list.isEmpty()) Empty("Оценок пока нет", "Добавь оценки вручную.")
        list.forEachIndexed { i, g ->
            Card {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.subject, fontWeight = FontWeight.SemiBold)
                        Text(g.date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(g.mark.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { delete(i) }) { Icon(Icons.Default.DeleteOutline, "Удалить") }
                }
            }
        }
    }
    if (dialog) GradeDialog({ dialog = false }, { add(it); dialog = false })
}

@Composable
private fun GradeDialog(close: () -> Unit, save: (Grade) -> Unit) {
    var subject by remember { mutableStateOf("") }
    var mark by remember { mutableStateOf("5") }
    var date by remember { mutableStateOf("") }
    val valid = subject.isNotBlank() && (mark.toIntOrNull() in 2..5)
    AlertDialog(onDismissRequest = close, title = { Text("Добавить оценку") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(subject, { subject = it }, label = { Text("Предмет") }, singleLine = true)
            OutlinedTextField(mark, { mark = it.filter(Char::isDigit).take(1) }, label = { Text("Оценка от 2 до 5") }, singleLine = true)
            OutlinedTextField(date, { date = it }, label = { Text("Дата (необязательно)") }, singleLine = true)
        } },
        confirmButton = { TextButton(enabled = valid, onClick = { save(Grade(subject.trim(), mark.toInt(), date.ifBlank { "Дата не указана" })) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } })
}

@Composable
private fun Tasks(list: List<Task>, add: (Task) -> Unit, toggle: (Int) -> Unit, delete: (Int) -> Unit) {
    var dialog by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Домашние задания", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            FilledTonalButton(onClick = { dialog = true }) { Icon(Icons.Default.Add, null); Text("Добавить") }
        }
        if (list.isEmpty()) Empty("Список пуст", "Добавь задание — оно сохранится на телефоне.")
        list.forEachIndexed { i, task ->
            Card {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(task.done, { toggle(i) })
                    Column(Modifier.weight(1f)) {
                        Text(task.subject, fontWeight = FontWeight.SemiBold)
                        Text(task.text, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (task.done) Text("Выполнено", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { delete(i) }) { Icon(Icons.Default.DeleteOutline, "Удалить") }
                }
            }
        }
    }
    if (dialog) TaskDialog({ dialog = false }, { add(it); dialog = false })
}

@Composable
private fun TaskDialog(close: () -> Unit, save: (Task) -> Unit) {
    var subject by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    val valid = subject.isNotBlank() && text.isNotBlank()
    AlertDialog(onDismissRequest = close, title = { Text("Новое задание") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(subject, { subject = it }, label = { Text("Предмет") }, singleLine = true)
            OutlinedTextField(text, { text = it }, label = { Text("Что задали") }, minLines = 3)
        } },
        confirmButton = { TextButton(enabled = valid, onClick = { save(Task(subject.trim(), text.trim(), false)) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } })
}

@Composable
private fun Empty(title: String, message: String) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

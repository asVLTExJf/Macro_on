package ru.kiasuoai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class Section(val title: String, val icon: ImageVector) {
    Home("Главная", Icons.Default.Home),
    Grades("Оценки", Icons.Default.School),
    Schedule("Расписание", Icons.Default.CalendarMonth),
    Homework("Задания", Icons.Default.MenuBook),
    Assistant("ИИ-помощник", Icons.Default.AutoAwesome)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { KiasuoApp() }
    }
}

@Composable
private fun KiasuoApp() {
    var selected by remember { mutableStateOf(Section.Home) }
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = androidx.compose.ui.graphics.Color(0xFF9BB8FF),
            secondary = androidx.compose.ui.graphics.Color(0xFFB9A6FF),
            background = androidx.compose.ui.graphics.Color(0xFF10131B),
            surface = androidx.compose.ui.graphics.Color(0xFF191E29)
        )
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    Section.entries.forEach { section ->
                        NavigationBarItem(
                            selected = selected == section,
                            onClick = { selected = section },
                            icon = { Icon(section.icon, contentDescription = section.title) },
                            label = { Text(section.title, fontSize = 10.sp) }
                        )
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text("KIASUO AI", style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold)
                    Text("Твой школьный помощник", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item {
                    when (selected) {
                        Section.Home -> HomeContent()
                        Section.Grades -> PlaceholderContent(
                            "Оценки", "Здесь появятся оценки и средний балл после подключения дневника.",
                            Icons.Default.School
                        )
                        Section.Schedule -> PlaceholderContent(
                            "Расписание", "Здесь будет расписание уроков и изменения в нём.",
                            Icons.Default.CalendarMonth
                        )
                        Section.Homework -> PlaceholderContent(
                            "Домашние задания", "Здесь будут собраны задания по предметам и срокам.",
                            Icons.Default.MenuBook
                        )
                        Section.Assistant -> PlaceholderContent(
                            "ИИ-помощник", "Чат пока не подключён к ИИ-сервису. Подключение добавим отдельно, без хранения пароля от Госуслуг.",
                            Icons.Default.AutoAwesome
                        )
                    }
                }
                item {
                    Text(
                        "Пока демонстрационная версия. Данные КИАСУО ещё не подключены.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeContent() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Добро пожаловать!", style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold)
                Text("Подключение к электронному дневнику ещё не настроено.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                AssistChip(
                    onClick = {},
                    label = { Text("Данные пока не загружены") },
                    leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryCard("Средний балл", "—", Icons.Default.Star, Modifier.weight(1f))
            SummaryCard("Задания", "—", Icons.Default.MenuBook, Modifier.weight(1f))
        }
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Следующий шаг", fontWeight = FontWeight.SemiBold)
                Text("Сначала проверим доступный способ безопасно получать данные из КИАСУО. До этого приложение не показывает выдуманные оценки или уроки.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SummaryCard(title: String, value: String, icon: ImageVector, modifier: Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surface
    ), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(value, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PlaceholderContent(title: String, description: String, icon: ImageVector) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

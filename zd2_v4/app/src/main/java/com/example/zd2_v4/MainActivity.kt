package com.example.zd2_v4

import android.app.AlertDialog
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import java.util.UUID
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private lateinit var db: TaskDatabase
    private lateinit var profile: Profile
    private val worker = Executors.newSingleThreadExecutor()

    private var screen by mutableStateOf("login")
    private var formBack by mutableStateOf("menu")
    private var busy by mutableStateOf(false)
    private var tasks by mutableStateOf(emptyList<Task>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = Room.databaseBuilder(applicationContext, TaskDatabase::class.java, "organizer.db").build()
        profile = Profile(this)
        screen = savedInstanceState?.getString("screen") ?: "login"
        formBack = savedInstanceState?.getString("formBack") ?: "menu"
        if (screen == "tasks") showTasks()

        setContent {
            MaterialTheme {
                BackHandler(screen != "login" && !busy) {
                    when (screen) {
                        "menu" -> screen = "login"
                        "form" -> screen = formBack
                        else -> screen = "menu"
                    }
                }
                when (screen) {
                    "menu" -> MenuScreen()
                    "form" -> FormScreen()
                    "tasks" -> TasksScreen()
                    else -> LoginScreen()
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("screen", screen)
        outState.putString("formBack", formBack)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        worker.execute { db.close() }
        worker.shutdown()
        super.onDestroy()
    }

    @Composable
    private fun LoginScreen() {
        var name by rememberSaveable { mutableStateOf("") }
        var password by rememberSaveable { mutableStateOf("") }
        FormPage("Органайзер") {
            Field("Имя", name, { name = it.take(30) })
            Field("Пароль", password, { password = it.take(64) }, password = true)
            Action("Войти") {
                val userName = name.trim()
                val enteredPassword = password
                if (userName.isBlank() || enteredPassword.isBlank()) {
                    message("Заполните имя и пароль")
                } else {
                    runJob("Ошибка входа", { profile.login(userName, enteredPassword) }) { valid ->
                        if (valid) screen = "menu"
                        else message("Неверное имя или пароль")
                    }
                }
            }
        }
    }

    @Composable
    private fun MenuScreen() {
        FormPage("Меню") {
            Action("+  Новое дело") { openForm("menu") }
            Action("≡  Мои дела") { showTasks() }
        }
    }

    @Composable
    private fun FormScreen() {
        var title by rememberSaveable { mutableStateOf("") }
        var note by rememberSaveable { mutableStateOf("") }
        FormPage("Новое дело") {
            Field("Название", title, { title = it.take(80) })
            Field("Заметка", note, { note = it.take(120) })
            Action("Сохранить") {
                val name = title.trim()
                if (name.isBlank()) {
                    message("Введите название")
                } else {
                    val task = Task(UUID.randomUUID().toString(), name, note.trim())
                    runJob("Ошибка записи", { db.tasks().add(task) }) { showTasks() }
                }
            }
            Action("Назад") { screen = formBack }
        }
    }

    @Composable
    private fun TasksScreen() {
        val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
        Scaffold(positionIndicator = { PositionIndicator(scalingLazyListState = listState) }) {
            ScalingLazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                autoCentering = null,
                contentPadding = PaddingValues(start = 30.dp, end = 30.dp, top = 29.dp, bottom = 29.dp)
            ) {
                item { Text("Мои дела", style = MaterialTheme.typography.title2) }
                item { Action("+  Новое дело") { openForm("tasks") } }
                item { Action("☆  Праздник") { addHoliday() } }
                if (tasks.isEmpty()) {
                    item { Text(if (busy) "Загрузка…" else "Список пуст") }
                }
                items(tasks, key = { it.id }) { task ->
                    Action(task.title, task.note) { confirmDelete(task) }
                }
                item { Action("Меню") { screen = "menu" } }
            }
        }
    }

    private fun openForm(back: String) {
        formBack = back
        screen = "form"
    }

    private fun showTasks() {
        screen = "tasks"
        runJob("Ошибка чтения", { db.tasks().all() }) { tasks = it }
    }

    private fun addHoliday() {
        runJob("Не удалось сохранить праздник", {
            val result = Holidays.next()
            val added = db.tasks().add(result.task) != -1L
            Triple(added, result.fromNetwork, db.tasks().all())
        }) { (added, fromNetwork, list) ->
            tasks = list
            if (!added) message("Праздник уже есть")
            else if (fromNetwork) message("Праздник загружен из интернета")
            else message("Добавлено из календаря на часах")
        }
    }

    private fun confirmDelete(task: Task) {
        AlertDialog.Builder(this)
            .setMessage("Удалить дело?")
            .setNegativeButton("Нет", null)
            .setPositiveButton("Да") { _, _ ->
                runJob("Ошибка удаления", {
                    db.tasks().remove(task.id)
                    db.tasks().all()
                }) { tasks = it }
            }
            .show()
    }

    // База и сеть работают в фоне, состояние Compose обновляется в основном потоке.
    private fun <T> runJob(error: String, job: () -> T, done: (T) -> Unit) {
        if (busy) return
        busy = true
        worker.execute {
            val result = runCatching { job() }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                busy = false
                result.onSuccess(done).onFailure { message(error) }
            }
        }
    }

    @Composable
    private fun FormPage(title: String, content: @Composable () -> Unit) {
        Box(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colors.background),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp, vertical = 29.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(title, style = MaterialTheme.typography.title2)
                content()
            }
        }
    }

    @Composable
    private fun Field(hint: String, value: String, onChange: (String) -> Unit, password: Boolean = false) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            enabled = !busy,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else KeyboardType.Text),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            textStyle = MaterialTheme.typography.body2.copy(color = Color.White),
            cursorBrush = SolidColor(MaterialTheme.colors.primary),
            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
            decorationBox = { input ->
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp)
                        .background(MaterialTheme.colors.surface, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) Text(hint, color = MaterialTheme.colors.onSurfaceVariant)
                    input()
                }
            }
        )
    }

    @Composable
    private fun Action(title: String, note: String = "", onClick: () -> Unit) {
        Chip(
            onClick = onClick,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            secondaryLabel = if (note.isBlank()) null else {
                { Text(note, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        )
    }

    private fun message(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
}

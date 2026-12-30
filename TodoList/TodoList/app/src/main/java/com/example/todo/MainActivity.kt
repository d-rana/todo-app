package com.example.todo

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

class MainActivity : ComponentActivity() {
    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33 && savedInstanceState == null) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = colors) { TodoScreen() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen() {
    val tasks = TaskRepository.tasks
    var adding by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val progress by animateFloatAsState(
        targetValue = if (tasks.isEmpty()) 0f else tasks.count { it.done } / tasks.size.toFloat(),
        animationSpec = tween(600),
        label = "progress",
    )

    Scaffold(
        topBar = { TopAppBar(title = { Text("TODO list") }) },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add task")
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            if (tasks.isEmpty()) {
                EmptyState()
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Unfinished first. animateItem() slides rows to their new place.
                    items(tasks.sortedBy { it.done }, key = { it.id }) { task ->
                        TaskRow(
                            task = task,
                            modifier = Modifier.animateItem(),
                            onDelete = {
                                val removed = TaskRepository.remove(task.id)
                                if (removed != null) scope.launch {
                                    val result = snackbar.showSnackbar(
                                        message = "Task deleted",
                                        actionLabel = "Undo",
                                        duration = SnackbarDuration.Short,
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        TaskRepository.restore(removed)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (adding) AddTaskDialog(onClose = { adding = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskRow(task: Task, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dismiss = rememberSwipeToDismissBoxState(
        confirmValueChange = {
            if (it != SwipeToDismissBoxValue.Settled) onDelete()
            true
        }
    )
    val color by animateColorAsState(
        if (task.done) MaterialTheme.colorScheme.surfaceVariant
        else MaterialTheme.colorScheme.primaryContainer,
        tween(400),
        label = "color",
    )
    val bounce by animateFloatAsState(
        if (task.done) 1.2f else 1f,
        spring(dampingRatio = Spring.DampingRatioHighBouncy),
        label = "bounce",
    )

    SwipeToDismissBox(
        state = dismiss,
        modifier = modifier,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(12.dp))
                    .padding(horizontal = 24.dp),
                contentAlignment =
                    if (dismiss.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                        Alignment.CenterStart
                    } else {
                        Alignment.CenterEnd
                    },
            ) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
        },
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = color)) {
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = task.done,
                    onCheckedChange = { TaskRepository.setDone(task.id, it) },
                    modifier = Modifier.scale(bounce),
                )
                Column(Modifier.weight(1f).animateContentSize()) {
                    Text(
                        task.title,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (task.done) TextDecoration.LineThrough else null,
                    )
                    AnimatedVisibility(visible = task.remindAt != null && !task.done) {
                        Text(
                            task.remindAt?.let { "⏰ " + formatTime(context, it) } ?: "",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete task")
                }
            }
        }
    }
}

@Composable
fun EmptyState() {
    val float by rememberInfiniteTransition(label = "idle").animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
        label = "float",
    )
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("📝", style = MaterialTheme.typography.displayLarge, modifier = Modifier.offset(y = float.dp))
        Spacer(Modifier.height(16.dp))
        Text("No tasks yet. Tap + to add one.")
    }
}

@Composable
fun AddTaskDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    var title by rememberSaveable { mutableStateOf("") }
    var remindAt by rememberSaveable { mutableStateOf<Long?>(null) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("New task") },
        text = {
            Column(Modifier.animateContentSize()) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What needs doing?") },
                )
                TextButton(onClick = { pickTime(context) { remindAt = it } }) {
                    Text(remindAt?.let { "⏰ " + formatTime(context, it) } ?: "Set reminder")
                }
                if (remindAt != null && !Reminders.canBeExact(context)) {
                    TextButton(onClick = { openAlarmSettings(context) }) {
                        Text("Reminder may be late. Allow exact alarms")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    TaskRepository.add(title.trim(), remindAt)
                    onClose()
                },
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}

private fun formatTime(context: Context, millis: Long): String =
    DateFormat.getMediumDateFormat(context).format(Date(millis)) + ", " +
        DateFormat.getTimeFormat(context).format(Date(millis))

private fun pickTime(context: Context, onPicked: (Long) -> Unit) {
    val c = Calendar.getInstance()
    DatePickerDialog(context, { _, year, month, day ->
        TimePickerDialog(context, { _, hour, minute ->
            c.set(year, month, day, hour, minute, 0)
            c.set(Calendar.MILLISECOND, 0)
            if (c.timeInMillis > System.currentTimeMillis()) {
                onPicked(c.timeInMillis)
            } else {
                Toast.makeText(context, "Pick a time in the future", Toast.LENGTH_SHORT).show()
            }
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), DateFormat.is24HourFormat(context)).show()
    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
}

private fun openAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= 31) {
        context.startActivity(
            Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:" + context.packageName),
            )
        )
    }
}

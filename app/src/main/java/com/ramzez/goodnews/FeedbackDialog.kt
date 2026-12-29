package com.ramzez.goodnews

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private enum class FeedbackType(val label: String) {
    SUGGESTION("Предложение"),
    BUG("Ошибка")
}

@Composable
internal fun FeedbackDialog(close: () -> Unit) {
    val context = LocalContext.current
    val recipient = BuildConfig.FEEDBACK_EMAIL
    var type by rememberSaveable { mutableStateOf(FeedbackType.SUGGESTION) }
    var message by rememberSaveable { mutableStateOf("") }
    var noMailApp by rememberSaveable { mutableStateOf(false) }

    fun openEmail() {
        val subject = "Good News · ${type.label}"
        val body = buildString {
            appendLine(message.trim())
            appendLine()
            appendLine("Good News ${BuildConfig.VERSION_NAME}")
            append("Android ${Build.VERSION.RELEASE}")
        }
        val uri = Uri.parse("mailto:${Uri.encode(recipient, "@")}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
        try {
            context.startActivity(Intent(Intent.ACTION_SENDTO, uri))
            noMailApp = false
        } catch (_: ActivityNotFoundException) {
            noMailApp = true
        }
    }

    AlertDialog(
        onDismissRequest = close,
        title = { Text("Предложения и ошибки") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Тип сообщения", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeedbackType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(option.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = message, onValueChange = { message = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Сообщение") }, minLines = 4, maxLines = 6
                )
                if (recipient.isNotBlank()) {
                    Text("Получатель: $recipient", style = MaterialTheme.typography.bodySmall)
                    Text("Письмо откроется в почтовом приложении. Вы сможете проверить его перед отправкой.",
                        style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("Адрес для обратной связи пока не указан.", style = MaterialTheme.typography.bodySmall)
                }
                if (noMailApp) {
                    Text("На устройстве нет приложения для отправки почты.",
                        color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = ::openEmail, enabled = message.isNotBlank() && recipient.isNotBlank()) {
                Text("Открыть письмо")
            }
        },
        dismissButton = { TextButton(onClick = close) { Text("Назад") } }
    )
}

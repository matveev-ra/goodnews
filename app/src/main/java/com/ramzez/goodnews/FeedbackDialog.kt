package com.ramzez.goodnews

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    var attachment by rememberSaveable { mutableStateOf<Uri?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val resolveAttachment = context.contentResolver
    val attachmentName by produceState<String?>(null, attachment) {
        value = null
        val uri = attachment ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                resolveAttachment.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            }.getOrNull()
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && type == FeedbackType.BUG) {
            if (uri.scheme == "content") {
                attachment = uri
                error = null
            } else {
                error = "Не удалось прикрепить изображение. Выберите другой файл."
            }
        }
    }

    fun openEmail() {
        val subject = "Good News · ${type.label}"
        val body = buildString {
            appendLine(message.trim())
            appendLine()
            appendLine("Good News ${BuildConfig.VERSION_NAME}")
            append("Android ${Build.VERSION.RELEASE}")
        }
        val mailto = Uri.parse("mailto:${Uri.encode(recipient, "@")}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
        try {
            val screenshot = attachment.takeIf { type == FeedbackType.BUG }
            val draft = if (screenshot == null) Intent(Intent.ACTION_SENDTO, mailto)
                else screenshotEmailIntent(context, screenshot, recipient, subject, body)
            context.startActivity(draft)
            error = null
        } catch (_: ActivityNotFoundException) {
            error = if (attachment == null) "На устройстве нет приложения для отправки почты."
                else "На устройстве нет почтового приложения, которое принимает вложения."
        } catch (_: SecurityException) {
            error = "Скриншот недоступен. Выберите его заново."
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
                            onClick = {
                                if (type != option) {
                                    type = option
                                    if (option != FeedbackType.BUG) attachment = null
                                    error = null
                                }
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = message, onValueChange = { message = it }, modifier = Modifier.fillMaxWidth(),
                    label = { Text("Сообщение") }, minLines = 4, maxLines = 6
                )
                if (type == FeedbackType.BUG) {
                    if (attachment != null) {
                        Text(attachmentName ?: "Скриншот прикреплён", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { picker.launch(arrayOf("image/*")) }) {
                            Text(if (attachment == null) "Прикрепить скриншот" else "Заменить")
                        }
                        if (attachment != null) {
                            TextButton(onClick = { attachment = null; error = null }) { Text("Убрать") }
                        }
                    }
                }
                if (recipient.isNotBlank()) {
                    Text("Получатель: $recipient", style = MaterialTheme.typography.bodySmall)
                    Text("Письмо откроется в почтовом приложении. Вы сможете проверить его перед отправкой.",
                        style = MaterialTheme.typography.bodySmall)
                } else {
                    Text("Адрес для обратной связи пока не указан.", style = MaterialTheme.typography.bodySmall)
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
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


private fun screenshotEmailIntent(
    context: Context, screenshot: Uri, recipient: String, subject: String, body: String
): Intent {
    val draft = Intent(Intent.ACTION_SEND).apply {
        type = context.contentResolver.getType(screenshot)?.takeIf { it.startsWith("image/") } ?: "image/*"
        putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
        putExtra(Intent.EXTRA_STREAM, screenshot)
        clipData = ClipData.newRawUri("Screenshot", screenshot)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val packages = context.packageManager.queryIntentActivities(
        Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")), PackageManager.MATCH_DEFAULT_ONLY
    ).map { it.activityInfo.packageName }.distinct()
    val targets = packages.mapNotNull { packageName ->
        Intent(draft).setPackage(packageName)
            .takeIf { it.resolveActivity(context.packageManager) != null }
    }
    val first = targets.firstOrNull() ?: throw ActivityNotFoundException()
    if (targets.size == 1) return first
    return Intent.createChooser(first, "Открыть письмо").putExtra(
        Intent.EXTRA_ALTERNATE_INTENTS, targets.drop(1).toTypedArray()
    )
}

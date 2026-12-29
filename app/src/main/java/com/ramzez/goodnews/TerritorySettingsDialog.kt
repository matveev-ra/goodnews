package com.ramzez.goodnews

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun TerritorySettingsDialog(
    data: TerritoryData,
    updates: AppUpdates,
    close: () -> Unit,
    editSteps: () -> Unit,
    openFeedback: () -> Unit,
    restore: (TerritoryData) -> Boolean
) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var restoreUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var candidate by remember { mutableStateOf<TerritoryData?>(null) }
    var writing by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    val busy = writing || restoreUri != null && candidate == null

    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val snapshot = data
            writing = true
            message = null
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        checkNotNull(resolver.openOutputStream(uri)).bufferedWriter(Charsets.UTF_8).use {
                            TerritoryBackup.write(snapshot, it)
                        }
                    }
                    message = "Резервная копия сохранена."
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    message = "Не удалось сохранить резервную копию."
                } finally {
                    writing = false
                }
            }
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            message = null
            restoreUri = uri
        }
    }
    LaunchedEffect(restoreUri) {
        val uri = restoreUri ?: return@LaunchedEffect
        try {
            candidate = withContext(Dispatchers.IO) {
                checkNotNull(resolver.openInputStream(uri)).bufferedReader(Charsets.UTF_8).use(TerritoryBackup::read)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (invalid: InvalidTerritoryBackup) {
            message = invalid.message
            restoreUri = null
        } catch (_: Exception) {
            message = "Не удалось прочитать файл. Проверьте, что это резервная копия Good News."
            restoreUri = null
        }
    }

    val preview = candidate
    if (preview != null) {
        val addresses = preview.territories.flatMap { it.groups }.flatMap { it.addresses }
        val dismissPreview = {
            candidate = null
            restoreUri = null
        }
        AlertDialog(
            onDismissRequest = dismissPreview,
            title = { Text("Восстановить из копии?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Участки: ${preview.territories.size} · Адреса: ${addresses.size} · Посещения: ${addresses.sumOf { it.visits.size }}")
                    Text("Копия заменит текущие участки, историю посещений и настройки шага.")
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (restore(preview)) {
                        dismissPreview()
                        message = "Данные восстановлены."
                    }
                }) { Text("Восстановить") }
            },
            dismissButton = { TextButton(onClick = dismissPreview) { Text("Отмена") } }
        )
    } else {
        AlertDialog(
            onDismissRequest = { if (!busy) close() },
            title = { Text("Настройки") },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(editSteps, Modifier.fillMaxWidth(), enabled = !busy) {
                        Text("Шаги для новых зон")
                    }
                    HorizontalDivider()
                    Text("Резервная копия", style = MaterialTheme.typography.titleSmall)
                    Text("В файле есть адреса, имена и заметки. Файл не зашифрован. Храните его в защищённом месте.")
                    Button(
                        onClick = {
                            val date = SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.ROOT).format(Date())
                            exportFile.launch("GoodNews-backup-$date.json")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy
                    ) { Text("Экспортировать данные") }
                    OutlinedButton(
                        onClick = { openFile.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy
                    ) { Text("Восстановить из файла") }
                    HorizontalDivider()
                    OutlinedButton(openFeedback, Modifier.fillMaxWidth(), enabled = !busy) {
                        Text("Предложения и ошибки")
                    }
                    HorizontalDivider()
                    UpdateSettings(updates, enabled = !busy)
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    message?.let { Text(it) }
                }
            },
            confirmButton = { TextButton(onClick = close, enabled = !busy) { Text("Готово") } }
        )
    }
}

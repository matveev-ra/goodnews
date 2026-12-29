package com.ramzez.goodnews

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class AppUpdates(
    val available: GitHubUpdate?,
    val message: String?,
    val busy: Boolean,
    val showPrompt: Boolean,
    val check: () -> Unit,
    val install: () -> Unit,
    val dismiss: () -> Unit
)

@Composable
internal fun rememberAppUpdates(): AppUpdates {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by rememberSaveable { mutableStateOf<GitHubUpdate?>(null) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var prompt by rememberSaveable { mutableStateOf(false) }
    var startupChecked by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    suspend fun perform(fallback: String?, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        try {
            action()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: UpdateException) {
            message = if (fallback == null) null else failure.message
        } catch (_: Exception) {
            message = fallback
        } finally {
            busy = false
        }
    }

    suspend fun check(manual: Boolean) {
        if (busy) return
        if (BuildConfig.GITHUB_UPDATE_REPOSITORY.isBlank()) {
            if (manual) message = "Источник обновлений пока не настроен."
            return
        }
        val fallback = if (manual) "Не удалось проверить обновления. Проверьте подключение и попробуйте ещё раз." else null
        perform(fallback) {
            update = withContext(Dispatchers.IO) {
                GitHubUpdates.check(BuildConfig.GITHUB_UPDATE_REPOSITORY, BuildConfig.VERSION_CODE)
            }
            if (manual) message = if (update == null) "У вас последняя версия." else null
            else prompt = update != null
        }
    }

    LaunchedEffect(Unit) {
        if (!startupChecked) {
            check(manual = false)
            startupChecked = true
        }
    }

    fun downloadAndOpen(release: GitHubUpdate) = scope.launch {
        perform("Не удалось скачать или открыть обновление.") {
            val file = withContext(Dispatchers.IO) { GitHubUpdates.download(context, release) }
            context.startActivity(GitHubUpdates.installer(context, file))
            prompt = false
        }
    }

    val requestInstall = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val release = update
        if (release != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (context.packageManager.canRequestPackageInstalls()) downloadAndOpen(release)
            else message = "Для установки нужно разрешить установку приложений из Good News."
        }
    }

    return AppUpdates(
        available = update,
        message = message,
        busy = busy,
        showPrompt = prompt,
        check = { scope.launch { check(manual = true) } },
        install = install@{
            val release = update ?: return@install
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                try {
                    requestInstall.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")))
                } catch (_: android.content.ActivityNotFoundException) {
                    message = "Разрешение на установку недоступно на этом устройстве."
                }
            } else {
                downloadAndOpen(release)
            }
        },
        dismiss = { prompt = false }
    )
}

@Composable
internal fun UpdateSettings(updates: AppUpdates, enabled: Boolean) {
    Text("Обновления", style = MaterialTheme.typography.titleSmall)
    Text("Установленная версия: ${BuildConfig.VERSION_NAME}")
    OutlinedButton(
        onClick = updates.check,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled && !updates.busy
    ) { Text("Проверить обновления") }
    updates.available?.let { Text("Доступно обновление ${it.version}.") }
    updates.message?.let { Text(it) }
    if (updates.available != null) {
        Button(
            onClick = updates.install, modifier = Modifier.fillMaxWidth(), enabled = enabled && !updates.busy
        ) { Text("Обновить") }
    }
    if (updates.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
}

@Composable
internal fun UpdatePrompt(updates: AppUpdates) {
    val available = updates.available ?: return
    AlertDialog(
        onDismissRequest = { if (!updates.busy) updates.dismiss() },
        title = { Text("Доступно обновление") },
        text = {
            if (updates.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Text(updates.message ?: "Доступна новая версия Good News ${available.version}.")
            }
        },
        confirmButton = {
            Button(onClick = updates.install, enabled = !updates.busy) { Text("Обновить") }
        },
        dismissButton = {
            TextButton(onClick = updates.dismiss, enabled = !updates.busy) { Text("Позже") }
        }
    )
}

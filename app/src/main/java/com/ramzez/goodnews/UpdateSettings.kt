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

@Composable
internal fun UpdateSettings(enabled: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var update by rememberSaveable { mutableStateOf<GitHubUpdate?>(null) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun perform(fallback: String, action: suspend () -> Unit) {
        busy = true
        message = null
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: UpdateException) {
                message = failure.message
            } catch (_: Exception) {
                message = fallback
            } finally {
                busy = false
            }
        }
    }

    fun downloadAndOpen(release: GitHubUpdate) {
        perform("Не удалось скачать или открыть обновление.") {
            val file = withContext(Dispatchers.IO) { GitHubUpdates.download(context, release) }
            context.startActivity(GitHubUpdates.installer(context, file))
        }
    }

    val requestInstall = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val release = update
        if (release != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            context.packageManager.canRequestPackageInstalls()
        ) {
            downloadAndOpen(release)
        }
    }

    Text("Обновления", style = MaterialTheme.typography.titleSmall)
    Text("Установленная версия: ${BuildConfig.VERSION_NAME}")
    OutlinedButton(
        onClick = {
            update = null
            if (BuildConfig.GITHUB_UPDATE_REPOSITORY.isBlank()) {
                message = "Источник обновлений пока не настроен."
            } else {
                perform("Не удалось проверить обновления. Проверьте подключение и попробуйте ещё раз.") {
                    update = withContext(Dispatchers.IO) {
                        GitHubUpdates.check(BuildConfig.GITHUB_UPDATE_REPOSITORY, BuildConfig.VERSION_CODE)
                    }
                    message = update?.let { "Доступно обновление ${it.version}." } ?: "У вас последняя версия."
                }
            }
        },
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled && !busy
    ) { Text("Проверить обновления") }
    message?.let { Text(it) }
    update?.let { release ->
        Button(
            onClick = {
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
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled && !busy
        ) { Text("Обновить") }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
}

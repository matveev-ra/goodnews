package com.ramzez.goodnews

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.InputStream
import java.io.Serializable
import java.net.URI
import javax.net.ssl.HttpsURLConnection

internal data class GitHubUpdate(val version: String, val code: Int, val url: String) : Serializable

internal class UpdateException(message: String) : IllegalStateException(message)

internal object GitHubUpdates {
    private const val MaxMetadataBytes = 1024 * 1024
    private const val MaxApkBytes = 256L * 1024 * 1024
    private val assetName = Regex("""goodnews-([1-9][0-9]*)\.apk""")
    private val downloadHosts = setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")

    suspend fun check(repository: String, installedCode: Int): GitHubUpdate? {
        val uri = URI("https://api.github.com/repos/$repository/releases/latest")
        val response = connect(uri, setOf("api.github.com"), "application/vnd.github+json")
        try {
            when (response.responseCode) {
                404 -> throw UpdateException("Опубликованный релиз не найден.")
                403, 429 -> throw UpdateException("GitHub временно ограничил запросы. Попробуйте позже.")
            }
            response.requireSuccess()
            val metadata = response.inputStream.use { input ->
                val buffer = java.io.ByteArrayOutputStream()
                input.copyWithin(MaxMetadataBytes.toLong()) { bytes, count -> buffer.write(bytes, 0, count) }
                buffer.toString(Charsets.UTF_8.name())
            }
            return parse(metadata, repository, installedCode)
        } finally {
            response.disconnect()
        }
    }

    internal fun parse(json: String, repository: String, installedCode: Int): GitHubUpdate? {
        val release = JsonParser.parseString(json).asJsonObject
        val version = release.get("tag_name").asString
        val assets = release.getAsJsonArray("assets")
        val candidate = assets.asSequence().mapNotNull { it as? JsonObject }.mapNotNull { asset ->
            val code = assetName.matchEntire(asset.get("name").asString)?.groupValues?.get(1)?.toIntOrNull()
                ?: return@mapNotNull null
            asset to code
        }.singleOrNull() ?: throw UpdateException("В релизе должен быть один файл goodnews-<код версии>.apk.")

        val (asset, code) = candidate
        if (code <= installedCode) return null
        val uri = URI(asset.get("browser_download_url").asString)
        val repositoryPath = "/$repository"
        val expectedSuffix = "/releases/download/$version/${asset.get("name").asString}"
        val validPath = uri.path?.let {
            it.startsWith("$repositoryPath/", ignoreCase = true) && it.drop(repositoryPath.length) == expectedSuffix
        } == true
        if (!uri.isTrusted(setOf("github.com")) || !validPath) {
            throw UpdateException("Адрес APK не соответствует репозиторию Good News.")
        }
        return GitHubUpdate(version, code, uri.toString())
    }

    suspend fun download(context: Context, update: GitHubUpdate): File {
        val directory = File(context.cacheDir, "updates")
        check(directory.isDirectory || directory.mkdirs())
        val partial = File.createTempFile("goodnews-part-", ".apk", directory)
        try {
            val response = connect(URI(update.url), downloadHosts, "application/octet-stream")
            try {
                response.requireSuccess()
                response.inputStream.use { input ->
                    partial.outputStream().buffered().use { output ->
                        input.copyWithin(MaxApkBytes) { bytes, count -> output.write(bytes, 0, count) }
                    }
                }
            } finally {
                response.disconnect()
            }
            currentCoroutineContext().ensureActive()
            verify(context, partial, update)
            return File(directory, "goodnews-update.apk").also {
                check(partial.renameTo(it))
            }
        } finally {
            partial.delete()
        }
    }

    fun installer(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        return Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    @Suppress("DEPRECATION")
    private fun verify(context: Context, file: File, update: GitHubUpdate) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else PackageManager.GET_SIGNATURES
        val installed = pm.getPackageInfo(context.packageName, flags)
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags)
            ?: throw UpdateException("Загруженный файл не является APK.")
        val code = PackageInfoCompat.getLongVersionCode(archive)
        if (archive.packageName != context.packageName || code != update.code.toLong() ||
            code <= PackageInfoCompat.getLongVersionCode(installed)
        ) {
            throw UpdateException("APK не соответствует ожидаемой версии Good News.")
        }
        val installedSigners = installed.signers()
        if (installedSigners.isEmpty() || archive.signers() != installedSigners) {
            throw UpdateException("Подпись APK отличается от установленной версии.")
        }
    }

    @Suppress("DEPRECATION")
    private fun PackageInfo.signers(): Set<Signature> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            signingInfo?.apkContentsSigners.orEmpty().toSet()
        } else {
            signatures.orEmpty().toSet()
        }

    private fun connect(start: URI, hosts: Set<String>, accept: String): HttpsURLConnection {
        var uri = start
        repeat(5) {
            if (!uri.isTrusted(hosts)) throw UpdateException("Недопустимый адрес загрузки.")
            val response = uri.toURL().openConnection() as HttpsURLConnection
            response.instanceFollowRedirects = false
            response.connectTimeout = 12_000
            response.readTimeout = 20_000
            response.setRequestProperty("Accept", accept)
            response.setRequestProperty("User-Agent", "GoodNews-Android")
            try {
                if (response.responseCode !in setOf(301, 302, 303, 307, 308)) return response
                uri = uri.resolve(response.getHeaderField("Location") ?: throw UpdateException("Некорректная ссылка GitHub."))
            } catch (failure: Exception) {
                response.disconnect()
                throw failure
            }
            response.disconnect()
        }
        throw UpdateException("Слишком много перенаправлений при загрузке.")
    }

    private fun URI.isTrusted(hosts: Set<String>) =
        scheme == "https" && host in hosts && userInfo == null && (port == -1 || port == 443)

    private fun HttpsURLConnection.requireSuccess() {
        if (responseCode != 200) throw UpdateException("GitHub вернул ошибку HTTP $responseCode.")
    }

    private suspend fun InputStream.copyWithin(limit: Long, write: (ByteArray, Int) -> Unit) {
        val buffer = ByteArray(16 * 1024)
        var size = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val count = read(buffer)
            if (count < 0) break
            size += count
            if (size > limit) throw UpdateException("Файл обновления слишком большой.")
            write(buffer, count)
        }
    }
}

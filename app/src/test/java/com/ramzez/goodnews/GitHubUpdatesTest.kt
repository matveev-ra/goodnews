package com.ramzez.goodnews

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class GitHubUpdatesTest {
    private val repository = "Example/GoodNews"
    private val download = "https://github.com/$repository/releases/download/v0.2.0/goodnews-2.apk"
    private val release = """
        {
          "tag_name": "v0.2.0",
          "assets": [
            {"name": "checksums.txt"},
            {"name": "goodnews-2.apk", "browser_download_url": "$download"}
          ]
        }
    """.trimIndent()

    @Test
    fun onlyOffersHigherAndroidVersionCode() {
        assertEquals(GitHubUpdate("v0.2.0", 2, download), GitHubUpdates.parse(release, "example/goodnews", 1))
        assertNull(GitHubUpdates.parse(release, repository, 2))
        assertNull(GitHubUpdates.parse(release, repository, 3))
    }

    @Test
    fun rejectsMissingOrMisroutedApk() {
        assertThrows(UpdateException::class.java) {
            GitHubUpdates.parse(release.replace("goodnews-2.apk", "app-debug.apk"), repository, 1)
        }
        assertThrows(UpdateException::class.java) {
            GitHubUpdates.parse(release.replace("https://github.com/", "https://example.com/"), repository, 1)
        }
        assertThrows(UpdateException::class.java) {
            GitHubUpdates.parse(release.replace("/Example/GoodNews/", "/Another/GoodNews/"), repository, 1)
        }
    }
}

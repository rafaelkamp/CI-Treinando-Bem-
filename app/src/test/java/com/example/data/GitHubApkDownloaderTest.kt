package com.example.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubApkDownloaderTest {
    @Test
    fun acceptsHttpsApkFromThisRepositoriesReleaseAssets() {
        assertTrue(
            isTrustedGitHubApkUrl(
                "https://github.com/rafaelkamp/CI-Treinando-Bem-/releases/download/v1.03-b4/app.apk"
            )
        )
    }

    @Test
    fun rejectsNonReleaseOrExternalDownloadUrls() {
        assertFalse(
            isTrustedGitHubApkUrl(
                "https://example.com/rafaelkamp/CI-Treinando-Bem-/releases/download/v1.03-b4/app.apk"
            )
        )
        assertFalse(
            isTrustedGitHubApkUrl(
                "http://github.com/rafaelkamp/CI-Treinando-Bem-/releases/download/v1.03-b4/app.apk"
            )
        )
        assertFalse(
            isTrustedGitHubApkUrl("https://github.com/rafaelkamp/CI-Treinando-Bem-/archive/main.zip")
        )
        assertFalse(
            isTrustedGitHubApkUrl(
                "https://user@github.com/rafaelkamp/CI-Treinando-Bem-/releases/download/v1.03-b4/app.apk"
            )
        )
        assertFalse(
            isTrustedGitHubApkUrl(
                "https://github.com:444/rafaelkamp/CI-Treinando-Bem-/releases/download/v1.03-b4/app.apk"
            )
        )
    }
}

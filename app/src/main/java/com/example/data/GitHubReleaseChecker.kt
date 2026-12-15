package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

const val GITHUB_OWNER = "rafaelkamp"
const val GITHUB_REPO = "CI-Treinando-Bem-"
const val GITHUB_REPO_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"

data class GitHubReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val notes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val publishedAt: String
)

sealed interface GitHubUpdateStatus {
    data object Idle : GitHubUpdateStatus
    data object Checking : GitHubUpdateStatus
    data class UpToDate(val latestTag: String?) : GitHubUpdateStatus
    data class UpdateAvailable(
        val release: GitHubReleaseInfo,
        val versionBadge: String
    ) : GitHubUpdateStatus
    data class Error(val message: String) : GitHubUpdateStatus
}

object GitHubReleaseChecker {

    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    suspend fun checkLatestRelease(
        installedVersionName: String = BuildConfig.VERSION_NAME,
        installedVersionCode: Int = BuildConfig.VERSION_CODE
    ): GitHubUpdateStatus = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(LATEST_RELEASE_API)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "TreinandoBem-Android/${BuildConfig.VERSION_NAME}")
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext GitHubUpdateStatus.UpToDate(latestTag = null)
            }
            if (code !in 200..299) {
                return@withContext GitHubUpdateStatus.Error(
                    "Não foi possível consultar o GitHub (código $code)."
                )
            }

            val bodyText = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(bodyText)
            if (json.optBoolean("draft", false)) {
                return@withContext GitHubUpdateStatus.UpToDate(latestTag = null)
            }

            val tagName = json.optString("tag_name", "").trim()
            val releaseName = json.optString("name", tagName).trim().ifBlank { tagName }
            val releaseNotes = json.optString("body", "").trim()
            val htmlUrl = json.optString("html_url", "$GITHUB_REPO_URL/releases").trim()
            val publishedAt = json.optString("published_at", "").trim()

            var apkUrl: String? = null
            var apkName: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                        apkName = name
                        break
                    }
                }
            }

            val release = GitHubReleaseInfo(
                tagName = tagName,
                releaseName = releaseName,
                notes = releaseNotes,
                htmlUrl = htmlUrl,
                apkDownloadUrl = apkUrl,
                apkFileName = apkName,
                publishedAt = publishedAt
            )

            if (isNewerRelease(tagName, releaseName, installedVersionName, installedVersionCode)) {
                GitHubUpdateStatus.UpdateAvailable(
                    release = release,
                    versionBadge = tagName.ifBlank { releaseName }
                )
            } else {
                GitHubUpdateStatus.UpToDate(latestTag = tagName.ifBlank { null })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GitHubUpdateStatus.Error(
                e.localizedMessage ?: "Sem conexão para verificar atualizações no GitHub."
            )
        } finally {
            connection?.disconnect()
        }
    }

    internal fun isNewerRelease(
        tagName: String,
        releaseName: String,
        installedVersionName: String,
        installedVersionCode: Int
    ): Boolean {
        val remoteSemver = parseVersionParts(tagName).ifEmpty { parseVersionParts(releaseName) }
        val localSemver = parseVersionParts(installedVersionName)
        val semverCompare = compareVersionParts(remoteSemver, localSemver)
        if (semverCompare > 0) return true
        if (semverCompare < 0) return false

        val remoteBuild = parseBuildNumber(tagName) ?: parseBuildNumber(releaseName)
        return remoteBuild != null && remoteBuild > installedVersionCode
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
            .trim()
        val match = Regex("""\d+(?:\.\d+)*""").find(cleaned) ?: return emptyList()
        return match.value.split(".").mapNotNull { it.toIntOrNull() }
    }

    private fun parseBuildNumber(raw: String): Int? {
        val patterns = listOf(
            Regex("""[-+]b(\d+)""", RegexOption.IGNORE_CASE),
            Regex("""\+(\d+)"""),
            Regex("""build[\s._:-]*(\d+)""", RegexOption.IGNORE_CASE)
        )
        for (pattern in patterns) {
            val found = pattern.find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (found != null) return found
        }
        return null
    }

    private fun compareVersionParts(remote: List<Int>, local: List<Int>): Int {
        if (remote.isEmpty() || local.isEmpty()) return 0
        val maxLen = maxOf(remote.size, local.size)
        for (i in 0 until maxLen) {
            val r = remote.getOrElse(i) { 0 }
            val l = local.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }
}

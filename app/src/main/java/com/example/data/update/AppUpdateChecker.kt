package com.example.data.update

import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class AppUpdateInfo(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val apkDownloadUrl: String,
    val releaseNotes: String,
    val isForceUpdate: Boolean,
    val sourceLabel: String = "GitHub Releases"
) {
    val isNewerThanCurrent: Boolean
        get() {
            val hasValidUrl = apkDownloadUrl.startsWith("http://", ignoreCase = true) ||
                apkDownloadUrl.startsWith("https://", ignoreCase = true)
            if (!hasValidUrl) return false
            val semverComparison = AppUpdateChecker.compareVersionNames(latestVersionName, BuildConfig.VERSION_NAME)
            return when {
                semverComparison != null -> semverComparison > 0
                else -> latestVersionCode > BuildConfig.VERSION_CODE
            }
        }
}

class AppUpdateChecker(
    private val context: Context,
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        context = context.applicationContext,
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkForUpdate(): Result<AppUpdateInfo?> {
        return try {
            val configuredSlug = context.getString(R.string.github_repo_slug).trim()
                .takeIf { isValidRepoSlug(it) }
            val cachedSlug = prefs.getString(KEY_CACHED_REPO_SLUG, null)
                ?.trim()
                ?.takeIf { isValidRepoSlug(it) }

            val firestoreInfo = fetchFirestoreLatestSafely()
            val discoveredSlug = configuredSlug
                ?: extractGitHubRepoSlug(firestoreInfo?.apkDownloadUrl.orEmpty())?.also { slug ->
                    prefs.edit().putString(KEY_CACHED_REPO_SLUG, slug).apply()
                }
                ?: cachedSlug

            if (discoveredSlug != null) {
                val githubResult = fetchGitHubLatestRelease(discoveredSlug)
                if (githubResult != null) {
                    val sameAsFirestore = firestoreInfo != null &&
                        compareVersionNames(githubResult.latestVersionName, firestoreInfo.latestVersionName) == 0
                    val merged = githubResult.copy(
                        isForceUpdate = firestoreInfo?.isForceUpdate ?: false,
                        latestVersionCode = when {
                            sameAsFirestore && firestoreInfo.latestVersionCode > 0 ->
                                firestoreInfo.latestVersionCode
                            githubResult.latestVersionCode > 0 -> githubResult.latestVersionCode
                            else -> firestoreInfo?.latestVersionCode ?: 0
                        }
                    )
                    // Prefer Firestore semver config if GitHub still points to a legacy non-semver tag
                    val githubIsSemver = parseSemverParts(githubResult.latestVersionName) != null
                    val firestoreIsSemver = firestoreInfo != null &&
                        parseSemverParts(firestoreInfo.latestVersionName) != null
                    val chosen = if (!githubIsSemver && firestoreIsSemver) firestoreInfo else merged
                    return Result.success(if (chosen.isNewerThanCurrent) chosen else null)
                }
            }

            if (firestoreInfo != null) {
                return Result.success(if (firestoreInfo.isNewerThanCurrent) firestoreInfo else null)
            }

            Result.success(null)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun fetchFirestoreLatestSafely(): AppUpdateInfo? {
        return try {
            val snapshot = db.collection("app_config")
                .document("latest")
                .get()
                .await()
            if (!snapshot.exists()) return null

            val latestCode = (snapshot.get("latestVersionCode") as? Number)?.toInt() ?: 0
            val rawLatestName = snapshot.getString("latestVersionName").orEmpty()
            val latestName = normalizeVersionName(rawLatestName)
                .ifBlank { latestCode.toString() }
            val url = snapshot.getString("apkDownloadUrl").orEmpty().trim()
            val notes = snapshot.getString("releaseNotes").orEmpty().trim()
            val force = snapshot.getBoolean("isForceUpdate") ?: false

            AppUpdateInfo(
                latestVersionCode = latestCode,
                latestVersionName = latestName,
                apkDownloadUrl = url,
                releaseNotes = notes,
                isForceUpdate = force,
                sourceLabel = "Firestore Config"
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchGitHubLatestRelease(repoSlug: String): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.github.com/repos/$repoSlug/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "LifeLedger-Android/${BuildConfig.VERSION_NAME}")
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val bodyStr = response.body?.string().orEmpty()
                if (bodyStr.isBlank()) return@use null

                val json = JSONObject(bodyStr)
                val rawTag = json.optString("tag_name").trim()
                if (rawTag.isBlank()) return@use null

                val cleanVersion = normalizeVersionName(rawTag)
                val releaseNotes = json.optString("body").trim()
                val htmlUrl = json.optString("html_url").trim()

                var apkUrl = ""
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        val downloadUrl = asset.optString("browser_download_url").trim()
                        if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                            apkUrl = downloadUrl
                            break
                        }
                    }
                }
                val finalUrl = apkUrl.ifBlank { htmlUrl }
                if (finalUrl.isBlank()) return@use null

                // Only derive a fallback build code for non-semver tags so "v1.4" never yields versionCode=4.
                val numericCode = if (parseSemverParts(cleanVersion) != null) 0 else extractTrailingBuildCode(rawTag)
                AppUpdateInfo(
                    latestVersionCode = numericCode,
                    latestVersionName = cleanVersion.ifBlank { rawTag },
                    apkDownloadUrl = finalUrl,
                    releaseNotes = releaseNotes,
                    isForceUpdate = false,
                    sourceLabel = "GitHub Releases"
                )
            }
        }.getOrNull()
    }

    companion object {
        const val CURRENT_VERSION_CHANGELOG =
            "Perbaikan room chat & status ala WhatsApp, fitur Bagikan Data App (opt-in) ke chat & status, perbaikan Split Bill, dan stabilitas Firestore."
        private const val PREFS_NAME = "lifeledger_update_prefs"
        private const val KEY_CACHED_REPO_SLUG = "cached_github_repo_slug"
        private val REPO_SLUG_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
        private val GITHUB_URL_REGEX = Regex("""^https?://github\.com/([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)(?:/|$)""", RegexOption.IGNORE_CASE)
        private val SEMVER_REGEX = Regex("""^[vV]?(\d+(?:\.\d+)*)(?:[-+].*)?$""")

        fun isValidRepoSlug(slug: String): Boolean = REPO_SLUG_REGEX.matches(slug.trim())

        fun extractGitHubRepoSlug(url: String): String? {
            val match = GITHUB_URL_REGEX.find(url.trim()) ?: return null
            val slug = match.groupValues[1].removeSuffix(".git")
            return slug.takeIf { isValidRepoSlug(it) }
        }

        /**
         * Normalizes version strings like " v1.4 ", "V1.4.0", or "1.4" into "1.4" / "1.4.0".
         */
        fun normalizeVersionName(raw: String): String {
            var value = raw.trim()
            while (value.startsWith("v", ignoreCase = true) &&
                value.length > 1 && value[1].isDigit()
            ) {
                value = value.substring(1).trimStart()
            }
            return value
        }

        private fun parseSemverParts(raw: String): List<Int>? {
            val normalized = normalizeVersionName(raw)
            val match = SEMVER_REGEX.matchEntire(normalized) ?: return null
            return match.groupValues[1].split(".").map { it.toIntOrNull() ?: return null }
        }

        /**
         * Compares two semver-like version strings (e.g., "v1.4" vs "1.3", "1.4.0" vs "1.4").
         * Returns null when either value is not a numeric version string (e.g., "debug-apk-build-12-1").
         */
        fun compareVersionNames(remote: String, current: String): Int? {
            val remoteParts = parseSemverParts(remote) ?: return null
            val currentParts = parseSemverParts(current) ?: return null
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r != c) return r.compareTo(c)
            }
            return 0
        }

        private fun extractTrailingBuildCode(tag: String): Int {
            val match = Regex("""(\d+)(?!.*\d)""").find(tag) ?: return 0
            return match.groupValues[1].toIntOrNull() ?: 0
        }
    }
}


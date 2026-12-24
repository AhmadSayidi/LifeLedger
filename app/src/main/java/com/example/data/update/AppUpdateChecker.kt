package com.example.data.update

import android.content.Context
import com.example.BuildConfig
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class AppUpdateInfo(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val apkDownloadUrl: String,
    val releaseNotes: String,
    val isForceUpdate: Boolean
) {
    val isNewerThanCurrent: Boolean
        get() = latestVersionCode > BuildConfig.VERSION_CODE &&
            apkDownloadUrl.startsWith("http://", ignoreCase = true).or(
                apkDownloadUrl.startsWith("https://", ignoreCase = true)
            )
}

class AppUpdateChecker(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    suspend fun checkForUpdate(): Result<AppUpdateInfo?> {
        return try {
            val snapshot = db.collection("app_config")
                .document("latest")
                .get()
                .await()

            if (!snapshot.exists()) {
                return Result.success(null)
            }

            val latestCode = (snapshot.get("latestVersionCode") as? Number)?.toInt() ?: 0
            val latestName = snapshot.getString("latestVersionName").orEmpty().ifBlank { "v$latestCode" }
            val url = snapshot.getString("apkDownloadUrl").orEmpty().trim()
            val notes = snapshot.getString("releaseNotes").orEmpty().trim()
            val force = snapshot.getBoolean("isForceUpdate") ?: false

            val info = AppUpdateInfo(
                latestVersionCode = latestCode,
                latestVersionName = latestName,
                apkDownloadUrl = url,
                releaseNotes = notes,
                isForceUpdate = force
            )
            Result.success(if (info.isNewerThanCurrent) info else null)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

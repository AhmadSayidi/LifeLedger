package com.example.data.social

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object SocialMediaHelper {
    // Tuned for Cloud Firestore 1 MB document limit (Spark plan, no Firebase Storage)
    const val MAX_IMAGE_DIM = 960
    const val DEFAULT_JPEG_QUALITY = 62
    const val MAX_IMAGE_RAW_BYTES = 380_000
    const val MAX_MEDIA_RAW_BYTES = 550_000
    const val MAX_VOICE_DURATION_MS = 50_000L
    const val VOICE_BITRATE_BPS = 24_000
    const val VOICE_SAMPLE_RATE_HZ = 16_000

    private const val IMAGE_DATA_URI_PREFIX = "data:image/jpeg;base64,"
    private const val AUDIO_DATA_URI_PREFIX = "data:audio/mp4;base64,"

    fun createTempCameraCaptureUri(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
        val file = File(dir, "moment_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    /**
     * Compresses an image to lightweight JPEG bytes (~max 960px, quality ~62%, adaptively reduced if needed)
     * so Base64-encoded strings stay comfortably well below Firestore's 1 MB document limit.
     */
    fun compressImageToJpegBytes(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_IMAGE_DIM,
        quality: Int = DEFAULT_JPEG_QUALITY
    ): ByteArray? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val rotation = readExifRotationDegrees(context, uri)
            val rotated = if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            var currentBitmap = scaleBitmapIfNeeded(rotated, maxDimension)
            var currentBytes = encodeJpeg(currentBitmap, quality.coerceIn(45, 70))

            if (currentBytes.size > MAX_IMAGE_RAW_BYTES) {
                val fallbackQualities = listOf(55, 48, 40)
                for (q in fallbackQualities) {
                    currentBytes = encodeJpeg(currentBitmap, q)
                    if (currentBytes.size <= MAX_IMAGE_RAW_BYTES) break
                }
            }

            if (currentBytes.size > MAX_IMAGE_RAW_BYTES) {
                val smaller = scaleBitmapIfNeeded(currentBitmap, 760)
                if (smaller !== currentBitmap) {
                    currentBitmap.recycle()
                    currentBitmap = smaller
                }
                for (q in listOf(55, 45, 36)) {
                    currentBytes = encodeJpeg(currentBitmap, q)
                    if (currentBytes.size <= MAX_IMAGE_RAW_BYTES) break
                }
            }

            currentBitmap.recycle()
            if (currentBytes.size > MAX_MEDIA_RAW_BYTES) null else currentBytes
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmapIfNeeded(source: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxDimension) return source
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val targetW = (source.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (source.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true).also {
            if (it !== source) source.recycle()
        }
    }

    private fun encodeJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(30, 90), out)
        return out.toByteArray()
    }

    fun encodeImageToDataUri(jpegBytes: ByteArray): String =
        IMAGE_DATA_URI_PREFIX + Base64.encodeToString(jpegBytes, Base64.NO_WRAP)

    fun encodeAudioToDataUri(audioBytes: ByteArray): String =
        AUDIO_DATA_URI_PREFIX + Base64.encodeToString(audioBytes, Base64.NO_WRAP)

    fun isDataUri(source: String?): Boolean =
        !source.isNullOrBlank() && source.startsWith("data:")

    fun decodeDataUriBytes(source: String?): ByteArray? {
        if (source.isNullOrBlank()) return null
        return try {
            val payload = if (source.startsWith("data:")) {
                val comma = source.indexOf(',')
                if (comma < 0 || comma + 1 >= source.length) return null
                source.substring(comma + 1)
            } else {
                source
            }
            Base64.decode(payload, Base64.DEFAULT)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Converts a Firestore Base64 image data URI into ByteArray for fast offline-safe Coil rendering,
     * while preserving compatibility with regular http/https/content/file URIs.
     */
    fun toCoilImageModel(source: String?): Any? {
        if (source.isNullOrBlank()) return null
        return if (source.startsWith("data:")) {
            decodeDataUriBytes(source)
        } else {
            source
        }
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
    }

    fun formatDurationMmSs(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(minutes, seconds)
    }
}

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMillis: Long = 0L

    val isRecording: Boolean
        get() = recorder != null

    fun startRecording(): File? {
        stopAndDiscard()
        return try {
            val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
            val file = File(dir, "vn_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context.applicationContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(SocialMediaHelper.VOICE_BITRATE_BPS)
            mr.setAudioSamplingRate(SocialMediaHelper.VOICE_SAMPLE_RATE_HZ)
            mr.setAudioChannels(1)
            mr.setMaxDuration(SocialMediaHelper.MAX_VOICE_DURATION_MS.toInt())
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            outputFile = file
            startedAtMillis = System.currentTimeMillis()
            file
        } catch (_: Exception) {
            stopAndDiscard()
            null
        }
    }

    fun sampleNormalizedAmplitude(): Float {
        val raw = try {
            recorder?.maxAmplitude ?: 0
        } catch (_: Exception) {
            0
        }
        return (raw.toFloat() / 16_000f).coerceIn(0.12f, 1f)
    }

    fun elapsedMillis(): Long =
        if (startedAtMillis > 0L) (System.currentTimeMillis() - startedAtMillis).coerceAtLeast(0L) else 0L

    fun stopAndReturn(): Pair<File, Long>? {
        val mr = recorder ?: return null
        val file = outputFile
        val elapsed = elapsedMillis().coerceAtMost(SocialMediaHelper.MAX_VOICE_DURATION_MS)
        recorder = null
        outputFile = null
        startedAtMillis = 0L
        return try {
            mr.stop()
            mr.release()
            if (file != null && file.exists() && file.length() > 256L && elapsed >= 450L) {
                file to elapsed
            } else {
                file?.delete()
                null
            }
        } catch (_: Exception) {
            runCatching { mr.release() }
            file?.delete()
            null
        }
    }

    fun stopAndDiscard() {
        val mr = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        startedAtMillis = 0L
        if (mr != null) {
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        file?.delete()
    }
}

data class AudioPlaybackState(
    val activeKey: String? = null,
    val isPlaying: Boolean = false,
    val isPreparing: Boolean = false,
    val progress: Float = 0f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

object VoiceNotePlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var prepareJob: Job? = null

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    fun togglePlay(
        context: Context,
        key: String,
        sourceUrl: String,
        fallbackDurationMs: Long = 0L
    ) {
        val current = _state.value
        if (current.activeKey == key && mediaPlayer != null) {
            val player = mediaPlayer ?: return
            if (current.isPlaying) {
                runCatching { player.pause() }
                progressJob?.cancel()
                _state.value = current.copy(isPlaying = false)
            } else if (!current.isPreparing) {
                runCatching { player.start() }
                _state.value = current.copy(isPlaying = true)
                startProgressLoop(key, fallbackDurationMs)
            }
            return
        }

        stop()
        if (sourceUrl.isBlank()) return
        _state.value = AudioPlaybackState(
            activeKey = key,
            isPlaying = false,
            isPreparing = true,
            durationMs = fallbackDurationMs
        )

        val appCtx = context.applicationContext
        prepareJob = scope.launch {
            val resolvedDataSource = if (sourceUrl.startsWith("http://") || sourceUrl.startsWith("https://")) {
                sourceUrl
            } else {
                withContext(Dispatchers.IO) {
                    materializeBase64AudioFile(appCtx, key, sourceUrl)?.absolutePath
                }
            }
            if (resolvedDataSource.isNullOrBlank()) {
                stop()
                return@launch
            }
            startMediaPlayer(key, resolvedDataSource, fallbackDurationMs)
        }
    }

    private fun materializeBase64AudioFile(context: Context, key: String, source: String): File? {
        return try {
            val safeKey = key.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)
            val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
            val cached = File(dir, "play_${safeKey}.m4a")
            if (cached.exists() && cached.length() > 256L) return cached
            val bytes = SocialMediaHelper.decodeDataUriBytes(source) ?: return null
            if (bytes.size <= 256) return null
            cached.writeBytes(bytes)
            cached
        } catch (_: Exception) {
            null
        }
    }

    private fun startMediaPlayer(key: String, dataSource: String, fallbackDurationMs: Long) {
        val player = MediaPlayer()
        mediaPlayer = player
        runCatching {
            player.setDataSource(dataSource)
            player.setOnPreparedListener { mp ->
                val dur = mp.duration.toLong().takeIf { it > 0L } ?: fallbackDurationMs
                mp.start()
                _state.value = AudioPlaybackState(
                    activeKey = key,
                    isPlaying = true,
                    isPreparing = false,
                    progress = 0f,
                    positionMs = 0L,
                    durationMs = dur
                )
                startProgressLoop(key, dur)
            }
            player.setOnCompletionListener {
                progressJob?.cancel()
                _state.value = AudioPlaybackState(
                    activeKey = null,
                    isPlaying = false,
                    isPreparing = false,
                    progress = 0f
                )
                releasePlayerOnly()
            }
            player.setOnErrorListener { _, _, _ ->
                stop()
                true
            }
            player.prepareAsync()
        }.onFailure {
            stop()
        }
    }

    private fun startProgressLoop(key: String, fallbackDurationMs: Long) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                val mp = mediaPlayer ?: break
                val isPlaying = runCatching { mp.isPlaying }.getOrDefault(false)
                if (!isPlaying) break
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                val dur = runCatching { mp.duration.toLong() }.getOrDefault(fallbackDurationMs)
                    .takeIf { it > 0L } ?: fallbackDurationMs.coerceAtLeast(1L)
                _state.value = AudioPlaybackState(
                    activeKey = key,
                    isPlaying = true,
                    isPreparing = false,
                    progress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                    positionMs = pos,
                    durationMs = dur
                )
                delay(120L)
            }
        }
    }

    private fun releasePlayerOnly() {
        val mp = mediaPlayer
        mediaPlayer = null
        if (mp != null) {
            runCatching { mp.stop() }
            runCatching { mp.release() }
        }
    }

    fun stop() {
        prepareJob?.cancel()
        prepareJob = null
        progressJob?.cancel()
        progressJob = null
        releasePlayerOnly()
        _state.value = AudioPlaybackState()
    }
}

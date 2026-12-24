package com.example.ui.social

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.core.util.formatTimeOnly
import com.example.data.social.RemoteDailyMoment
import com.example.data.social.SocialMediaHelper
import com.example.ui.components.LedgerCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DailyMomentsSection(
    currentUid: String,
    moments: List<RemoteDailyMoment>,
    acceptedFriendCount: Int,
    isUploading: Boolean,
    uploadProgress: Float,
    onPostMoment: (Uri, String, () -> Unit) -> Unit,
    onToggleReaction: (RemoteDailyMoment, String) -> Unit,
    onDeleteMoment: (RemoteDailyMoment) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val hasPostedToday = remember(moments, currentUid, todayKey) {
        moments.any { it.authorUid == currentUid && it.dayKey == todayKey }
    }

    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var captionDraft by remember { mutableStateOf("") }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }
    var previewMoment by remember { mutableStateOf<RemoteDailyMoment?>(null) }
    var showSourceDialog by remember { mutableStateOf(false) }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            captionDraft = ""
            pendingUri = uri
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraTempUri
        if (success && uri != null) {
            captionDraft = ""
            pendingUri = uri
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (_, uri) = SocialMediaHelper.createTempCameraCaptureUri(context)
            cameraTempUri = uri
            cameraLauncher.launch(uri)
        } else {
            onShowToast("Izin kamera diperlukan untuk memotret Momen Harian.")
        }
    }

    fun launchCamera() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val (_, uri) = SocialMediaHelper.createTempCameraCaptureUri(context)
            cameraTempUri = uri
            cameraLauncher.launch(uri)
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LedgerCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Momen Harian",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = if (acceptedFriendCount > 0) {
                        "Privat untuk $acceptedFriendCount teman dekat yang diterima"
                    } else {
                        "Privat khusus circle teman dekat"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = { showSourceDialog = true },
                enabled = !isUploading,
                modifier = Modifier.testTag("moments_post_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (hasPostedToday) "Ganti" else "Bagikan")
            }
        }

        if (isUploading) {
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { uploadProgress.coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Mengompresi & mengunggah momen...",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(12.dp))

        if (moments.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CameraAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Belum ada momen hari ini",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Abadikan 1 foto singkat hari ini (gaya BeReal) khusus untuk teman dekatmu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(
                    items = moments,
                    key = { "moment_${it.momentId}" }
                ) { moment ->
                    DailyMomentCard(
                        moment = moment,
                        currentUid = currentUid,
                        onOpenFullscreen = { previewMoment = moment },
                        onToggleReaction = { emoji -> onToggleReaction(moment, emoji) },
                        onDelete = { onDeleteMoment(moment) }
                    )
                }
            }
        }
    }

    if (showSourceDialog) {
        AlertDialog(
            onDismissRequest = { showSourceDialog = false },
            title = { Text("Bagikan Momen Harian") },
            text = {
                Text(
                    "Pilih cara mengambil 1 foto momen hari ini. Foto otomatis dikompresi ringan dan hanya terlihat olehmu serta teman dekat yang sudah diterima.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSourceDialog = false
                        launchCamera()
                    },
                    modifier = Modifier.testTag("moments_source_camera_btn")
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Kamera")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showSourceDialog = false
                        galleryPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("moments_source_gallery_btn")
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Galeri")
                }
            }
        )
    }

    pendingUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingUri = null },
            title = { Text("Pratinjau Momen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AsyncImage(
                        model = uri,
                        contentDescription = "Pratinjau foto momen",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(18.dp))
                    )
                    OutlinedTextField(
                        value = captionDraft,
                        onValueChange = { captionDraft = it.take(180) },
                        label = { Text("Caption singkat (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = uri
                        val cap = captionDraft
                        pendingUri = null
                        onPostMoment(chosen, cap) {}
                    },
                    modifier = Modifier.testTag("moments_upload_confirm_btn")
                ) { Text("Bagikan") }
            },
            dismissButton = {
                TextButton(onClick = { pendingUri = null }) { Text("Batal") }
            }
        )
    }

    previewMoment?.let { m ->
        FullscreenPhotoDialog(
            imageUrl = m.imageUrl,
            title = if (m.authorUid == currentUid) "Momen Kamu" else m.authorName,
            caption = m.caption,
            onDismiss = { previewMoment = null }
        )
    }
}

@Composable
private fun DailyMomentCard(
    moment: RemoteDailyMoment,
    currentUid: String,
    onOpenFullscreen: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onDelete: () -> Unit
) {
    var showReactionPicker by remember { mutableStateOf(false) }
    val isMine = moment.authorUid == currentUid
    val timeLabel = moment.createdAt?.toDate()?.time?.let { formatTimeOnly(it) } ?: "Hari ini"

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .width(236.dp)
            .testTag("moment_card_${moment.momentId}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(178.dp)
                    .clickable(onClick = onOpenFullscreen)
            ) {
                val momentImageModel = remember(moment.imageUrl) {
                    SocialMediaHelper.toCoilImageModel(moment.imageUrl)
                }
                AsyncImage(
                    model = momentImageModel,
                    contentDescription = moment.caption.ifBlank { "Momen ${moment.authorName}" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.58f), Color.Transparent)
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = (moment.authorName.firstOrNull() ?: 'M').uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isMine) "Kamu" else moment.authorName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${moment.dayKey} • $timeLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1
                        )
                    }
                    if (isMine) {
                        IconButton(onClick = onDelete) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.4f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus momen",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (moment.caption.isNotBlank()) {
                    Text(
                        text = moment.caption,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ReactionChipsRow(
                        reactions = moment.reactions,
                        currentUid = currentUid,
                        onToggleEmoji = onToggleReaction,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { showReactionPicker = !showReactionPicker },
                        modifier = Modifier.testTag("moment_react_btn_${moment.momentId}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddReaction,
                            contentDescription = "Beri reaksi emoji",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                QuickReactionBar(
                    visible = showReactionPicker,
                    selectedEmoji = moment.reactions[currentUid],
                    onSelectEmoji = { emoji ->
                        onToggleReaction(emoji)
                        showReactionPicker = false
                    }
                )
            }
        }
    }
}

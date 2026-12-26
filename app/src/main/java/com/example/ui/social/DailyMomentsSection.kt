package com.example.ui.social

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.social.RemoteDailyMoment
import com.example.data.social.SocialConstants
import com.example.data.social.SocialMediaHelper
import java.util.concurrent.TimeUnit

private const val STORY_PREFS_NAME = "lifeledger_story_prefs"
private const val STORY_SEEN_KEY = "seen_story_keys"
private const val STORY_AUTO_ADVANCE_MS = 6000

private fun storySeenToken(moment: RemoteDailyMoment): String {
    val ts = moment.createdAt?.toDate()?.time ?: 0L
    return "${moment.momentId}_$ts"
}

private fun loadSeenStoryTokens(context: Context): Set<String> {
    val prefs = context.getSharedPreferences(STORY_PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getStringSet(STORY_SEEN_KEY, emptySet())?.toSet() ?: emptySet()
}

private fun saveSeenStoryTokens(context: Context, tokens: Set<String>) {
    val prefs = context.getSharedPreferences(STORY_PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit().putStringSet(STORY_SEEN_KEY, tokens.toList().takeLast(120).toSet()).apply()
}

private fun formatStoryRelativeTime(createdMs: Long?): String {
    if (createdMs == null || createdMs <= 0L) return "Baru saja"
    val diff = (System.currentTimeMillis() - createdMs).coerceAtLeast(0L)
    val mins = TimeUnit.MILLISECONDS.toMinutes(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff)
    return when {
        mins < 1L -> "Baru saja"
        mins < 60L -> "${mins} mnt lalu"
        hours < 24L -> "${hours} jam lalu"
        else -> "1 hari lalu"
    }
}

private fun formatStoryRemainingLabel(createdMs: Long?): String {
    if (createdMs == null || createdMs <= 0L) return "Aktif 24 jam"
    val remainingMs = (SocialConstants.STORY_TTL_MS - (System.currentTimeMillis() - createdMs)).coerceAtLeast(0L)
    val hours = TimeUnit.MILLISECONDS.toHours(remainingMs)
    val mins = TimeUnit.MILLISECONDS.toMinutes(remainingMs)
    return when {
        hours >= 1L -> "Hilang dlm ${hours}j"
        mins >= 1L -> "Hilang dlm ${mins}m"
        else -> "Segera hilang"
    }
}

private data class StoryAuthorGroup(
    val authorUid: String,
    val authorName: String,
    val authorFriendCode: String,
    val stories: List<RemoteDailyMoment>, // ordered oldest -> newest for playback
    val hasUnseen: Boolean
) {
    val latestStory: RemoteDailyMoment get() = stories.last()
}

@Composable
fun DailyMomentsSection(
    currentUid: String,
    moments: List<RemoteDailyMoment>,
    acceptedFriendUids: Set<String> = emptySet(),
    isUploading: Boolean,
    uploadProgress: Float,
    onPostMoment: (Uri, String, () -> Unit) -> Unit,
    onOpenShareMomentForStatus: () -> Unit = {},
    onToggleReaction: (RemoteDailyMoment, String) -> Unit,
    onReplyToStory: (RemoteDailyMoment, String) -> Unit = { _, _ -> },
    onMarkMomentViewed: (RemoteDailyMoment) -> Unit = {},
    onDeleteMoment: (RemoteDailyMoment) -> Unit,
    onShowToast: (String) -> Unit,
    openCreateTrigger: Int = 0
) {
    val context = LocalContext.current
    var seenTokens by remember(currentUid) { mutableStateOf(loadSeenStoryTokens(context)) }

    // Filter strictly to active 24h stories from self & accepted friends
    val activeStories = remember(moments, currentUid, acceptedFriendUids) {
        val cutoff = System.currentTimeMillis() - SocialConstants.STORY_TTL_MS
        moments.filter { m ->
            val createdMs = m.createdAt?.toDate()?.time
            val within24h = createdMs == null || createdMs >= cutoff
            val allowedAuthor = m.authorUid == currentUid || acceptedFriendUids.isEmpty() || m.authorUid in acceptedFriendUids
            within24h && allowedAuthor
        }
    }

    // Group multiple stories per user within 24h
    val myStoryGroup = remember(activeStories, currentUid, seenTokens) {
        val list = activeStories
            .filter { it.authorUid == currentUid }
            .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
        if (list.isEmpty()) null
        else StoryAuthorGroup(
            authorUid = currentUid,
            authorName = "Status Saya",
            authorFriendCode = list.last().authorFriendCode,
            stories = list,
            hasUnseen = list.any { storySeenToken(it) !in seenTokens }
        )
    }

    val friendGroups = remember(activeStories, currentUid, seenTokens) {
        activeStories
            .filter { it.authorUid != currentUid }
            .groupBy { it.authorUid }
            .map { (authorUid, list) ->
                val ordered = list.sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                val latest = ordered.last()
                StoryAuthorGroup(
                    authorUid = authorUid,
                    authorName = latest.authorName.ifBlank { latest.authorFriendCode },
                    authorFriendCode = latest.authorFriendCode,
                    stories = ordered,
                    hasUnseen = ordered.any { storySeenToken(it) !in seenTokens }
                )
            }
            .sortedWith(
                compareByDescending<StoryAuthorGroup> { it.hasUnseen }
                    .thenByDescending { it.latestStory.createdAt?.toDate()?.time ?: 0L }
            )
    }

    val orderedGroups = remember(myStoryGroup, friendGroups) {
        buildList {
            myStoryGroup?.let { add(it) }
            addAll(friendGroups)
        }
    }

    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var captionDraft by remember { mutableStateOf("") }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }
    var activeGroupIndex by remember { mutableStateOf<Int?>(null) }
    var showSourceDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openCreateTrigger) {
        if (openCreateTrigger > 0 && !isUploading) {
            showSourceDialog = true
        }
    }

    fun markStorySeen(moment: RemoteDailyMoment) {
        val token = storySeenToken(moment)
        if (token !in seenTokens) {
            val next = seenTokens + token
            seenTokens = next
            saveSeenStoryTokens(context, next)
        }
    }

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
            onShowToast("Izin kamera diperlukan untuk membuat Status.")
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Status & Story",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (friendGroups.isNotEmpty()) "${friendGroups.size} teman • ${activeStories.size} status" else "Hilang dalam 24 jam",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isUploading) {
            LinearProgressIndicator(
                progress = { uploadProgress.coerceIn(0.05f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
        ) {
            // Item 1: Status Saya (supports multiple stories)
            item(key = "story_self") {
                val hasMyStory = myStoryGroup != null
                val latest = myStoryGroup?.latestStory
                val segmentStates = myStoryGroup?.stories?.map { storySeenToken(it) !in seenTokens } ?: emptyList()
                StoryAvatarItem(
                    label = if (myStoryGroup != null && myStoryGroup.stories.size > 1) {
                        "Saya (${myStoryGroup.stories.size})"
                    } else {
                        "Status Saya"
                    },
                    fallbackInitial = "S",
                    thumbnailUrl = latest?.imageUrl,
                    cardCategory = if (latest?.statusType == SocialConstants.STATUS_APP_CARD) latest.cardCategory else null,
                    hasActiveStory = hasMyStory,
                    segmentUnseenFlags = segmentStates,
                    isUnseen = myStoryGroup?.hasUnseen ?: false,
                    showAddBadge = true,
                    isUploading = isUploading,
                    testTag = "story_self_item",
                    onAvatarClick = {
                        if (myStoryGroup != null) {
                            val idx = orderedGroups.indexOfFirst { it.authorUid == currentUid }
                            if (idx >= 0) activeGroupIndex = idx
                        } else if (!isUploading) {
                            showSourceDialog = true
                        }
                    },
                    onAddBadgeClick = {
                        if (!isUploading) showSourceDialog = true
                    }
                )
            }

            // Accepted friends' active story groups (1 circle per user, segmented ring)
            items(
                items = friendGroups,
                key = { "story_group_${it.authorUid}" }
            ) { group ->
                val latest = group.latestStory
                val segmentStates = group.stories.map { storySeenToken(it) !in seenTokens }
                val baseName = group.authorName.trim().substringBefore(" ").ifBlank { group.authorFriendCode }
                val label = if (group.stories.size > 1) "$baseName (${group.stories.size})" else baseName
                StoryAvatarItem(
                    label = label,
                    fallbackInitial = (group.authorName.firstOrNull() ?: 'T').uppercase(),
                    thumbnailUrl = latest.imageUrl,
                    cardCategory = if (latest.statusType == SocialConstants.STATUS_APP_CARD) latest.cardCategory else null,
                    hasActiveStory = true,
                    segmentUnseenFlags = segmentStates,
                    isUnseen = group.hasUnseen,
                    showAddBadge = false,
                    isUploading = false,
                    testTag = "story_item_${group.authorUid}",
                    onAvatarClick = {
                        val idx = orderedGroups.indexOfFirst { it.authorUid == group.authorUid }
                        if (idx >= 0) activeGroupIndex = idx
                    }
                )
            }
        }
    }

    if (showSourceDialog) {
        AlertDialog(
            onDismissRequest = { showSourceDialog = false },
            title = { Text("Buat Status / Story") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Kamu bisa membuat banyak status dalam 24 jam. Pilih sumber status:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            showSourceDialog = false
                            launchCamera()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("moments_source_camera_btn")
                    ) {
                        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Kamera")
                    }
                    OutlinedButton(
                        onClick = {
                            showSourceDialog = false
                            galleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("moments_source_gallery_btn")
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Galeri")
                    }
                    Surface(
                        onClick = {
                            showSourceDialog = false
                            onOpenShareMomentForStatus()
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("moments_source_share_card_btn")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Bagikan Momen",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSourceDialog = false }) { Text("Tutup") }
            }
        )
    }

    pendingUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingUri = null },
            title = { Text("Pratinjau Status") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AsyncImage(
                        model = uri,
                        contentDescription = "Pratinjau foto status",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 5f)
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

    activeGroupIndex?.let { startGroupIdx ->
        if (orderedGroups.isNotEmpty()) {
            StoryViewerDialog(
                groups = orderedGroups,
                initialGroupIndex = startGroupIdx.coerceIn(0, orderedGroups.lastIndex),
                currentUid = currentUid,
                onMarkSeen = { m ->
                    markStorySeen(m)
                    onMarkMomentViewed(m)
                },
                onToggleReaction = onToggleReaction,
                onReplyToStory = onReplyToStory,
                onAddOrReplaceStory = {
                    activeGroupIndex = null
                    showSourceDialog = true
                },
                onDeleteStory = { m ->
                    onDeleteMoment(m)
                    val remaining = activeStories.count { it.authorUid == m.authorUid } - 1
                    if (remaining <= 0) activeGroupIndex = null
                },
                onDismiss = { activeGroupIndex = null }
            )
        }
    }
}

@Composable
private fun StoryAvatarItem(
    label: String,
    fallbackInitial: String,
    thumbnailUrl: String?,
    cardCategory: String? = null,
    hasActiveStory: Boolean,
    segmentUnseenFlags: List<Boolean> = emptyList(),
    isUnseen: Boolean,
    showAddBadge: Boolean,
    isUploading: Boolean,
    testTag: String,
    onAvatarClick: () -> Unit,
    onAddBadgeClick: () -> Unit = onAvatarClick
) {
    val primary = MaterialTheme.colorScheme.primary
    val grayRing = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
    val segmentCount = segmentUnseenFlags.size.coerceAtLeast(1)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(76.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.size(68.dp),
            contentAlignment = Alignment.Center
        ) {
            // Segmented ring Canvas (1 segment per story in 24h!)
            Canvas(modifier = Modifier.size(66.dp)) {
                val strokePx = if (hasActiveStory && isUnseen) 3.dp.toPx() else 2.dp.toPx()
                val inset = strokePx / 2f
                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                if (!hasActiveStory || segmentCount <= 1) {
                    drawArc(
                        color = if (hasActiveStory && isUnseen) primary else grayRing,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                } else {
                    val gapDeg = if (segmentCount >= 8) 6f else 9f
                    val sweep = (360f - gapDeg * segmentCount) / segmentCount
                    segmentUnseenFlags.forEachIndexed { idx, unseenSeg ->
                        val start = -90f + idx * (sweep + gapDeg)
                        drawArc(
                            color = if (unseenSeg) primary else grayRing,
                            startAngle = start,
                            sweepAngle = sweep.coerceAtLeast(4f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f))
                    .clickable(onClick = onAvatarClick),
                contentAlignment = Alignment.Center
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else if (!thumbnailUrl.isNullOrBlank()) {
                    val imgModel = remember(thumbnailUrl) {
                        SocialMediaHelper.toCoilImageModel(thumbnailUrl)
                    }
                    AsyncImage(
                        model = imgModel,
                        contentDescription = label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (!cardCategory.isNullOrBlank()) {
                    val meta = appCardCategoryMeta(cardCategory)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(meta.container),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = meta.icon,
                            contentDescription = label,
                            tint = meta.accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                } else {
                    Text(
                        text = fallbackInitial,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            if (showAddBadge) {
                Surface(
                    onClick = onAddBadgeClick,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.background),
                    modifier = Modifier
                        .size(24.dp)
                        .align(Alignment.BottomEnd)
                        .testTag("story_add_badge_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Tambah status baru",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (hasActiveStory && isUnseen) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (hasActiveStory && isUnseen) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun StoryViewerDialog(
    groups: List<StoryAuthorGroup>,
    initialGroupIndex: Int,
    currentUid: String,
    onMarkSeen: (RemoteDailyMoment) -> Unit,
    onToggleReaction: (RemoteDailyMoment, String) -> Unit,
    onReplyToStory: (RemoteDailyMoment, String) -> Unit,
    onAddOrReplaceStory: () -> Unit,
    onDeleteStory: (RemoteDailyMoment) -> Unit,
    onDismiss: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = initialGroupIndex.coerceIn(0, groups.lastIndex),
        pageCount = { groups.size }
    )
    var showEmojiPickerSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var activeStoryForOverlay by remember { mutableStateOf<RemoteDailyMoment?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0E0A14))
                .testTag("story_viewer_pager")
        ) { pageIdx ->
            val group = groups[pageIdx.coerceIn(0, groups.lastIndex)]
            val stories = group.stories
            val isCurrentPage = pagerState.currentPage == pageIdx

            var storyIndex by remember(group.authorUid) { mutableIntStateOf(0) }
            val safeStoryIdx = storyIndex.coerceIn(0, stories.lastIndex)
            val story = stories[safeStoryIdx]
            val isMine = story.authorUid == currentUid

            var replyDraft by remember(story.momentId) { mutableStateOf("") }
            var isReplyFocused by remember { mutableStateOf(false) }
            var showReactionBar by remember(story.momentId) { mutableStateOf(false) }
            val progressAnim = remember(pageIdx, safeStoryIdx, story.momentId) { Animatable(0f) }
            val isPaused = !isCurrentPage ||
                pagerState.isScrollInProgress ||
                showEmojiPickerSheet ||
                showDeleteConfirm ||
                showReactionBar ||
                isReplyFocused ||
                replyDraft.isNotBlank()

            fun goNext() {
                if (safeStoryIdx < stories.lastIndex) {
                    storyIndex = safeStoryIdx + 1
                } else if (pageIdx < groups.lastIndex) {
                    scope.launch { pagerState.animateScrollToPage(pageIdx + 1) }
                } else {
                    onDismiss()
                }
            }

            fun goPrev() {
                if (safeStoryIdx > 0) {
                    storyIndex = safeStoryIdx - 1
                } else if (pageIdx > 0) {
                    scope.launch { pagerState.animateScrollToPage(pageIdx - 1) }
                }
            }

            LaunchedEffect(isCurrentPage, story.momentId, story.createdAt) {
                if (isCurrentPage) {
                    onMarkSeen(story)
                }
            }

            LaunchedEffect(isCurrentPage, safeStoryIdx, story.momentId, isPaused) {
                if (isCurrentPage && !isPaused) {
                    val remainingFraction = (1f - progressAnim.value).coerceIn(0f, 1f)
                    val remainingMs = (STORY_AUTO_ADVANCE_MS * remainingFraction).toInt().coerceAtLeast(100)
                    progressAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing)
                    )
                    goNext()
                }
            }

            val createdMs = story.createdAt?.toDate()?.time
            val timeText = buildString {
                if (stories.size > 1) append("${safeStoryIdx + 1}/${stories.size} • ")
                append(formatStoryRelativeTime(createdMs))
                append(" • ")
                append(formatStoryRemainingLabel(createdMs))
            }
            val viewCount = remember(story.viewedByUids, story.authorUid) {
                story.viewedByUids.count { it.isNotBlank() && it != story.authorUid }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (story.statusType == SocialConstants.STATUS_APP_CARD) {
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF2B1B4E), Color(0xFF150E24), Color(0xFF0E0A14))
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF0E0A14), Color(0xFF0E0A14))
                            )
                        }
                    )
            ) {
                if (story.statusType == SocialConstants.STATUS_APP_CARD) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AppCardVisual(
                            category = story.cardCategory.orEmpty(),
                            title = story.cardTitle.orEmpty().ifBlank { "Kartu LifeLedger" },
                            subtitle = story.cardSubtitle.orEmpty(),
                            metricText = story.cardMetric.orEmpty(),
                            hideAmount = story.cardHideAmount,
                            payload = story.cardPayload.orEmpty(),
                            isDarkBackdrop = true
                        )
                    }
                } else {
                    val imageModel = remember(story.imageUrl) {
                        SocialMediaHelper.toCoilImageModel(story.imageUrl)
                    }
                    AsyncImage(
                        model = imageModel,
                        contentDescription = story.caption.ifBlank { "Status ${story.authorName}" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Tap zones for previous / next story within group (horizontal drag still swipes pager!)
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(0.32f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { goPrev() }
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.68f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { goNext() }
                    )
                }

                // Top gradient scrim + segmented progress matching current author's story count
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .align(Alignment.TopCenter),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        stories.forEachIndexed { idx, _ ->
                            val barProgress = when {
                                idx < safeStoryIdx -> 1f
                                idx == safeStoryIdx -> progressAnim.value
                                else -> 0f
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.32f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(barProgress.coerceIn(0f, 1f))
                                        .background(Color.White)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("story_viewer_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Tutup status",
                                tint = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (story.authorName.firstOrNull() ?: 'S').uppercase(),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isMine) "Status Saya" else story.authorName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1
                            )
                        }
                        if (isMine) {
                            IconButton(
                                onClick = onAddOrReplaceStory,
                                modifier = Modifier.testTag("story_replace_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = "Tambah status baru",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = {
                                    activeStoryForOverlay = story
                                    showDeleteConfirm = true
                                },
                                modifier = Modifier.testTag("story_delete_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Hapus status",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                // Bottom gradient scrim + caption + view count (own) / reply bar (friend)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .align(Alignment.BottomCenter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (story.caption.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.45f)
                        ) {
                            Text(
                                text = story.caption,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                            )
                        }
                    }

                    if (story.reactions.isNotEmpty()) {
                        ReactionChipsRow(
                            reactions = story.reactions,
                            currentUid = currentUid,
                            onToggleEmoji = { emoji -> onToggleReaction(story, emoji) }
                        )
                    }

                    if (isMine) {
                        QuickReactionBar(
                            visible = true,
                            selectedEmoji = story.reactions[currentUid],
                            onSelectEmoji = { emoji -> onToggleReaction(story, emoji) },
                            onExpandEmojiPicker = {
                                activeStoryForOverlay = story
                                showEmojiPickerSheet = true
                            }
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier.testTag("story_view_count_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Visibility,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${viewCount}x dilihat",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                            }
                        }
                    } else {
                        if (showReactionBar) {
                            QuickReactionBar(
                                visible = true,
                                selectedEmoji = story.reactions[currentUid],
                                onSelectEmoji = { emoji ->
                                    onToggleReaction(story, emoji)
                                    showReactionBar = false
                                },
                                onExpandEmojiPicker = {
                                    showReactionBar = false
                                    activeStoryForOverlay = story
                                    showEmojiPickerSheet = true
                                }
                            )
                        }

                        fun submitStoryReply() {
                            val trimmed = replyDraft.trim()
                            if (trimmed.isNotEmpty()) {
                                onReplyToStory(story, trimmed)
                                replyDraft = ""
                                focusManager.clearFocus()
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (replyDraft.isEmpty()) {
                                            Text(
                                                text = "Balas...",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White.copy(alpha = 0.78f)
                                            )
                                        }
                                        BasicTextField(
                                            value = replyDraft,
                                            onValueChange = { replyDraft = it.take(300) },
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                                            cursorBrush = SolidColor(Color.White),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.Sentences,
                                                imeAction = ImeAction.Send
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onSend = { submitStoryReply() }
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { isReplyFocused = it.isFocused }
                                                .testTag("story_reply_input")
                                        )
                                    }
                                    IconButton(
                                        onClick = { showReactionBar = !showReactionBar },
                                        modifier = Modifier.testTag("story_reaction_toggle_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AddReaction,
                                            contentDescription = "Beri reaksi cepat",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }

                            if (replyDraft.trim().isNotEmpty()) {
                                Surface(
                                    onClick = { submitStoryReply() },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("story_reply_send_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Send,
                                            contentDescription = "Kirim balasan status",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val overlayStory = activeStoryForOverlay ?: groups.getOrNull(pagerState.currentPage)?.stories?.firstOrNull()
    if (showEmojiPickerSheet && overlayStory != null) {
        EmojiPickerBottomSheet(
            selectedEmoji = overlayStory.reactions[currentUid],
            onSelectEmoji = { emoji ->
                onToggleReaction(overlayStory, emoji)
                showEmojiPickerSheet = false
            },
            onDismiss = { showEmojiPickerSheet = false }
        )
    }

    if (showDeleteConfirm && overlayStory != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Status?") },
            text = { Text("Status ini akan dihapus untuk dirimu dan semua teman.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteStory(overlayStory)
                    }
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Batal") }
            }
        )
    }
}

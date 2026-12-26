package com.example.ui.social

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.data.local.entity.AccountEntity
import com.example.data.social.CustomSticker
import com.example.data.social.CustomStickerStore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.util.formatRupiah
import com.example.core.util.formatTimeOnly
import com.example.core.util.moodEmojiAndLabel
import com.example.data.social.AudioPlaybackState
import com.example.data.social.ChatStickerPack
import com.example.data.social.MediaUploadItem
import com.example.data.social.RemoteChatMessage
import com.example.data.social.RemoteFriendEntry
import com.example.data.social.RemoteSplitBill
import com.example.data.social.SocialConstants
import com.example.data.social.SocialMediaHelper
import com.example.data.social.VoiceNotePlayer
import com.example.data.social.VoiceNoteRecorder
import com.example.ui.components.FastSwipeableSnackbarHost
import com.example.ui.state.MainUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    state: MainUiState,
    currentUid: String,
    friend: RemoteFriendEntry,
    messages: List<RemoteChatMessage>,
    splitBills: List<RemoteSplitBill> = emptyList(),
    pendingUploads: List<MediaUploadItem> = emptyList(),
    friendLastReadAtMillis: Long? = null,
    errorMessage: String?,
    onDismissError: () -> Unit = {},
    snackbarHostState: SnackbarHostState,
    onSendText: (String, RemoteChatMessage?) -> Unit,
    onSendSticker: (String) -> Unit = {},
    onSendCustomSticker: (CustomSticker) -> Unit = {},
    onSendImage: (Uri, String) -> Unit = { _, _ -> },
    onSendVoiceNote: (File, Long) -> Unit = { _, _ -> },
    onToggleReaction: (RemoteChatMessage, String) -> Unit = { _, _ -> },
    onEditMessage: (RemoteChatMessage, String) -> Unit = { _, _ -> },
    onDeleteMessage: (RemoteChatMessage) -> Unit = {},
    onDeleteSplitBill: (RemoteSplitBill) -> Unit = {},
    onShareMood: (Int, String, String) -> Unit,
    onOpenCreateSplitBill: () -> Unit,
    onOpenTransferSaldo: () -> Unit = {},
    onAcceptTransfer: (RemoteChatMessage, AccountEntity?) -> Unit = { _, _ -> },
    onDeclineTransfer: (RemoteChatMessage) -> Unit = {},
    onOpenShareAppData: () -> Unit = {},
    onOpenSplitBillsTab: () -> Unit,
    onShowToast: (String) -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val messageInputFocusRequester = remember { FocusRequester() }
    val chatId = remember(currentUid, friend.friendUid) {
        SocialConstants.buildChatId(currentUid, friend.friendUid)
    }
    val roomUploads = remember(pendingUploads, chatId) {
        pendingUploads.filter { it.chatId == chatId }.asReversed()
    }
    val playbackState by VoiceNotePlayer.state.collectAsStateWithLifecycle()
    val recorder = remember(context) { VoiceNoteRecorder(context) }
    var customStickers by remember(context) { mutableStateOf(CustomStickerStore.loadStickers(context)) }
    var pendingDeleteCustomSticker by remember { mutableStateOf<CustomSticker?>(null) }

    var textDraft by remember { mutableStateOf("") }
    var showMoodDialog by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showEmojiStickerPanel by remember { mutableStateOf(false) }
    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var photoCaptionDraft by remember { mutableStateOf("") }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }
    var stickerCameraTempUri by remember { mutableStateOf<Uri?>(null) }
    var previewImage by remember { mutableStateOf<Pair<String, String>?>(null) }
    var actionSheetMessage by remember { mutableStateOf<RemoteChatMessage?>(null) }
    var emojiPickerTargetMessage by remember { mutableStateOf<RemoteChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<RemoteChatMessage?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var deletingMessage by remember { mutableStateOf<RemoteChatMessage?>(null) }
    var replyingToMessage by remember { mutableStateOf<RemoteChatMessage?>(null) }
    var deletingSplitBill by remember { mutableStateOf<RemoteSplitBill?>(null) }
    var acceptingTransferMsg by remember { mutableStateOf<RemoteChatMessage?>(null) }

    val splitBillMap = remember(splitBills) { splitBills.associateBy { it.billId } }

    var isRecording by remember { mutableStateOf(false) }
    var recordElapsedMs by remember { mutableLongStateOf(0L) }
    val recordAmplitudes = remember { mutableStateListOf<Float>() }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopAndDiscard()
            VoiceNotePlayer.stop()
        }
    }

    BackHandler {
        when {
            isRecording -> {
                recorder.stopAndDiscard()
                isRecording = false
                recordElapsedMs = 0L
                recordAmplitudes.clear()
            }
            showEmojiStickerPanel -> showEmojiStickerPanel = false
            replyingToMessage != null -> replyingToMessage = null
            else -> onBack()
        }
    }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val reversedMessages = remember(messages) { messages.asReversed() }

    LaunchedEffect(messages.size, roomUploads.size) {
        if (messages.isNotEmpty() || roomUploads.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(imeBottomPx) {
        if (imeBottomPx > 0 && (messages.isNotEmpty() || roomUploads.isNotEmpty())) {
            listState.animateScrollToItem(0)
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (isRecording) {
                recordElapsedMs = recorder.elapsedMillis()
                recordAmplitudes.add(recorder.sampleNormalizedAmplitude())
                if (recordAmplitudes.size > 24) recordAmplitudes.removeAt(0)
                if (recordElapsedMs >= SocialMediaHelper.MAX_VOICE_DURATION_MS - 400L) {
                    val result = recorder.stopAndReturn()
                    isRecording = false
                    recordElapsedMs = 0L
                    recordAmplitudes.clear()
                    if (result != null) onSendVoiceNote(result.first, result.second)
                    break
                }
                delay(140L)
            }
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoCaptionDraft = ""
            pendingPhotoUri = uri
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraTempUri
        if (success && uri != null) {
            photoCaptionDraft = ""
            pendingPhotoUri = uri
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
            onShowToast("Izin kamera diperlukan untuk mengambil foto.")
        }
    }

    fun handleNewStickerUri(uri: Uri) {
        scope.launch {
            CustomStickerStore.createAndSaveSticker(context, uri)
                .onSuccess { created ->
                    customStickers = CustomStickerStore.loadStickers(context)
                    onShowToast("Stiker kustom berhasil dibuat!")
                    onSendCustomSticker(created)
                }
                .onFailure { err ->
                    onShowToast(err.message ?: "Gagal membuat stiker.")
                }
        }
    }

    val stickerGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) handleNewStickerUri(uri)
    }

    val stickerCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = stickerCameraTempUri
        if (success && uri != null) handleNewStickerUri(uri)
    }

    val stickerCameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (_, uri) = SocialMediaHelper.createTempCameraCaptureUri(context)
            stickerCameraTempUri = uri
            stickerCameraLauncher.launch(uri)
        } else {
            onShowToast("Izin kamera diperlukan untuk membuat stiker.")
        }
    }

    fun startStickerCamera() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val (_, uri) = SocialMediaHelper.createTempCameraCaptureUri(context)
            stickerCameraTempUri = uri
            stickerCameraLauncher.launch(uri)
        } else {
            stickerCameraPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            VoiceNotePlayer.stop()
            val file = recorder.startRecording()
            if (file != null) {
                recordElapsedMs = 0L
                recordAmplitudes.clear()
                isRecording = true
            } else {
                onShowToast("Gagal memulai perekaman audio.")
            }
        } else {
            onShowToast("Izin mikrofon diperlukan untuk merekam Voice Note.")
        }
    }

    fun startCameraCapture() {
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

    fun startVoiceNote() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            VoiceNotePlayer.stop()
            val file = recorder.startRecording()
            if (file != null) {
                recordElapsedMs = 0L
                recordAmplitudes.clear()
                isRecording = true
            } else {
                onShowToast("Gagal memulai perekaman audio.")
            }
        } else {
            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun ensureSignedInForAction(): Boolean {
        val signedIn = try {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null
        } catch (_: Exception) {
            false
        }
        if (!signedIn) {
            if (errorMessage == null) {
                onShowToast("Sesi login belum aktif. Silakan masuk dengan Google terlebih dahulu.")
            }
            return false
        }
        return true
    }

    fun submitText() {
        val msg = textDraft.trim()
        if (msg.isNotEmpty() && ensureSignedInForAction()) {
            onSendText(msg, replyingToMessage)
            textDraft = ""
            replyingToMessage = null
        }
    }

    Scaffold(
        snackbarHost = { FastSwipeableSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Surface(
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                // Clean header strictly without call/video call shortcuts
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Kembali",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (friend.displayName.firstOrNull() ?: 'T').uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = friend.displayName.ifBlank { friend.friendCode },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "LV ${friend.level} • Streak ${friend.currentStreak}h",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { showMoodDialog = true },
                            modifier = Modifier.testTag("chat_share_mood_btn")
                        ) {
                            Icon(
                                Icons.Outlined.Mood,
                                contentDescription = "Bagikan Mood hari ini",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onOpenCreateSplitBill,
                            modifier = Modifier.testTag("chat_header_split_bill_btn")
                        ) {
                            Icon(
                                Icons.Outlined.ReceiptLong,
                                contentDescription = "Buat Split Bill bersama teman",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
                }
            },
        bottomBar = {
            Surface(
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(top = 4.dp, bottom = 8.dp)
                ) {
                    val activeReply = replyingToMessage
                    if (!isRecording && activeReply != null) {
                        val replySender = if (activeReply.senderUid == currentUid) "Kamu"
                        else activeReply.senderName.ifBlank { friend.displayName }
                        val replySnippet = formatMessagePreviewText(activeReply)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("chat_reply_preview_strip")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = replySender,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = replySnippet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { replyingToMessage = null },
                                    modifier = Modifier.testTag("chat_reply_cancel_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Batalkan balasan",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = isRecording,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "chat_composer_mode"
                    ) { recording ->
                        if (recording) {
                            VoiceRecordingBar(
                                elapsedMs = recordElapsedMs,
                                amplitudes = recordAmplitudes,
                                onCancel = {
                                    recorder.stopAndDiscard()
                                    isRecording = false
                                    recordElapsedMs = 0L
                                    recordAmplitudes.clear()
                                },
                                onSend = {
                                    val result = recorder.stopAndReturn()
                                    isRecording = false
                                    recordElapsedMs = 0L
                                    recordAmplitudes.clear()
                                    if (result != null) {
                                        onSendVoiceNote(result.first, result.second)
                                    } else {
                                        onShowToast("Rekaman terlalu singkat. Tahan bicara minimal 1 detik.")
                                    }
                                }
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 2.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (showEmojiStickerPanel) {
                                                    showEmojiStickerPanel = false
                                                    scope.launch {
                                                        delay(40)
                                                        messageInputFocusRequester.requestFocus()
                                                        keyboardController?.show()
                                                    }
                                                } else {
                                                    keyboardController?.hide()
                                                    focusManager.clearFocus()
                                                    scope.launch {
                                                        delay(60)
                                                        showEmojiStickerPanel = true
                                                    }
                                                }
                                            },
                                            modifier = Modifier.testTag("chat_sticker_button")
                                        ) {
                                            Icon(
                                                imageVector = if (showEmojiStickerPanel) Icons.Outlined.Keyboard else Icons.Outlined.SentimentSatisfied,
                                                contentDescription = if (showEmojiStickerPanel) "Tampilkan keyboard" else "Emoji & Stiker",
                                                tint = if (showEmojiStickerPanel) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(vertical = 10.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            if (textDraft.isEmpty()) {
                                                Text(
                                                    text = "Tulis pesan...",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                                )
                                            }
                                            BasicTextField(
                                                value = textDraft,
                                                onValueChange = { textDraft = it.take(500) },
                                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                    color = MaterialTheme.colorScheme.onSurface
                                                ),
                                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                maxLines = 4,
                                                keyboardOptions = KeyboardOptions(
                                                    capitalization = KeyboardCapitalization.Sentences,
                                                    imeAction = ImeAction.Send
                                                ),
                                                keyboardActions = KeyboardActions(
                                                    onSend = { submitText() }
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .focusRequester(messageInputFocusRequester)
                                                    .onFocusChanged { focusState ->
                                                        if (focusState.isFocused && showEmojiStickerPanel) {
                                                            showEmojiStickerPanel = false
                                                        }
                                                    }
                                                    .testTag("chat_message_input")
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                keyboardController?.hide()
                                                focusManager.clearFocus()
                                                showEmojiStickerPanel = false
                                                showAttachSheet = true
                                            },
                                            modifier = Modifier.testTag("chat_attach_button")
                                        ) {
                                            Icon(
                                                Icons.Outlined.AttachFile,
                                                contentDescription = "Kirim lampiran",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                val hasText = textDraft.trim().isNotEmpty()
                                Surface(
                                    onClick = {
                                        if (hasText) submitText() else startVoiceNote()
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag(if (hasText) "chat_send_button" else "chat_mic_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (hasText) Icons.AutoMirrored.Outlined.Send else Icons.Outlined.Mic,
                                            contentDescription = if (hasText) "Kirim pesan" else "Rekam voice note",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Inline WhatsApp-style Emoji | Stiker bottom panel
                    AnimatedVisibility(
                        visible = showEmojiStickerPanel && !isRecording,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        EmojiStickerBottomPanel(
                            customStickers = customStickers,
                            onAppendEmoji = { emoji ->
                                if (textDraft.length + emoji.length <= 500) {
                                    textDraft += emoji
                                }
                            },
                            onBackspace = {
                                if (textDraft.isNotEmpty()) {
                                    val len = textDraft.length
                                    val cp = Character.codePointBefore(textDraft, len)
                                    textDraft = textDraft.substring(0, (len - Character.charCount(cp)).coerceAtLeast(0))
                                }
                            },
                            onSelectBuiltInSticker = { sticker ->
                                if (ensureSignedInForAction()) {
                                    onSendSticker(sticker.id)
                                    showEmojiStickerPanel = false
                                }
                            },
                            onSelectCustomSticker = { sticker ->
                                if (ensureSignedInForAction()) {
                                    onSendCustomSticker(sticker)
                                    showEmojiStickerPanel = false
                                }
                            },
                            onDeleteCustomSticker = { sticker ->
                                pendingDeleteCustomSticker = sticker
                            },
                            onCreateStickerFromGallery = {
                                stickerGalleryPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onCreateStickerFromCamera = {
                                startStickerCamera()
                            },
                            onClose = { showEmojiStickerPanel = false },
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.45f)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                if (errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_error_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissError,
                                modifier = Modifier.testTag("chat_error_dismiss_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Tutup pesan error",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (reversedMessages.isEmpty() && roomUploads.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                            shadowElevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Mulai obrolan dengan ${friend.displayName.ifBlank { "teman" }}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "Kirim pesan, foto, voice note, mood hari ini, atau langsung buat Split Bill bersama!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Top)
                    ) {
                        items(
                            items = roomUploads,
                            key = { "upload_${it.localId}" }
                        ) { upload ->
                            UploadingMediaBubble(item = upload)
                        }
                        itemsIndexed(
                            items = reversedMessages,
                            key = { _, msg -> msg.messageId }
                        ) { index, msg ->
                            val msgTime = msg.createdAt?.toDate()?.time
                            val olderMsg = reversedMessages.getOrNull(index + 1)
                            val olderTime = olderMsg?.createdAt?.toDate()?.time
                            val showDateChip = msgTime != null &&
                                (olderTime == null || !isSameDay(msgTime, olderTime))
                            val isRead = msgTime != null &&
                                friendLastReadAtMillis != null &&
                                msgTime <= friendLastReadAtMillis

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (showDateChip && msgTime != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                        ) {
                                            Text(
                                                text = formatChatDateLabel(msgTime),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                val matchingBill = msg.splitBillId?.let { splitBillMap[it] }
                                ChatBubbleItem(
                                    message = msg,
                                    currentUid = currentUid,
                                    isMine = msg.senderUid == currentUid,
                                    isReadByFriend = isRead,
                                    matchingSplitBill = matchingBill,
                                    playbackState = playbackState,
                                    onLongPress = {
                                        if (!msg.isDeleted) {
                                            actionSheetMessage = msg
                                        }
                                    },
                                    onToggleReaction = { emoji ->
                                        onToggleReaction(msg, emoji)
                                    },
                                    onOpenFullscreenImage = { url, caption -> previewImage = url to caption },
                                    onTogglePlayVoice = {
                                        VoiceNotePlayer.togglePlay(
                                            context = context,
                                            key = msg.messageId,
                                            sourceUrl = msg.mediaUrl.orEmpty(),
                                            fallbackDurationMs = msg.mediaDurationMs ?: 0L
                                        )
                                    },
                                    onOpenSplitBills = onOpenSplitBillsTab,
                                    onRequestDeleteSplitBill = { bill -> deletingSplitBill = bill },
                                    onAcceptTransfer = { tMsg -> acceptingTransferMsg = tMsg },
                                    onDeclineTransfer = { tMsg -> onDeclineTransfer(tMsg) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingPhotoUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingPhotoUri = null },
            title = { Text("Kirim Foto") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AsyncImage(
                        model = uri,
                        contentDescription = "Pratinjau foto",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(18.dp))
                    )
                    OutlinedTextField(
                        value = photoCaptionDraft,
                        onValueChange = { photoCaptionDraft = it.take(200) },
                        label = { Text("Caption (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = uri
                        val cap = photoCaptionDraft.trim()
                        pendingPhotoUri = null
                        onSendImage(chosen, cap)
                    },
                    modifier = Modifier.testTag("chat_photo_send_confirm_btn")
                ) { Text("Kirim") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPhotoUri = null }) { Text("Batal") }
            }
        )
    }

    previewImage?.let { (url, caption) ->
        FullscreenPhotoDialog(
            imageUrl = url,
            title = friend.displayName.ifBlank { "Foto Chat" },
            caption = caption,
            onDismiss = { previewImage = null }
        )
    }

    if (showMoodDialog) {
        val localMood = state.life.latestMoodToday
        var selectedLevel by remember { mutableIntStateOf(localMood?.moodLevel ?: 4) }
        var moodNote by remember { mutableStateOf(localMood?.note?.take(120).orEmpty()) }
        val (emoji, label) = moodEmojiAndLabel(selectedLevel)

        AlertDialog(
            onDismissRequest = { showMoodDialog = false },
            title = { Text("Bagikan Mood Hari Ini") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Kartu mood akan dikirim tanpa data keuangan pribadi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        (1..5).forEach { lvl ->
                            val (e, _) = moodEmojiAndLabel(lvl)
                            val active = selectedLevel == lvl
                            Surface(
                                onClick = { selectedLevel = lvl },
                                shape = MaterialTheme.shapes.medium,
                                color = if (active) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = if (active) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            ) {
                                Text(
                                    text = e,
                                    style = MaterialTheme.typography.headlineSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "$emoji $label",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    OutlinedTextField(
                        value = moodNote,
                        onValueChange = { moodNote = it.take(120) },
                        label = { Text("Catatan singkat (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onShareMood(selectedLevel, label, moodNote.trim())
                        showMoodDialog = false
                    }
                ) { Text("Kirim Mood") }
            },
            dismissButton = {
                TextButton(onClick = { showMoodDialog = false }) { Text("Batal") }
            }
        )
    }

    // Long-press Message Action Bottom Sheet (Reactions + Edit / Delete / Copy)
    actionSheetMessage?.let { targetMsg ->
        val isMine = targetMsg.senderUid == currentUid
        val canCopy = !targetMsg.isDeleted && targetMsg.messageType != SocialConstants.MSG_STICKER &&
            targetMsg.messageType != SocialConstants.MSG_VOICE && targetMsg.text.isNotBlank()
        val canEdit = isMine && !targetMsg.isDeleted && targetMsg.messageType == SocialConstants.MSG_TEXT
        val canDelete = isMine && !targetMsg.isDeleted
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { actionSheetMessage = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    QuickReactionBar(
                        visible = true,
                        selectedEmoji = targetMsg.reactions[currentUid],
                        onSelectEmoji = { emoji ->
                            onToggleReaction(targetMsg, emoji)
                            actionSheetMessage = null
                        },
                        onExpandEmojiPicker = {
                            actionSheetMessage = null
                            emojiPickerTargetMessage = targetMsg
                        }
                    )
                }

                val snippet = when {
                    targetMsg.messageType == SocialConstants.MSG_STICKER -> {
                        val s = ChatStickerPack.findById(targetMsg.text)
                        if (s != null) "${s.emoji} ${s.label}" else "Stiker"
                    }
                    targetMsg.messageType == SocialConstants.MSG_IMAGE -> targetMsg.text.ifBlank { "Foto" }
                    targetMsg.messageType == SocialConstants.MSG_VOICE -> "Voice Note (${SocialMediaHelper.formatDurationMmSs(targetMsg.mediaDurationMs ?: 0L)})"
                    targetMsg.messageType == SocialConstants.MSG_SPLIT_BILL -> targetMsg.splitBillTitle ?: targetMsg.text
                    else -> targetMsg.text
                }
                if (snippet.isNotBlank()) {
                    Text(
                        text = snippet,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                MessageActionRow(
                    icon = Icons.AutoMirrored.Outlined.Reply,
                    label = "Balas",
                    tint = MaterialTheme.colorScheme.primary,
                    testTag = "chat_action_reply_btn",
                    onClick = {
                        replyingToMessage = targetMsg
                        actionSheetMessage = null
                    }
                )
                if (canCopy) {
                    MessageActionRow(
                        icon = Icons.Outlined.ContentCopy,
                        label = "Salin",
                        tint = MaterialTheme.colorScheme.onSurface,
                        testTag = "chat_action_copy_btn",
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Pesan LifeLedger", targetMsg.text))
                            actionSheetMessage = null
                            onShowToast("Pesan disalin.")
                        }
                    )
                }
                if (canEdit) {
                    MessageActionRow(
                        icon = Icons.Outlined.Edit,
                        label = "Edit",
                        tint = MaterialTheme.colorScheme.primary,
                        testTag = "chat_action_edit_btn",
                        onClick = {
                            actionSheetMessage = null
                            editDraft = targetMsg.text
                            editingMessage = targetMsg
                        }
                    )
                }
                if (canDelete) {
                    MessageActionRow(
                        icon = Icons.Outlined.DeleteOutline,
                        label = "Hapus",
                        tint = MaterialTheme.colorScheme.error,
                        testTag = "chat_action_delete_btn",
                        onClick = {
                            actionSheetMessage = null
                            deletingMessage = targetMsg
                        }
                    )
                }
            }
        }
    }

    emojiPickerTargetMessage?.let { targetMsg ->
        EmojiPickerBottomSheet(
            selectedEmoji = targetMsg.reactions[currentUid],
            onSelectEmoji = { emoji ->
                onToggleReaction(targetMsg, emoji)
                emojiPickerTargetMessage = null
            },
            onDismiss = { emojiPickerTargetMessage = null }
        )
    }

    if (showAttachSheet) {
        ChatAttachmentBottomSheet(
            onPickGallery = {
                galleryPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onOpenCamera = { startCameraCapture() },
            onOpenSplitBill = onOpenCreateSplitBill,
            onOpenTransferSaldo = onOpenTransferSaldo,
            onOpenShareMoment = onOpenShareAppData,
            onOpenMood = { showMoodDialog = true },
            onDismiss = { showAttachSheet = false }
        )
    }

    acceptingTransferMsg?.let { tMsg ->
        AcceptTransferAccountDialog(
            message = tMsg,
            accounts = state.finance.accounts,
            onConfirmAccept = { account ->
                acceptingTransferMsg = null
                onAcceptTransfer(tMsg, account)
            },
            onDismiss = { acceptingTransferMsg = null }
        )
    }

    pendingDeleteCustomSticker?.let { sticker ->
        AlertDialog(
            onDismissRequest = { pendingDeleteCustomSticker = null },
            title = { Text("Hapus Stiker Kustom?") },
            text = { Text("Stiker ini akan dihapus dari koleksi lokalmu.") },
            confirmButton = {
                Button(
                    onClick = {
                        customStickers = CustomStickerStore.deleteSticker(context, sticker.id)
                        pendingDeleteCustomSticker = null
                        onShowToast("Stiker kustom dihapus.")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteCustomSticker = null }) { Text("Batal") }
            }
        )
    }

    editingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Pesan") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it.take(500) },
                    label = { Text("Isi pesan") },
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_edit_message_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = editDraft.trim()
                        if (updated.isNotEmpty() && updated != msg.text) {
                            onEditMessage(msg, updated)
                        }
                        editingMessage = null
                    },
                    enabled = editDraft.trim().isNotEmpty(),
                    modifier = Modifier.testTag("chat_edit_message_save_btn")
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text("Batal") }
            }
        )
    }

    deletingMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { deletingMessage = null },
            title = { Text("Hapus Pesan?") },
            text = { Text("Pesan ini akan diganti menjadi \"Pesan telah dihapus\" untuk kamu dan temanmu.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMessage(msg)
                        deletingMessage = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("chat_delete_message_confirm_btn")
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deletingMessage = null }) { Text("Batal") }
            }
        )
    }

    deletingSplitBill?.let { bill ->
        AlertDialog(
            onDismissRequest = { deletingSplitBill = null },
            title = { Text("Hapus Split Bill?") },
            text = { Text("Split Bill \"${bill.title}\" akan dihapus permanen untuk semua peserta.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSplitBill(bill)
                        deletingSplitBill = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("chat_delete_split_bill_confirm_btn")
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deletingSplitBill = null }) { Text("Batal") }
            }
        )
    }
}

private fun formatMessagePreviewText(msg: RemoteChatMessage): String = when (msg.messageType) {
    SocialConstants.MSG_STICKER -> {
        if (CustomStickerStore.isCustomStickerText(msg.text)) "Stiker Kustom"
        else {
            val s = ChatStickerPack.findById(msg.text)
            if (s != null) "${s.emoji} ${s.label}" else "Stiker"
        }
    }
    SocialConstants.MSG_IMAGE -> msg.text.ifBlank { "Foto" }
    SocialConstants.MSG_VOICE -> "Voice Note (${SocialMediaHelper.formatDurationMmSs(msg.mediaDurationMs ?: 0L)})"
    SocialConstants.MSG_MOOD -> "Mood: ${msg.moodLabel ?: "Hari Ini"}"
    SocialConstants.MSG_SPLIT_BILL -> "Split Bill: ${msg.splitBillTitle ?: msg.text}"
    SocialConstants.MSG_TRANSFER -> "Transfer ${formatRupiah(msg.transferAmount ?: 0L)}"
    SocialConstants.MSG_APP_CARD -> "Momen: ${msg.cardTitle?.ifBlank { "Kartu Momen" } ?: "Kartu Momen"}"
    else -> msg.text
}

@Composable
private fun QuotedReplyBlock(
    senderName: String,
    text: String,
    replyType: String?,
    isMine: Boolean,
    modifier: Modifier = Modifier
) {
    val accentColor = if (isMine) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.primary
    val bgColor = if (isMine) Color.White.copy(alpha = 0.16f)
    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
    val titleText = if (replyType == SocialConstants.REPLY_TYPE_STATUS) {
        "Membalas Status • ${senderName.ifBlank { "Teman" }}"
    } else {
        senderName.ifBlank { "Pesan" }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(accentColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MessageActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = tint
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatBubbleItem(
    message: RemoteChatMessage,
    currentUid: String,
    isMine: Boolean,
    isReadByFriend: Boolean,
    matchingSplitBill: RemoteSplitBill?,
    playbackState: AudioPlaybackState,
    onLongPress: () -> Unit,
    onToggleReaction: (String) -> Unit,
    onOpenFullscreenImage: (String, String) -> Unit,
    onTogglePlayVoice: () -> Unit,
    onOpenSplitBills: () -> Unit,
    onRequestDeleteSplitBill: (RemoteSplitBill) -> Unit,
    onAcceptTransfer: (RemoteChatMessage) -> Unit = {},
    onDeclineTransfer: (RemoteChatMessage) -> Unit = {}
) {
    val alignment = if (isMine) Alignment.End else Alignment.Start
    val syncedTime = message.createdAt?.toDate()?.time
    val timeText = syncedTime?.let { formatTimeOnly(it) } ?: "Mengirim..."
    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isMine) 20.dp else 6.dp,
        bottomEnd = if (isMine) 6.dp else 20.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (message.isDeleted) {
            Surface(
                shape = bubbleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                shadowElevation = 0.dp,
                modifier = Modifier.widthIn(max = 260.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Pesan telah dihapus",
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
            return@Column
        }

        Box(
            modifier = Modifier
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {
                        if (message.messageType == SocialConstants.MSG_IMAGE && !message.mediaUrl.isNullOrBlank()) {
                            onOpenFullscreenImage(message.mediaUrl, message.text)
                        }
                    },
                    onLongClick = onLongPress
                )
        ) {
            when (message.messageType) {
                SocialConstants.MSG_STICKER -> {
                    val isCustom = CustomStickerStore.isCustomStickerText(message.text) && !message.mediaUrl.isNullOrBlank()
                    val sticker = if (!isCustom) ChatStickerPack.findById(message.text) else null
                    Column(
                        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        if (isCustom) {
                            val imgModel = remember(message.mediaUrl) {
                                SocialMediaHelper.toCoilImageModel(message.mediaUrl)
                            }
                            AsyncImage(
                                model = imgModel,
                                contentDescription = "Stiker kustom",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(136.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = sticker?.emoji ?: "✨",
                                    fontSize = 72.sp
                                )
                                Text(
                                    text = sticker?.label ?: message.text.ifBlank { "Stiker" },
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
                        ) {
                            MessageStatusFooter(
                                timeText = timeText,
                                isEdited = false,
                                isMine = isMine,
                                isSynced = syncedTime != null,
                                isRead = isReadByFriend,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                readTint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                SocialConstants.MSG_IMAGE -> {
                    Surface(
                        shape = bubbleShape,
                        color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (!isMine) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)) else null,
                        shadowElevation = 0.dp,
                        modifier = Modifier.widthIn(max = 268.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val chatImageModel = remember(message.mediaUrl) {
                                SocialMediaHelper.toCoilImageModel(message.mediaUrl)
                            }
                            AsyncImage(
                                model = chatImageModel,
                                contentDescription = message.text.ifBlank { "Foto dari ${message.senderName}" },
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(15.dp))
                            )
                            if (message.text.isNotBlank()) {
                                Text(
                                    text = message.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
                            MessageStatusFooter(
                                timeText = timeText,
                                isEdited = message.isEdited,
                                isMine = isMine,
                                isSynced = syncedTime != null,
                                isRead = isReadByFriend,
                                tint = if (isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                readTint = if (isMine) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                SocialConstants.MSG_VOICE -> {
                    Surface(
                        shape = bubbleShape,
                        color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = if (!isMine) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)) else null,
                        shadowElevation = 0.dp,
                        modifier = Modifier.widthIn(max = 285.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            VoiceNoteBubbleContent(
                                messageKey = message.messageId,
                                audioUrl = message.mediaUrl.orEmpty(),
                                durationMs = message.mediaDurationMs ?: 0L,
                                isMine = isMine,
                                playbackState = playbackState,
                                onTogglePlay = onTogglePlayVoice
                            )
                            MessageStatusFooter(
                                timeText = timeText,
                                isEdited = message.isEdited,
                                isMine = isMine,
                                isSynced = syncedTime != null,
                                isRead = isReadByFriend,
                                tint = if (isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                readTint = if (isMine) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
                SocialConstants.MSG_MOOD -> {
                    val lvl = message.moodLevel?.toInt() ?: 4
                    val (emoji, fallbackLabel) = moodEmojiAndLabel(lvl)
                    Surface(
                        shape = bubbleShape,
                        color = if (isMine) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                        modifier = Modifier.widthIn(max = 285.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Mood Hari Ini • ${message.senderName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(emoji, style = MaterialTheme.typography.headlineMedium)
                                Column {
                                    Text(
                                        text = message.moodLabel?.ifBlank { fallbackLabel } ?: fallbackLabel,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    if (message.text.isNotBlank()) {
                                        Text(message.text, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            MessageStatusFooter(
                                timeText = timeText,
                                isEdited = message.isEdited,
                                isMine = isMine,
                                isSynced = syncedTime != null,
                                isRead = isReadByFriend,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                readTint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
                SocialConstants.MSG_SPLIT_BILL -> {
                    Surface(
                        shape = bubbleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                        modifier = Modifier.widthIn(max = 285.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    Icons.Outlined.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Split Bill • ${message.senderName}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            Text(
                                text = message.splitBillTitle ?: message.text,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            message.splitBillTotal?.let { total ->
                                Text(
                                    text = "Total patungan: ${formatRupiah(total)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenSplitBills,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Lihat & Tandai Split Bill")
                            }
                            if (matchingSplitBill != null && matchingSplitBill.creatorUid == currentUid) {
                                TextButton(
                                    onClick = { onRequestDeleteSplitBill(matchingSplitBill) },
                                    modifier = Modifier
                                        .align(Alignment.End)
                                        .testTag("chat_split_bill_delete_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            MessageStatusFooter(
                                timeText = timeText,
                                isEdited = message.isEdited,
                                isMine = isMine,
                                isSynced = syncedTime != null,
                                isRead = isReadByFriend,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.72f),
                                readTint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
                SocialConstants.MSG_TRANSFER -> {
                    Surface(
                        shape = bubbleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        modifier = Modifier.widthIn(max = 292.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TransferMessageCardContent(
                                message = message,
                                isMine = isMine,
                                onClickAccept = { onAcceptTransfer(message) },
                                onClickDecline = { onDeclineTransfer(message) }
                            )
                            MessageStatusFooter(
                                timeText = timeText,
                                isEdited = message.isEdited,
                                isMine = isMine,
                                isSynced = syncedTime != null,
                                isRead = isReadByFriend,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                readTint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
                SocialConstants.MSG_APP_CARD -> {
                    Surface(
                        shape = bubbleShape,
                        color = if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        modifier = Modifier.widthIn(max = 290.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (!message.replyToText.isNullOrBlank()) {
                                QuotedReplyBlock(
                                    senderName = message.replyToSenderName.orEmpty(),
                                    text = message.replyToText,
                                    replyType = message.replyToType,
                                    isMine = false
                                )
                            }
                            AppCardVisual(
                                category = message.cardCategory.orEmpty(),
                                title = message.cardTitle.orEmpty().ifBlank { message.text },
                                subtitle = message.cardSubtitle.orEmpty(),
                                metricText = message.cardMetric.orEmpty(),
                                hideAmount = message.cardHideAmount,
                                payload = message.cardPayload.orEmpty()
                            )
                            if (message.text.isNotBlank()) {
                                Text(
                                    text = message.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                            }
                            MessageStatusFooter(
                                timeText = timeText,
                                isEdited = message.isEdited,
                                isMine = isMine,
                                isSynced = syncedTime != null,
                                isRead = isReadByFriend,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                readTint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .padding(horizontal = 6.dp)
                            )
                        }
                    }
                }
                else -> {
                    Surface(
                        shape = bubbleShape,
                        color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        tonalElevation = 0.dp,
                        border = if (!isMine) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)) else null,
                        modifier = Modifier.widthIn(max = 285.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!message.replyToText.isNullOrBlank()) {
                                QuotedReplyBlock(
                                    senderName = message.replyToSenderName.orEmpty(),
                                    text = message.replyToText,
                                    replyType = message.replyToType,
                                    isMine = isMine
                                )
                            }
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isMine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            MessageStatusFooter(
                                timeText = timeText,
                                isEdited = message.isEdited,
                                isMine = isMine,
                                isSynced = syncedTime != null,
                                isRead = isReadByFriend,
                                tint = if (isMine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                readTint = if (isMine) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
            }
        }

        if (message.reactions.isNotEmpty()) {
            ReactionChipsRow(
                reactions = message.reactions,
                currentUid = currentUid,
                onToggleEmoji = onToggleReaction,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

@Composable
private fun MessageStatusFooter(
    timeText: String,
    isEdited: Boolean,
    isMine: Boolean,
    isSynced: Boolean,
    isRead: Boolean,
    tint: Color,
    readTint: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (isEdited) {
            Text(
                text = "(diedit)",
                style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                color = tint
            )
        }
        Text(
            text = timeText,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
        if (isMine) {
            val statusIcon = when {
                !isSynced -> Icons.Outlined.Schedule
                isRead -> Icons.Outlined.DoneAll
                else -> Icons.Outlined.Done
            }
            val desc = when {
                !isSynced -> "Mengirim"
                isRead -> "Dibaca"
                else -> "Terkirim"
            }
            Icon(
                imageVector = statusIcon,
                contentDescription = desc,
                tint = if (isRead && isSynced) readTint else tint,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

private fun isSameDay(aMillis: Long, bMillis: Long): Boolean {
    val c1 = Calendar.getInstance().apply { timeInMillis = aMillis }
    val c2 = Calendar.getInstance().apply { timeInMillis = bMillis }
    return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) &&
        c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR)
}

private fun formatChatDateLabel(millis: Long): String {
    val now = System.currentTimeMillis()
    val yesterday = Calendar.getInstance().apply {
        timeInMillis = now
        add(Calendar.DAY_OF_YEAR, -1)
    }.timeInMillis
    return when {
        isSameDay(millis, now) -> "Hari Ini"
        isSameDay(millis, yesterday) -> "Kemarin"
        else -> SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(millis))
    }
}

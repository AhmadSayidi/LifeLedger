package com.example.ui.social

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.core.util.formatTimeOnly
import com.example.data.social.LeaderboardEntry
import com.example.data.social.RemoteDailyMoment
import com.example.data.social.RemoteFriendEntry
import com.example.data.social.RemoteFriendRequest
import com.example.data.social.RemoteSplitBill
import com.example.data.social.SocialUiState
import com.example.data.social.SocialUtils
import com.example.data.social.onGoogleSignInClicked
import com.example.data.social.shareSplitBillViaWhatsApp
import com.example.data.social.signOutGoogleAccount
import com.example.domain.usecase.GamificationEngine
import com.example.notification.SocialNotificationHelper
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FastSwipeableSnackbarHost
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.state.MainUiState

@Composable
fun SocialScreen(
    state: MainUiState,
    socialState: SocialUiState,
    snackbarHostState: SnackbarHostState,
    initialTab: Int = 0,
    splitBills: List<RemoteSplitBill> = emptyList(),
    dailyMoments: List<RemoteDailyMoment> = emptyList(),
    isUploadingMoment: Boolean = false,
    momentUploadProgress: Float = 0f,
    onPostDailyMoment: (Uri, String, () -> Unit) -> Unit = { _, _, _ -> },
    onToggleMomentReaction: (RemoteDailyMoment, String) -> Unit = { _, _ -> },
    onDeleteDailyMoment: (RemoteDailyMoment) -> Unit = {},
    onAuthSucceeded: () -> Unit,
    onSignedOut: () -> Unit,
    onAddFriendByCode: (String, () -> Unit) -> Unit,
    onSendFriendRequest: (String, () -> Unit) -> Unit = onAddFriendByCode,
    onAcceptFriendRequest: (RemoteFriendRequest) -> Unit = {},
    onRejectFriendRequest: (RemoteFriendRequest) -> Unit = {},
    onCancelFriendRequest: (RemoteFriendRequest) -> Unit = {},
    onSyncFcmToken: () -> Unit = {},
    onRemoveFriend: (String) -> Unit,
    onRefreshSocial: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onOpenChatWithFriend: (RemoteFriendEntry) -> Unit = {},
    onCreateSplitBill: (
        title: String,
        subtotal: Long,
        taxOrFee: Long,
        splitMethod: String,
        participantsWithShares: Map<String, Pair<String, Long>>,
        onSuccess: () -> Unit
    ) -> Unit = { _, _, _, _, _, _ -> },
    onMarkSplitBillWaitingPaid: (RemoteSplitBill) -> Unit = {},
    onConfirmSplitBillPaid: (RemoteSplitBill, String, Long?) -> Unit = { _, _, _ -> },
    onShowToast: (String) -> Unit,
    onBack: () -> Unit,
    embeddedInTab: Boolean = false
) {
    if (!embeddedInTab) {
        BackHandler { onBack() }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var isSigningIn by remember { mutableStateOf(false) }
    var friendQueryInput by remember { mutableStateOf("") }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf("") }
    var pendingDeleteFriend by remember { mutableStateOf<RemoteFriendEntry?>(null) }
    var showCreateSplitBill by remember { mutableStateOf(false) }
    var hasNotifPermission by remember {
        mutableStateOf(SocialNotificationHelper.canPostNotifications(context))
    }
    var hasPromptedNotif by rememberSaveable { mutableStateOf(false) }
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            onSyncFcmToken()
            onShowToast("Notifikasi chat & permintaan teman diaktifkan.")
        }
    }

    LaunchedEffect(socialState.isSignedIn) {
        if (socialState.isSignedIn) {
            onSyncFcmToken()
        }
        hasNotifPermission = SocialNotificationHelper.canPostNotifications(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission && !hasPromptedNotif) {
            hasPromptedNotif = true
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val acceptedFriends = remember(socialState.friends, socialState.acceptedRequestUids) {
        socialState.friends.filter { it.friendUid in socialState.acceptedRequestUids }
    }
    val legacyUnverifiedFriends = remember(socialState.friends, socialState.acceptedRequestUids) {
        socialState.friends.filter { it.friendUid !in socialState.acceptedRequestUids }
    }

    val gProfile = state.gamification.profile
    val localLevelInfo = remember(gProfile.totalXp) {
        GamificationEngine.computeLevelProgress(gProfile.totalXp)
    }
    val personalBest = remember(gProfile, state.gamification.events) {
        GamificationEngine.computePersonalBest(gProfile, state.gamification.events)
    }
    val currentWeekKey = remember { SocialUtils.currentIsoWeekKey() }

    val leaderboard = remember(
        socialState.isSignedIn,
        socialState.uid,
        socialState.friendCode,
        socialState.displayName,
        socialState.friends,
        localLevelInfo.level,
        gProfile.totalXp,
        gProfile.currentAppStreak,
        personalBest.xpThisWeek,
        currentWeekKey
    ) {
        val entries = mutableListOf<LeaderboardEntry>()
        if (socialState.isSignedIn) {
            entries.add(
                LeaderboardEntry(
                    uid = socialState.uid,
                    friendCode = socialState.friendCode.ifBlank { "-" },
                    displayName = socialState.displayName.ifBlank { "Kamu" },
                    level = localLevelInfo.level,
                    totalXp = gProfile.totalXp,
                    weeklyXp = personalBest.xpThisWeek,
                    currentStreak = gProfile.currentAppStreak,
                    isCurrentUser = true
                )
            )
        }
        socialState.friends.forEach { friend ->
            entries.add(
                LeaderboardEntry(
                    uid = friend.friendUid,
                    friendCode = friend.friendCode,
                    displayName = friend.displayName.ifBlank { friend.friendCode },
                    level = friend.level.toInt().coerceAtLeast(1),
                    totalXp = friend.totalXp,
                    weeklyXp = SocialUtils.effectiveWeeklyXp(friend.weeklyXp, friend.weekKey, currentWeekKey),
                    currentStreak = friend.currentStreak.toInt().coerceAtLeast(0),
                    isCurrentUser = false
                )
            )
        }
        entries.sortedWith(
            compareByDescending<LeaderboardEntry> { it.weeklyXp }
                .thenByDescending { it.totalXp }
                .thenByDescending { it.level }
        )
    }

    Scaffold(
        snackbarHost = { FastSwipeableSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = if (embeddedInTab) {
            androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
        } else {
            androidx.compose.material3.ScaffoldDefaults.contentWindowInsets
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = if (embeddedInTab) 140.dp else 36.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!embeddedInTab) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("social_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sosial & Teman", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = "Leaderboard XP, chat teman & Split Bill real-time",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (socialState.isSignedIn) {
                            IconButton(
                                onClick = onRefreshSocial,
                                enabled = !socialState.isSyncing,
                                modifier = Modifier.testTag("social_refresh_button")
                            ) {
                                if (socialState.isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "Sinkronkan XP & teman")
                                }
                            }
                        }
                    }
                }

                // Privacy Guarantee Banner (always visible)
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Privasi terjaga: saldo, transaksi, hutang/piutang & omzet Bisnis Pulsa tetap 100% lokal. Hanya nama tampilan, level, XP, dan streak yang disinkronkan.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                    // Notification permission reminder card (Android 13+)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Aktifkan notifikasi agar tidak ketinggalan chat baru & permintaan teman.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    modifier = Modifier.testTag("social_enable_notif_button")
                                ) {
                                    Text("Aktifkan")
                                }
                            }
                        }
                    }
                }

                if (!socialState.isSignedIn) {
                    // Guest / Offline mode card
                    item {
                        LedgerCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Group,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Mode Tamu Offline Aktif",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "Opsional — tidak wajib login untuk mencatat harian",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Text(
                                    text = "Masuk dengan akun Google untuk mendapatkan Kode Teman unik (LL-XXXXXX), menambahkan teman, dan bersaing sehat di Leaderboard XP mingguan.",
                                    style = MaterialTheme.typography.bodySmall
                                )

                                socialState.errorMessage?.let { err ->
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                Button(
                                    onClick = {
                                        isSigningIn = true
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onAuthSuccess = {
                                                isSigningIn = false
                                                onAuthSucceeded()
                                            },
                                            onAuthError = { msg ->
                                                isSigningIn = false
                                                onShowToast(msg)
                                            },
                                            onAuthCancelled = {
                                                isSigningIn = false
                                            }
                                        )
                                    },
                                    enabled = !isSigningIn,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("social_google_signin_button")
                                ) {
                                    if (isSigningIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Menghubungkan...")
                                    } else {
                                        Text("Masuk dengan Google")
                                    }
                                }

                                Text(
                                    text = "Catatan: Login menggunakan Google Sign-In yang sudah terhubung dengan Firebase proyek ini.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    // Signed-In Profile Card
                    item {
                        val primary = MaterialTheme.colorScheme.primary
                        val container = MaterialTheme.colorScheme.primaryContainer
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = container,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(primary.copy(alpha = 0.22f), container)
                                        )
                                    )
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = (socialState.displayName.firstOrNull() ?: 'L').uppercase(),
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = socialState.displayName.ifBlank { "Pengguna LifeLedger" },
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            IconButton(
                                                onClick = {
                                                    nameDraft = socialState.displayName
                                                    showEditNameDialog = true
                                                },
                                                modifier = Modifier.testTag("social_edit_name_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Edit,
                                                    contentDescription = "Ubah nama tampilan",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        if (socialState.email.isNotBlank()) {
                                            Text(
                                                text = socialState.email,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Friend Code Box + Copy Button
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = "Kode Teman Unik",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = socialState.friendCode.ifBlank { "Menyiapkan..." },
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                val code = socialState.friendCode
                                                if (code.isNotBlank()) {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    clipboard.setPrimaryClip(ClipData.newPlainText("Kode Teman LifeLedger", code))
                                                    onShowToast("Kode teman $code disalin!")
                                                }
                                            },
                                            enabled = socialState.friendCode.isNotBlank(),
                                            modifier = Modifier.testTag("social_copy_code_button")
                                        ) {
                                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Salin")
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        StatusPill(
                                            text = "LV ${localLevelInfo.level}",
                                            textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                        )
                                        StatusPill(
                                            text = "${personalBest.xpThisWeek} XP mgg",
                                            textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                        )
                                        StatusPill(
                                            text = "${gProfile.currentAppStreak}h streak",
                                            textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            signOutGoogleAccount(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onComplete = onSignedOut
                                            )
                                        },
                                        modifier = Modifier.testTag("social_signout_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Keluar")
                                    }
                                }

                                // Sync Status line
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val offline = socialState.errorMessage != null
                                    Icon(
                                        imageVector = if (offline) Icons.Outlined.CloudOff else Icons.Outlined.CloudDone,
                                        contentDescription = null,
                                        tint = if (offline) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    val statusText = when {
                                        socialState.isSyncing -> "Menyinkronkan ke cloud..."
                                        socialState.errorMessage != null -> socialState.errorMessage
                                        socialState.lastSyncedAtMillis > 0L ->
                                            "Tersinkronisasi pukul ${formatTimeOnly(socialState.lastSyncedAtMillis)}"
                                        else -> "Terhubung ke cloud"
                                    }
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (offline) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }

                    // Private BeReal-style Daily Moments section (visible strictly to author + accepted friends)
                    item {
                        DailyMomentsSection(
                            currentUid = socialState.uid,
                            moments = dailyMoments,
                            acceptedFriendCount = acceptedFriends.size,
                            isUploading = isUploadingMoment,
                            uploadProgress = momentUploadProgress,
                            onPostMoment = onPostDailyMoment,
                            onToggleReaction = onToggleMomentReaction,
                            onDeleteMoment = onDeleteDailyMoment,
                            onShowToast = onShowToast
                        )
                    }

                    // Send Friend Request Card (two-way approval)
                    item {
                        LedgerCard {
                            Text(
                                text = "Kirim Permintaan Teman",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Cari menggunakan Kode Teman (LL-XXXXXX), username, email, atau User ID. Chat & Split Bill hanya aktif setelah permintaan diterima kedua pihak.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = friendQueryInput,
                                    onValueChange = { friendQueryInput = it.take(120) },
                                    label = { Text("Kode / Username / Email / ID") },
                                    placeholder = { Text("LL-XXXXXX atau nama") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("social_friend_code_input")
                                )
                                Button(
                                    onClick = {
                                        onSendFriendRequest(friendQueryInput.trim()) {
                                            friendQueryInput = ""
                                            selectedTab = 1
                                        }
                                    },
                                    enabled = !socialState.isAddingFriend && friendQueryInput.trim().length >= 2,
                                    modifier = Modifier.testTag("social_add_friend_button")
                                ) {
                                    if (socialState.isAddingFriend) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Kirim")
                                    }
                                }
                            }
                        }
                    }

                    // Tabs: Leaderboard | Teman | Split Bill
                    item {
                        TabRow(selectedTabIndex = selectedTab) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                modifier = Modifier.testTag("social_tab_leaderboard"),
                                text = { Text("XP", maxLines = 1) },
                                icon = { Icon(Icons.Outlined.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                modifier = Modifier.testTag("social_tab_friends"),
                                text = {
                                    Text(
                                        text = "Teman (${acceptedFriends.size})",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                icon = {
                                    val pendingCount = socialState.incomingRequests.size
                                    if (pendingCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge {
                                                    Text(pendingCount.coerceAtMost(99).toString())
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Outlined.Group, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                    } else {
                                        Icon(Icons.Outlined.Group, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                }
                            )
                            Tab(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                modifier = Modifier.testTag("social_tab_split_bills"),
                                text = { Text("Bill (${splitBills.size})", maxLines = 1) },
                                icon = { Icon(Icons.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                    }

                    when (selectedTab) {
                        0 -> {
                            item {
                                Text(
                                    text = "Peringkat XP Mingguan • $currentWeekKey",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            itemsIndexed(
                                items = leaderboard,
                                key = { _, item -> "lb_${item.uid}" }
                            ) { index, entry ->
                                LeaderboardRowCard(rank = index + 1, entry = entry)
                            }
                        }
                        1 -> {
                            if (socialState.incomingRequests.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Permintaan Masuk (${socialState.incomingRequests.size})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                items(
                                    items = socialState.incomingRequests,
                                    key = { "req_in_${it.requestId}" }
                                ) { req ->
                                    IncomingFriendRequestCard(
                                        request = req,
                                        onAccept = { onAcceptFriendRequest(req) },
                                        onReject = { onRejectFriendRequest(req) }
                                    )
                                }
                            }

                            if (socialState.sentRequests.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Permintaan Terkirim (${socialState.sentRequests.size})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                items(
                                    items = socialState.sentRequests,
                                    key = { "req_out_${it.requestId}" }
                                ) { req ->
                                    SentFriendRequestCard(
                                        request = req,
                                        onCancel = { onCancelFriendRequest(req) }
                                    )
                                }
                            }

                            item {
                                Text(
                                    text = "Teman Diterima (${acceptedFriends.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }

                            if (acceptedFriends.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Outlined.Group,
                                        title = "Belum ada teman terhubung dua arah",
                                        subtitle = "Bagikan kode ${socialState.friendCode} atau kirim permintaan di atas. Setelah kedua pihak menerima, chat & Split Bill langsung aktif!"
                                    )
                                }
                            } else {
                                item {
                                    Text(
                                        text = "Ketuk nama teman untuk membuka ruang chat & kirim Split Bill.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                items(
                                    items = acceptedFriends,
                                    key = { "friend_${it.friendUid}" }
                                ) { friend ->
                                    FriendListItemCard(
                                        friend = friend,
                                        currentWeekKey = currentWeekKey,
                                        onChatClick = { onOpenChatWithFriend(friend) },
                                        onRemoveClick = { pendingDeleteFriend = friend }
                                    )
                                }
                            }

                            if (legacyUnverifiedFriends.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Perlu Konfirmasi Ulang (${legacyUnverifiedFriends.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                items(
                                    items = legacyUnverifiedFriends,
                                    key = { "legacy_${it.friendUid}" }
                                ) { friend ->
                                    Surface(
                                        shape = MaterialTheme.shapes.large,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = friend.displayName.ifBlank { friend.friendCode },
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                                )
                                                Text(
                                                    text = "${friend.friendCode} • Perlu persetujuan 2 arah agar chat aktif",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            FilledTonalButton(
                                                onClick = { onSendFriendRequest(friend.friendCode) {} }
                                            ) {
                                                Text("Minta")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            item {
                                Button(
                                    onClick = { showCreateSplitBill = true },
                                    enabled = acceptedFriends.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("social_create_split_bill_btn")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Buat Split Bill")
                                }
                            }
                            if (splitBills.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Outlined.ReceiptLong,
                                        title = "Belum ada Split Bill",
                                        subtitle = "Buat patungan dengan teman yang sudah terhubung. Piutang lokal otomatis tercatat & bisa dibagikan ke WhatsApp."
                                    )
                                }
                            } else {
                                items(
                                    items = splitBills,
                                    key = { "bill_${it.billId}" }
                                ) { bill ->
                                    SplitBillCard(
                                        bill = bill,
                                        currentUid = socialState.uid,
                                        accounts = state.finance.accounts,
                                        onMarkWaitingPaid = { onMarkSplitBillWaitingPaid(bill) },
                                        onConfirmParticipantPaid = { pUid, accId ->
                                            onConfirmSplitBillPaid(bill, pUid, accId)
                                        },
                                        onShareWhatsApp = {
                                            shareSplitBillViaWhatsApp(context, bill) { msg -> onShowToast(msg) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Ubah Nama Tampilan") },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(60) },
                    label = { Text("Nama di Leaderboard") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateDisplayName(nameDraft)
                        showEditNameDialog = false
                    },
                    enabled = nameDraft.trim().isNotEmpty()
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) { Text("Batal") }
            }
        )
    }

    pendingDeleteFriend?.let { friend ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFriend = null },
            title = { Text("Hapus Teman?") },
            text = { Text("Hapus ${friend.displayName} (${friend.friendCode}) dari daftar teman dan leaderboard?") },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveFriend(friend.friendUid)
                        pendingDeleteFriend = null
                    }
                ) { Text("Hapus") }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDeleteFriend = null }) { Text("Batal") }
            }
        )
    }

    if (showCreateSplitBill && socialState.isSignedIn) {
        CreateSplitBillDialog(
            currentUid = socialState.uid,
            currentDisplayName = socialState.displayName.ifBlank { "Kamu" },
            friends = acceptedFriends,
            onSubmit = { title, subtotal, tax, method, participants ->
                onCreateSplitBill(title, subtotal, tax, method, participants) {
                    showCreateSplitBill = false
                    selectedTab = 2
                }
            },
            onDismiss = { showCreateSplitBill = false }
        )
    }
}

@Composable
private fun IncomingFriendRequestCard(
    request: RemoteFriendRequest,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("friend_request_in_${request.requestId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = (request.fromName.firstOrNull() ?: 'T').uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.fromName.ifBlank { request.fromFriendCode },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${request.fromFriendCode} • Ingin berteman denganmu",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("friend_reject_${request.requestId}")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tolak")
                }
                Button(
                    onClick = onAccept,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("friend_accept_${request.requestId}")
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Terima")
                }
            }
        }
    }
}

@Composable
private fun SentFriendRequestCard(
    request: RemoteFriendRequest,
    onCancel: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("friend_request_out_${request.requestId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.toName.ifBlank { request.toFriendCode },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = request.toFriendCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StatusPill(
                        text = "Menunggu",
                        textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                }
            }
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("friend_cancel_${request.requestId}")
            ) {
                Text("Batalkan", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun LeaderboardRowCard(rank: Int, entry: LeaderboardEntry) {
    val rankColor = when (rank) {
        1 -> Color(0xFFD4A024)
        2 -> Color(0xFF8A99A8)
        3 -> Color(0xFFB57245)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val rankTextColor = if (rank <= 3) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (entry.isCurrentUser) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (entry.isCurrentUser) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(rankColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = rankTextColor
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (entry.isCurrentUser) "${entry.displayName} (Kamu)" else entry.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "LV ${entry.level}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.LocalFireDepartment,
                            contentDescription = null,
                            tint = Color(0xFFD85A26),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${entry.currentStreak}h",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = entry.friendCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${entry.weeklyXp} XP",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun FriendListItemCard(
    friend: RemoteFriendEntry,
    currentWeekKey: String,
    onChatClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    val weekXp = SocialUtils.effectiveWeeklyXp(friend.weeklyXp, friend.weekKey, currentWeekKey)
    Surface(
        onClick = onChatClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("friend_card_${friend.friendUid}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = (friend.displayName.firstOrNull() ?: 'T').uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = friend.displayName.ifBlank { friend.friendCode },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${friend.friendCode} • LV ${friend.level} • Streak ${friend.currentStreak}h • $weekXp XP mgg",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onChatClick) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Chat dengan ${friend.displayName}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onRemoveClick) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Hapus teman ${friend.displayName}",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.LifeLedgerApp
import com.example.MainActivity
import com.example.R
import com.example.core.util.shiftIsoDate
import com.example.core.util.todayIsoDate
import kotlinx.coroutines.flow.first
import java.util.Calendar

private enum class DayBadgeStatus { DONE, FROZEN, EMPTY }

private data class WeekDayState(
    val label: String,
    val status: DayBadgeStatus,
    val isToday: Boolean
)

private data class LedgyWidgetSnapshot(
    val mascotRes: Int,
    val bgRes: Int,
    val message: String,
    val streakDays: Int,
    val doneCount: Int,
    val totalCount: Int,
    val nextHabitId: Long?,
    val nextHabitName: String?,
    val weekDays: List<WeekDayState>
)

class LedgyHabitWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        val openHomeIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        provideContent {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(snapshot.bgRes))
                    .cornerRadius(24.dp)
                    .padding(14.dp)
                    .clickable(actionStartActivity(openHomeIntent)),
                contentAlignment = Alignment.TopStart
            ) {
                Column(modifier = GlanceModifier.fillMaxSize()) {
                    // Header row: Mascot Ledgy + Dynamic Copy + Streak Badge
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            provider = ImageProvider(snapshot.mascotRes),
                            contentDescription = "Maskot Ledgy",
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier
                                .size(54.dp)
                                .cornerRadius(14.dp)
                        )
                        Spacer(modifier = GlanceModifier.width(10.dp))
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Ledgy • LifeLedger",
                                    style = TextStyle(
                                        color = ColorProvider(Color(0xDDFFFFFF)),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    maxLines = 1,
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                Box(
                                    modifier = GlanceModifier
                                        .background(Color(0x38FFFFFF))
                                        .cornerRadius(999.dp)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "🔥 ${snapshot.streakDays} Hari",
                                        style = TextStyle(
                                            color = ColorProvider(Color.White),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(modifier = GlanceModifier.height(3.dp))
                            Text(
                                text = snapshot.message,
                                style = TextStyle(
                                    color = ColorProvider(Color.White),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 2
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.height(10.dp))

                    // 7-Day Circle Strip (S S R K J S M)
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        snapshot.weekDays.forEachIndexed { index, day ->
                            if (index > 0) Spacer(modifier = GlanceModifier.width(4.dp))
                            val circleBg = when (day.status) {
                                DayBadgeStatus.DONE -> Color(0xFF34D399)
                                DayBadgeStatus.FROZEN -> Color(0xFF38BDF8)
                                DayBadgeStatus.EMPTY -> if (day.isToday) Color(0x66FFFFFF) else Color(0x2EFFFFFF)
                            }
                            val symbol = when (day.status) {
                                DayBadgeStatus.DONE -> "✔"
                                DayBadgeStatus.FROZEN -> "❄"
                                DayBadgeStatus.EMPTY -> if (day.isToday) "•" else ""
                            }
                            Column(
                                modifier = GlanceModifier.defaultWeight(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = GlanceModifier
                                        .size(24.dp)
                                        .background(circleBg)
                                        .cornerRadius(999.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = symbol,
                                        style = TextStyle(
                                            color = ColorProvider(Color.White),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1
                                    )
                                }
                                Spacer(modifier = GlanceModifier.height(2.dp))
                                Text(
                                    text = day.label,
                                    style = TextStyle(
                                        color = ColorProvider(
                                            if (day.isToday) Color.White else Color(0xCCFFFFFF)
                                        ),
                                        fontSize = 10.sp,
                                        fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    // Footer: Progress counter + Interactive Quick-Checkmark button
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = "Habit hari ini: ${snapshot.doneCount}/${snapshot.totalCount}",
                                style = TextStyle(
                                    color = ColorProvider(Color(0xEEFFFFFF)),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                            snapshot.nextHabitName?.let { nextName ->
                                Text(
                                    text = "Berikutnya: $nextName",
                                    style = TextStyle(
                                        color = ColorProvider(Color(0xCCFFFFFF)),
                                        fontSize = 10.sp
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        val allDone = snapshot.totalCount > 0 && snapshot.doneCount >= snapshot.totalCount
                        Box(
                            modifier = GlanceModifier
                                .background(if (allDone) Color(0x55FFFFFF) else Color.White)
                                .cornerRadius(999.dp)
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .clickable(actionRunCallback<QuickCheckHabitAction>()),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (allDone) "✔ Aman!" else "✔ Cek Cepat",
                                style = TextStyle(
                                    color = ColorProvider(if (allDone) Color.White else Color(0xFF065F46)),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun loadSnapshot(context: Context): LedgyWidgetSnapshot {
        val container = (context.applicationContext as LifeLedgerApp).container
        val db = container.database
        val habits = db.habitDao().observeActiveHabits().first()
        val logs = db.habitDao().observeAllLogs().first()
        val journals = db.journalDao().observeAll().first()

        val today = todayIsoDate()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val hasJournalToday = journals.any { it.entryDate == today && it.content.isNotBlank() }

        val logsByDate = logs.groupBy { it.logDate }
        val todayLogs = logsByDate[today].orEmpty()
        val completedHabitIdsToday = todayLogs.filter { it.completed }.map { it.habitId }.toSet()
        val doneCount = habits.count { it.id in completedHabitIdsToday }
        val totalCount = habits.size
        val maxStreak = habits.maxOfOrNull { it.currentStreak } ?: 0
        val nextHabit = habits.firstOrNull { it.id !in completedHabitIdsToday }

        // Build Monday -> Sunday week strip ("S S R K J S M")
        val cal = Calendar.getInstance()
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2 ... Sat=7
        val daysFromMonday = if (dayOfWeek == Calendar.SUNDAY) 6 else dayOfWeek - Calendar.MONDAY
        val mondayIso = shiftIsoDate(today, -daysFromMonday)
        val dayLabels = listOf("S", "S", "R", "K", "J", "S", "M")
        val weekDays = (0..6).map { offset ->
            val dateIso = shiftIsoDate(mondayIso, offset)
            val dateLogs = logsByDate[dateIso].orEmpty()
            val status = when {
                dateLogs.any { it.completed } -> DayBadgeStatus.DONE
                dateLogs.any { it.isFrozen } -> DayBadgeStatus.FROZEN
                else -> DayBadgeStatus.EMPTY
            }
            WeekDayState(
                label = dayLabels[offset],
                status = status,
                isToday = dateIso == today
            )
        }

        val (mascotRes, bgRes, message) = when {
            totalCount > 0 && doneCount >= totalCount -> Triple(
                R.drawable.ledgy_celebrate_1797938205683,
                R.drawable.bg_widget_emerald_grad,
                "Mantap! Streak aman! 🎉"
            )
            hour >= 18 && !hasJournalToday -> Triple(
                R.drawable.ledgy_sleepy_1797938208460,
                R.drawable.bg_widget_sleepy_grad,
                "Jangan lupa isi jurnal ya... 🥺"
            )
            doneCount > 0 -> Triple(
                R.drawable.ledgy_progress_1797938206247,
                R.drawable.bg_widget_indigo_grad,
                "Dikit lagi streak aman! 🎯"
            )
            else -> Triple(
                R.drawable.ledgy_morning_1797938207831,
                R.drawable.bg_widget_violet_grad,
                "Yuk mulai hari ini, Ahmad! 🔥"
            )
        }

        return LedgyWidgetSnapshot(
            mascotRes = mascotRes,
            bgRes = bgRes,
            message = message,
            streakDays = maxStreak,
            doneCount = doneCount,
            totalCount = totalCount,
            nextHabitId = nextHabit?.id,
            nextHabitName = nextHabit?.name,
            weekDays = weekDays
        )
    }
}

class QuickCheckHabitAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val container = (context.applicationContext as LifeLedgerApp).container
        val repo = container.repository
        val habits = container.database.habitDao().observeActiveHabits().first()
        val logs = container.database.habitDao().observeAllLogs().first()
        val today = todayIsoDate()
        val completedIds = logs.filter { it.logDate == today && it.completed }.map { it.habitId }.toSet()
        val nextIncomplete = habits.firstOrNull { it.id !in completedIds }

        if (nextIncomplete != null) {
            repo.toggleHabitForDate(nextIncomplete.id, today)
        }
        LedgyHabitWidget().update(context, glanceId)
    }
}

class LedgyHabitWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LedgyHabitWidget()
}

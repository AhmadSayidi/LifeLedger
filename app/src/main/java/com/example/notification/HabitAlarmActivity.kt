package com.example.notification

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.example.LifeLedgerApp
import com.example.core.util.formatTimeOnly
import com.example.core.util.todayIsoDate
import com.example.ui.theme.LifeLedgerTheme
import com.example.widget.WidgetUpdater
import kotlinx.coroutines.launch

object HabitAlarmSoundPlayer {
    private var activeRingtone: Ringtone? = null
    private var activeVibrator: Vibrator? = null

    fun start(context: Context, playSound: Boolean, vibrate: Boolean) {
        stop()
        if (playSound) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    ringtone.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone.isLooping = true
                }
                ringtone.play()
                activeRingtone = ringtone
            }
        }
        if (vibrate) {
            runCatching {
                val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                val pattern = longArrayOf(0, 700, 400, 700, 400)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib?.vibrate(VibrationEffect.createWaveform(pattern, 0))
                } else {
                    @Suppress("DEPRECATION")
                    vib?.vibrate(pattern, 0)
                }
                activeVibrator = vib
            }
        }
    }

    fun stop() {
        runCatching { activeRingtone?.stop() }
        activeRingtone = null
        runCatching { activeVibrator?.cancel() }
        activeVibrator = null
    }
}

class HabitAlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockScreenWake()

        val habitId = intent.getLongExtra(HabitAlarmScheduler.EXTRA_HABIT_ID, -1L)
        val habitName = intent.getStringExtra(HabitAlarmScheduler.EXTRA_HABIT_NAME) ?: "Kebiasaan Harian"
        val habitTime = intent.getStringExtra(HabitAlarmScheduler.EXTRA_HABIT_TIME) ?: formatTimeOnly(System.currentTimeMillis())
        val soundEnabled = intent.getBooleanExtra(HabitAlarmScheduler.EXTRA_SOUND_ENABLED, true)
        val vibrateEnabled = intent.getBooleanExtra(HabitAlarmScheduler.EXTRA_VIBRATE_ENABLED, true)

        HabitAlarmSoundPlayer.start(this, soundEnabled, vibrateEnabled)

        setContent {
            LifeLedgerTheme(darkTheme = true) {
                HabitAlarmScreen(
                    habitName = habitName,
                    alarmTime = habitTime,
                    onComplete = {
                        HabitAlarmSoundPlayer.stop()
                        HabitAlarmReceiver.cancelNotification(this, habitId)
                        lifecycleScope.launch {
                            val app = application as LifeLedgerApp
                            if (habitId > 0L) {
                                val today = todayIsoDate()
                                val existing = app.container.database.habitDao().getLogForDate(habitId, today)
                                if (existing == null || !existing.completed) {
                                    app.container.repository.toggleHabitForDate(habitId, today)
                                }
                                WidgetUpdater.refreshAllSuspend(this@HabitAlarmActivity)
                            }
                            finish()
                        }
                    },
                    onSnooze = {
                        HabitAlarmSoundPlayer.stop()
                        HabitAlarmReceiver.cancelNotification(this, habitId)
                        if (habitId > 0L) {
                            HabitAlarmScheduler.scheduleSnooze(
                                context = this,
                                habitId = habitId,
                                habitName = habitName,
                                habitTime = habitTime,
                                soundEnabled = soundEnabled,
                                vibrateEnabled = vibrateEnabled,
                                delayMinutes = 10
                            )
                        }
                        finish()
                    },
                    onDismiss = {
                        HabitAlarmSoundPlayer.stop()
                        HabitAlarmReceiver.cancelNotification(this, habitId)
                        finish()
                    }
                )
            }
        }
    }

    private fun configureLockScreenWake() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onDestroy() {
        HabitAlarmSoundPlayer.stop()
        super.onDestroy()
    }
}

@Composable
private fun HabitAlarmScreen(
    habitName: String,
    alarmTime: String,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    val pulse by rememberInfiniteTransition(label = "alarm_pulse").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF3A296B), Color(0xFF21173F), Color(0xFF130E24))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "ALARM KEBIASAAN",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFD8CBFF)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = alarmTime,
                    style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .scale(pulse)
                        .background(Color(0x33D8CBFF), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Alarm,
                        contentDescription = "Alarm berbunyi",
                        tint = Color(0xFFD8CBFF),
                        modifier = Modifier.size(58.dp)
                    )
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    text = habitName,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Waktunya menyelesaikan kebiasaanmu dan jaga streak tetap menyala!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xCCFFFFFF),
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onComplete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFC9B8FF),
                        contentColor = Color(0xFF28165A)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Selesai (Centang Habit)", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(
                    onClick = onSnooze,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Outlined.Snooze, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Tunda 10 Menit (Snooze)")
                }
                TextButton(onClick = onDismiss) {
                    Text("Tutup", color = Color(0xB3FFFFFF))
                }
            }
        }
    }
}

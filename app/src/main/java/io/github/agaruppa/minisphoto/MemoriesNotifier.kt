package io.github.agaruppa.minisphoto

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.agaruppa.minisphoto.data.LibraryPreferences
import io.github.agaruppa.minisphoto.data.MediaRepository
import io.github.agaruppa.minisphoto.data.SettingsPreferences
import io.github.agaruppa.minisphoto.ui.shouldIncludeMediaPath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar

object MemoriesNotifications {
    const val CHANNEL = "daily_memories"
    private const val ALARM_REQUEST_CODE = 4102

    fun cancel(context: Context) {
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            Intent(context, MemoriesReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (intent != null) {
            alarm.cancel(intent)
            intent.cancel()
        }
    }

    fun schedule(context: Context, enabled: Boolean = true, hour: Int = 10, minute: Int = 0) {
        if (!enabled) {
            cancel(context)
            return
        }
        val alarm = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            Intent(context, MemoriesReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        alarm.setInexactRepeating(AlarmManager.RTC_WAKEUP, next.timeInMillis, AlarmManager.INTERVAL_DAY, intent)
    }

    fun scheduleFromSettings(context: Context) {
        val settings = SettingsPreferences(context).state.value
        schedule(
            context = context,
            enabled = settings.memoriesNotificationEnabled,
            hour = settings.memoriesNotificationHour,
            minute = settings.memoriesNotificationMinute
        )
    }
}

class MemoriesReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val settings = SettingsPreferences(appContext).state.value
        if (!settings.memoriesNotificationEnabled) return

        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(appContext,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val today = LocalDate.now()
                val libraryState = LibraryPreferences(appContext).state.value
                val locked = libraryState.lockedMedia
                val snapshot = MediaRepository(appContext).loadSnapshot()
                val sourceImages = if (snapshot.isNotEmpty()) snapshot else MediaRepository(appContext).loadImages()
                val memories = sourceImages
                    .filterNot { it.id in locked }
                    .filter {
                        shouldIncludeMediaPath(
                            mediaPath = it.path,
                            mode = libraryState.folderFilterMode,
                            excludedFolders = libraryState.excludedFolders,
                            includedFolders = libraryState.includedFolders,
                        )
                    }
                    .filter {
                        val date = Instant.ofEpochMilli(it.dateTaken).atZone(ZoneId.systemDefault()).toLocalDate()
                        date.year < today.year && date.month == today.month && date.dayOfMonth == today.dayOfMonth
                    }
                if (memories.isEmpty()) return@launch
                val manager = appContext.getSystemService(NotificationManager::class.java) ?: return@launch
                manager.createNotificationChannel(NotificationChannel(MemoriesNotifications.CHANNEL,
                    appContext.getString(R.string.notification_channel_memories), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = appContext.getString(R.string.notification_channel_desc)
                })
                val title = appContext.getString(R.string.notification_channel_memories)
                val first = memories.first()
                // Do not attach a photo thumbnail to the notification when App Lock is enabled
                // so NotificationListenerService / lock screen cannot leak private photos.
                val preview = if (settings.appLockEnabled && settings.hasPin) {
                    null
                } else {
                    runCatching {
                        if (Build.VERSION.SDK_INT >= 29) {
                            appContext.contentResolver.loadThumbnail(first.uri, Size(720, 480), null)
                        } else {
                            @Suppress("DEPRECATION")
                            MediaStore.Images.Thumbnails.getThumbnail(
                                appContext.contentResolver, first.id, MediaStore.Images.Thumbnails.MINI_KIND, null
                            )
                        }
                    }.getOrNull()
                }
                val open = PendingIntent.getActivity(appContext, 4103, Intent(appContext, MainActivity::class.java)
                    .putExtra("open_memories", true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val text = if (memories.size == 1) {
                    appContext.getString(R.string.notification_memory_waiting, memories.size)
                } else {
                    appContext.getString(R.string.notification_memories_waiting, memories.size)
                }
                val notification = NotificationCompat.Builder(appContext, MemoriesNotifications.CHANNEL)
                    .setSmallIcon(R.drawable.ic_notification).setContentTitle(title)
                    .setContentText(text)
                    .setContentIntent(open).setAutoCancel(true).setOnlyAlertOnce(true)
                    .setVisibility(NotificationCompat.VISIBILITY_SECRET)
                    .apply { if (preview != null) setStyle(NotificationCompat.BigPictureStyle().bigPicture(preview).bigLargeIcon(null as android.graphics.Bitmap?)) }
                    .build()
                manager.notify(4104, notification)
            } catch (error: Throwable) {
                Log.e("MinisPhotoMemories", "notification failed", error)
            } finally { pending.finish() }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != Intent.ACTION_TIME_CHANGED &&
            action != Intent.ACTION_TIMEZONE_CHANGED
        ) return
        val appContext = context.applicationContext
        MemoriesNotifications.scheduleFromSettings(appContext)
        io.github.agaruppa.minisphoto.data.AutoBackupScheduler.scheduleFromSettings(appContext)
    }
}

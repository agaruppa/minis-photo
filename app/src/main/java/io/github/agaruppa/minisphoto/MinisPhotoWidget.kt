package io.github.agaruppa.minisphoto

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import io.github.agaruppa.minisphoto.data.LibraryPreferences
import io.github.agaruppa.minisphoto.data.SettingsPreferences
import io.github.agaruppa.minisphoto.ui.shouldIncludeMediaPath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

class MinisPhotoWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val validIds = manager.getAppWidgetIds(ComponentName(appContext, MinisPhotoWidget::class.java)).toSet()
        if (intent.action == ACTION_NEXT) {
            val pending = goAsync()
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            widgetScope.launch {
                try {
                    if (id != AppWidgetManager.INVALID_APPWIDGET_ID && id in validIds) {
                        val prefs = appContext.getSharedPreferences("minisphoto_widget", Context.MODE_PRIVATE)
                        prefs.edit().putInt("offset_$id", prefs.getInt("offset_$id", 0) + 1).apply()
                        update(appContext, manager, id)
                    }
                } catch (error: Throwable) {
                    Log.e("MinisPhotoWidget", "next failed", error)
                } finally {
                    pending.finish()
                }
            }
            return
        }
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE ||
            intent.action == AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED
        ) {
            val pending = goAsync()
            val requested = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                ?: intArrayOf(
                    intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                )
            val ids = requested.filter { it != AppWidgetManager.INVALID_APPWIDGET_ID && it in validIds }
            widgetScope.launch {
                try {
                    ids.forEach { update(appContext, manager, it) }
                } catch (error: Throwable) {
                    Log.e("MinisPhotoWidget", "update failed", error)
                } finally {
                    pending.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context.applicationContext, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        update(context.applicationContext, manager, id)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val editor = context.applicationContext
            .getSharedPreferences("minisphoto_widget", Context.MODE_PRIVATE)
            .edit()
        appWidgetIds.forEach { id -> editor.remove("offset_$id") }
        editor.apply()
    }

    private fun update(context: Context, manager: AppWidgetManager, id: Int) {
        val views = RemoteViews(context.packageName, R.layout.minisphoto_widget_memories)
        val options = manager.getAppWidgetOptions(id)
        val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 220).coerceAtLeast(110)
        val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180).coerceAtLeast(110)
        val cardRatio = (widthDp.toFloat() / heightDp).coerceIn(.72f, 2.2f)
        val shortestSide = minOf(widthDp, heightDp).toFloat()
        val buttonSize = (shortestSide * .22f).coerceIn(36f, 58f)
        val buttonMargin = (shortestSide * .065f).coerceIn(8f, 17f)

        val settings = SettingsPreferences(context).state.value
        val appLocked = settings.appLockEnabled && settings.hasPin

        val open = PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java).apply {
            putExtra("open_memories", true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.widget_flipper, open)
        val next = PendingIntent.getBroadcast(context, id, Intent(context, MinisPhotoWidget::class.java).apply {
            action = ACTION_NEXT
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.widget_next, next)
        if (Build.VERSION.SDK_INT >= 31) {
            views.setViewLayoutWidth(R.id.widget_next, buttonSize, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutHeight(R.id.widget_next, buttonSize, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutMargin(R.id.widget_next, RemoteViews.MARGIN_END, buttonMargin, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutMargin(R.id.widget_next, RemoteViews.MARGIN_BOTTOM, buttonMargin, TypedValue.COMPLEX_UNIT_DIP)
            val paddingPx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                buttonSize * .24f,
                context.resources.displayMetrics
            ).toInt()
            views.setViewPadding(R.id.widget_next, paddingPx, paddingPx, paddingPx, paddingPx)
        }

        if (appLocked) {
            views.setViewVisibility(R.id.widget_next, View.GONE)
            PHOTO_IDS.forEachIndexed { index, viewId ->
                if (index > 0) {
                    views.setViewVisibility(viewId, View.GONE)
                } else {
                    views.setViewVisibility(viewId, View.VISIBLE)
                    views.setImageViewBitmap(
                        viewId,
                        placeholderCard(context, cardRatio, context.getString(R.string.app_lock_title))
                    )
                }
            }
            manager.updateAppWidget(id, views)
            return
        }

        views.setViewVisibility(R.id.widget_next, View.VISIBLE)
        val allMemories = loadMemories(context)
        val slot = (System.currentTimeMillis() / 1_800_000L).toInt()
        val offset = context.getSharedPreferences("minisphoto_widget", Context.MODE_PRIVATE).getInt("offset_$id", 0)
        val memories = if (allMemories.isEmpty()) emptyList()
            else listOf(allMemories[Math.floorMod(slot + offset, allMemories.size)])

        PHOTO_IDS.forEachIndexed { index, viewId ->
            val memory = memories.getOrNull(index)
            if (memory == null && index > 0) {
                views.setViewVisibility(viewId, View.GONE)
            } else {
                views.setViewVisibility(viewId, View.VISIBLE)
                views.setImageViewBitmap(
                    viewId,
                    memory?.let { memoryCard(context, it, index, cardRatio) }
                        ?: placeholderCard(context, cardRatio, context.getString(R.string.empty_memories))
                )
            }
        }
        manager.updateAppWidget(id, views)
    }

    private data class Memory(
        val id: Long,
        val date: LocalDate,
        val path: String = "",
        val isRaw: Boolean = false,
    )

    private fun loadMemories(context: Context): List<Memory> {
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val libraryState = LibraryPreferences(context).state.value
        val locked = libraryState.lockedMedia
        val candidates = mutableListOf<Triple<Memory, String, String>>()
        runCatching {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.DATE_TAKEN,
                    MediaStore.Images.Media.DATE_ADDED,
                    MediaStore.Images.Media.DISPLAY_NAME,
                    MediaStore.Images.Media.MIME_TYPE,
                    MediaStore.Images.Media.DATA,
                ),
                null,
                null,
                "${MediaStore.Images.Media.DATE_TAKEN} DESC",
            )?.use { cursor ->
                while (cursor.moveToNext() && candidates.size < 60) {
                    val mediaId = cursor.getLong(0)
                    if (mediaId in locked) continue
                    val path = cursor.getString(5).orEmpty()
                    if (!shouldIncludeMediaPath(
                            path,
                            libraryState.folderFilterMode,
                            libraryState.excludedFolders,
                            libraryState.includedFolders,
                        )
                    ) continue
                    val timestamp = cursor.getLong(1).takeIf { it > 0 } ?: cursor.getLong(2) * 1_000
                    val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()
                    if (date.year < today.year && date.month == today.month && date.dayOfMonth == today.dayOfMonth) {
                        val name = cursor.getString(3).orEmpty()
                        val mime = cursor.getString(4).orEmpty()
                        val raw = io.github.agaruppa.minisphoto.data.isRawMedia(name, mime)
                        val folder = java.io.File(path).parent.orEmpty().lowercase(Locale.ROOT)
                        val stem = io.github.agaruppa.minisphoto.data.rawPairStem(name)
                        candidates.add(Triple(Memory(mediaId, date, path, raw), folder, stem))
                    }
                }
            }
        }
        val nonRawKeys = candidates.filterNot { it.first.isRaw }.mapTo(HashSet()) { it.second to it.third }
        return candidates
            .filterNot { (mem, folder, stem) -> mem.isRaw && (folder to stem) in nonRawKeys }
            .take(30)
            .map { it.first }
    }

    private fun memoryCard(context: Context, memory: Memory, index: Int, ratio: Float): Bitmap {
        val outputWidth = 512
        val outputHeight = (outputWidth / ratio).toInt().coerceIn(256, 540)
        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, memory.id)
        val source = runCatching {
            if (memory.isRaw) {
                io.github.agaruppa.minisphoto.decoder.ExifOrientationHelper.decodeWithBitmapFactoryAndExif(
                    context = context,
                    uri = uri,
                    path = memory.path,
                    maxDimPx = maxOf(outputWidth, outputHeight),
                )
            } else if (Build.VERSION.SDK_INT >= 29) {
                context.contentResolver.loadThumbnail(uri, Size(outputWidth, outputHeight), null)
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Thumbnails.getThumbnail(
                    context.contentResolver, memory.id, MediaStore.Images.Thumbnails.MINI_KIND, null
                )
            }
        }.getOrNull() ?: return placeholderCard(context, ratio, context.getString(R.string.empty_memories))

        if (source.width <= 0 || source.height <= 0) {
            source.recycle()
            return placeholderCard(context, ratio, context.getString(R.string.empty_memories))
        }

        return try {
            val output = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.RGB_565)
            val canvas = Canvas(output)
            val corner = 32f
            val inset = 6f
            val adaptiveSurface = adaptiveSurfaceColor(source)
            canvas.drawColor(adaptiveSurface)
            val photoBounds = RectF(inset, inset, outputWidth - inset, outputHeight - inset)
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(photoBounds, corner - inset, corner - inset, Path.Direction.CW) })
            val sourceRatio = source.width.toFloat() / source.height.toFloat()
            val targetRatio = outputWidth.toFloat() / outputHeight.toFloat()
            val crop = if (sourceRatio > targetRatio) {
                val width = (source.height * targetRatio).toInt().coerceIn(1, source.width)
                Rect((source.width - width) / 2, 0, (source.width + width) / 2, source.height)
            } else {
                val height = (source.width / targetRatio).toInt().coerceIn(1, source.height)
                Rect(0, (source.height - height) / 2, source.width, (source.height + height) / 2)
            }
            canvas.drawBitmap(
                source,
                crop,
                Rect(inset.toInt(), inset.toInt(), outputWidth - inset.toInt(), outputHeight - inset.toInt()),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            val gradientStart = outputHeight * .38f
            val scrim = Paint().apply {
                shader = LinearGradient(
                    0f, gradientStart, 0f, outputHeight.toFloat(),
                    intArrayOf(Color.TRANSPARENT, Color.argb(55, 0, 0, 0), Color.argb(218, 5, 4, 8)),
                    floatArrayOf(0f, .34f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, gradientStart, outputWidth.toFloat(), outputHeight.toFloat(), scrim)

            val chipLabel = "${context.getString(R.string.app_name)} · ${context.getString(R.string.section_memories)}"
                .uppercase(Locale.getDefault())
            val chipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 13f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val chipWidth = (chipTextPaint.measureText(chipLabel) + 46f).coerceAtMost(outputWidth - 36f)
            val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(166, 24, 21, 29) }
            canvas.drawRoundRect(RectF(18f, 16f, 18f + chipWidth, 48f), 16f, 16f, chipPaint)
            canvas.drawCircle(34f, 32f, 4.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(218, 184, 255) })
            canvas.drawText(chipLabel, 46f, 37f, chipTextPaint)

            val phrase = when (index % 4) {
                0 -> context.getString(R.string.memories_phrase_1)
                1 -> context.getString(R.string.memories_phrase_2)
                2 -> context.getString(R.string.memories_phrase_3)
                else -> context.getString(R.string.memories_phrase_4)
            }
            val compact = outputHeight < 330
            val titleSize = if (compact) 22f else 27f
            val titleY = outputHeight - if (compact) 34f else 48f
            canvas.drawText(phrase, 22f, titleY, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = titleSize
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                setShadowLayer(4f, 0f, 1.5f, Color.argb(120, 0, 0, 0))
            })
            if (!compact) {
                val dateFmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
                val detail = memory.date.format(dateFmt)
                canvas.drawText(
                    detail,
                    22f,
                    outputHeight - 20f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(215, 255, 255, 255)
                        textSize = 15f
                        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    }
                )
            }
            canvas.drawRoundRect(
                RectF(inset + 1f, inset + 1f, outputWidth - inset - 1f, outputHeight - inset - 1f),
                corner - inset,
                corner - inset,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(55, 255, 255, 255)
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }
            )
            canvas.restore()
            output
        } finally {
            if (!source.isRecycled) source.recycle()
        }
    }

    private fun adaptiveSurfaceColor(bitmap: Bitmap): Int {
        var red = 0L; var green = 0L; var blue = 0L; var samples = 0L
        val stepX = (bitmap.width / 18).coerceAtLeast(1)
        val stepY = (bitmap.height / 18).coerceAtLeast(1)
        for (y in 0 until bitmap.height step stepY) {
            for (x in 0 until bitmap.width step stepX) {
                val color = bitmap.getPixel(x, y)
                red += Color.red(color); green += Color.green(color); blue += Color.blue(color); samples++
            }
        }
        if (samples == 0L) return Color.rgb(34, 31, 39)
        fun tonal(value: Long) = ((value / samples) * .52f + 18f).toInt().coerceIn(18, 150)
        return Color.rgb(tonal(red), tonal(green), tonal(blue))
    }

    private fun placeholderCard(context: Context, ratio: Float, message: String): Bitmap {
        val width = 512
        val height = (width / ratio).toInt().coerceIn(256, 540)
        return Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565).also { bitmap ->
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.rgb(34, 31, 39))
            canvas.drawCircle(
                width / 2f,
                height / 2f - 24f,
                14f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(218, 184, 255) }
            )
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(234, 221, 255)
                textSize = 20f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(message, width / 2f, height / 2f + 26f, textPaint)
        }
    }

    companion object {
        private const val ACTION_NEXT = "io.github.agaruppa.minisphoto.widget.NEXT_MEMORY"
        private val PHOTO_IDS = intArrayOf(R.id.widget_photo_0)
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun refreshAll(context: Context) {
            val appContext = context.applicationContext
            widgetScope.launch {
                val manager = AppWidgetManager.getInstance(appContext)
                manager.getAppWidgetIds(ComponentName(appContext, MinisPhotoWidget::class.java)).forEach { id ->
                    runCatching { MinisPhotoWidget().update(appContext, manager, id) }
                        .onFailure { Log.e("MinisPhotoWidget", "recovery update failed", it) }
                }
            }
        }
    }
}

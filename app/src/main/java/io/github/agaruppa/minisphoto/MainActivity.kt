@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.agaruppa.minisphoto

import android.app.Activity
import android.content.Intent
import android.content.ClipData
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.agaruppa.minisphoto.data.SettingsPreferences
import io.github.agaruppa.minisphoto.data.ThemeMode
import io.github.agaruppa.minisphoto.ui.theme.MinisPaletteProvider
import io.github.agaruppa.minisphoto.ui.theme.MinisPhotoTheme
import io.github.agaruppa.minisphoto.ui.GalleryApp

class MainActivity : ComponentActivity() {
    private val currentIntentState = mutableStateOf<Intent?>(null)
    private val intentGenerationState = mutableStateOf(0L)

    override fun attachBaseContext(newBase: android.content.Context) {
        val savedLanguage = newBase.getSharedPreferences("minisphoto_settings", android.content.Context.MODE_PRIVATE)
            .getString("app_language", "")
            .orEmpty()
        super.attachBaseContext(io.github.agaruppa.minisphoto.ui.wrapContextWithLanguage(newBase, savedLanguage))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentIntentState.value = intent
        MinisPhotoWidget.refreshAll(applicationContext)
        enableEdgeToEdge()
        val settingsPreferences = SettingsPreferences(this)
        val initialSettings = settingsPreferences.state.value
        val cachedPalette = MinisPaletteProvider.palette.value
            ?.takeIf { initialSettings.accentColor == io.github.agaruppa.minisphoto.data.AccentColor.MATERIAL_YOU }
        val isDark = cachedPalette?.isDark ?: when (initialSettings.themeMode) {
            io.github.agaruppa.minisphoto.data.ThemeMode.LIGHT -> false
            io.github.agaruppa.minisphoto.data.ThemeMode.DARK -> true
            io.github.agaruppa.minisphoto.data.ThemeMode.SYSTEM -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        val bgColor = when {
            cachedPalette != null -> cachedPalette.background.toArgb()
            isDark && initialSettings.amoledBlack -> android.graphics.Color.BLACK
            isDark -> 0xFF141218.toInt()
            else -> 0xFFFFF8FF.toInt()
        }
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(bgColor))
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val localeManager = getSystemService(android.app.LocaleManager::class.java)
            val systemAppLocales = localeManager?.applicationLocales
            if (systemAppLocales != null && !systemAppLocales.isEmpty) {
                val activeTag = systemAppLocales[0]?.toLanguageTag().orEmpty()
                if (activeTag.isNotEmpty() && activeTag != initialSettings.language) {
                    val normalizedTag = if (activeTag.startsWith("zh", ignoreCase = true)) "zh" else activeTag.substringBefore("-")
                    val matched = io.github.agaruppa.minisphoto.data.SUPPORTED_LANGUAGES.firstOrNull {
                        it.code.equals(activeTag, ignoreCase = true) || it.code.equals(normalizedTag, ignoreCase = true)
                    }
                    if (matched != null) {
                        settingsPreferences.setLanguage(matched.code)
                    }
                }
            } else if (initialSettings.language.isNotEmpty()) {
                io.github.agaruppa.minisphoto.ui.setAppLanguage(this, initialSettings.language, recreateIfNeeded = false)
            }
        }
        setContent {
            val activeIntent = currentIntentState.value ?: intent
            val isLaunchedFromHistory = (activeIntent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
            val pickerMode = !isLaunchedFromHistory &&
                (activeIntent.action == Intent.ACTION_PICK || activeIntent.action == Intent.ACTION_GET_CONTENT)
            val isCameraReviewAction = !isLaunchedFromHistory && (
                activeIntent.action == "com.android.camera.action.REVIEW" ||
                    activeIntent.action == "android.provider.action.REVIEW"
                )
            val isViewAction = !isLaunchedFromHistory && (
                activeIntent.action == Intent.ACTION_VIEW ||
                    activeIntent.action == Intent.ACTION_EDIT ||
                    isCameraReviewAction
                )
            val requestedType = activeIntent.type
            val extraStreamUri = if (isViewAction) {
                runCatching {
                    if (android.os.Build.VERSION.SDK_INT >= 33) {
                        activeIntent.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        activeIntent.getParcelableExtra(Intent.EXTRA_STREAM) as? android.net.Uri
                    }
                }.getOrNull()
            } else null
            val rawViewUri = if (isViewAction) {
                activeIntent.data
                    ?: activeIntent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                    ?: extraStreamUri
            } else null
            val isMediaStoreCollectionUri = rawViewUri != null &&
                rawViewUri.authority == MediaStore.AUTHORITY &&
                rawViewUri.lastPathSegment?.toLongOrNull() == null
            val hasSpecificItemUri = rawViewUri != null && !isMediaStoreCollectionUri
            val isCollectionDirIntent = isViewAction && !hasSpecificItemUri && (
                requestedType?.startsWith("vnd.android.cursor.dir/") == true ||
                isMediaStoreCollectionUri
            )
            val viewUri = rawViewUri.takeIf { isViewAction && hasSpecificItemUri }
            val isEditAction = !isLaunchedFromHistory && activeIntent.action == Intent.ACTION_EDIT
            val shouldOpenLatest = (isCameraReviewAction && viewUri == null) || isCollectionDirIntent
            val openMemories = !isLaunchedFromHistory &&
                runCatching { activeIntent.getBooleanExtra("open_memories", false) }.getOrDefault(false)
            val intentGeneration = intentGenerationState.value

            val settings by settingsPreferences.state.collectAsStateWithLifecycle()
            val minisPalette by MinisPaletteProvider.palette.collectAsStateWithLifecycle()
            MinisPhotoTheme(
                themeMode = settings.themeMode,
                amoledBlack = settings.amoledBlack,
                accentColor = settings.accentColor,
                palette = minisPalette,
            ) {
                GalleryApp(
                    settings = settings,
                    settingsPreferences = settingsPreferences,
                    requestedType = requestedType.takeIf { pickerMode },
                    initialViewUri = viewUri,
                    initialEditMode = isEditAction,
                    initialMemories = openMemories,
                    initialOpenLatest = shouldOpenLatest,
                    initialIntentGeneration = intentGeneration,
                    onPick = if (pickerMode) {{ media ->
                        val pickUri = if (media.uri.scheme == "file") {
                            io.github.agaruppa.minisphoto.ui.getShareUri(this@MainActivity, media)
                        } else {
                            media.uri
                        }
                        val result = Intent().apply {
                            data = pickUri
                            clipData = ClipData.newUri(contentResolver, media.name, pickUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        setResult(Activity.RESULT_OK, result)
                        finish()
                    }} else null,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        MinisPaletteProvider.ensureObservedAndRefresh(applicationContext)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        currentIntentState.value = intent
        intentGenerationState.value += 1
    }
}

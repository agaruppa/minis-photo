package io.github.agaruppa.minisphoto.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.ViewDay
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.agaruppa.minisphoto.BuildConfig
import io.github.agaruppa.minisphoto.R
import io.github.agaruppa.minisphoto.data.ALL_SELECTION_PILL_ACTIONS
import io.github.agaruppa.minisphoto.data.ALL_VIEWER_BOTTOM_ACTIONS
import io.github.agaruppa.minisphoto.data.AccentColor
import io.github.agaruppa.minisphoto.data.AutoBackupManager
import io.github.agaruppa.minisphoto.data.CornerStyle
import io.github.agaruppa.minisphoto.data.DeleteMode
import io.github.agaruppa.minisphoto.data.FolderFilterMode
import io.github.agaruppa.minisphoto.data.GridSpacing
import io.github.agaruppa.minisphoto.data.NavBarStyle
import io.github.agaruppa.minisphoto.data.NavLabelMode
import io.github.agaruppa.minisphoto.data.PhotoGridLayout
import io.github.agaruppa.minisphoto.data.PreferredEditor
import io.github.agaruppa.minisphoto.data.SUPPORTED_LANGUAGES
import io.github.agaruppa.minisphoto.data.SecureSharingMode
import io.github.agaruppa.minisphoto.data.SettingsPreferences
import io.github.agaruppa.minisphoto.data.SettingsState
import io.github.agaruppa.minisphoto.data.StartupTab
import io.github.agaruppa.minisphoto.data.StorageAccess
import io.github.agaruppa.minisphoto.data.ThemeMode
import io.github.agaruppa.minisphoto.data.TimelineDateFormat
import io.github.agaruppa.minisphoto.data.TimelineDateSource
import io.github.agaruppa.minisphoto.data.getSystemDefaultLocale
import io.github.agaruppa.minisphoto.ui.theme.MinisFilterChip
import io.github.agaruppa.minisphoto.ui.theme.MinisPaletteProvider
import kotlin.math.roundToInt

private enum class SettingsCategory {
    APPEARANCE,
    LAYOUT,
    TIMELINE_BADGES,
    VIEWER,
    NAVIGATION_BEHAVIOR,
    PRIVACY_SECURITY,
    MEMORIES,
    STORAGE,
}

private enum class SettingsPickerSheet {
    THEME_MODE,
    GRID_LAYOUT,
    CORNER_STYLE,
    GRID_SPACING,
    TIMELINE_DATE_SOURCE,
    DOUBLE_TAP_ZOOM,
    NAV_BAR_STYLE,
    NAV_LABEL_MODE,
    STARTUP_TAB,
    PREFERRED_EDITOR,
    DELETE_MODE,
    SECURE_SHARING,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    padding: PaddingValues = PaddingValues(0.dp),
    settings: SettingsState,
    preferences: SettingsPreferences,
    excludedFolders: Set<String> = emptySet(),
    includedFolders: Set<String> = emptySet(),
    folderFilterMode: FolderFilterMode = FolderFilterMode.BLACKLIST,
    availableAlbums: List<MediaAlbum> = emptyList(),
    onRemoveExcludedFolder: (String) -> Unit = {},
    onAddExcludedFolder: (String) -> Unit = {},
    onSetFolderFilterMode: (FolderFilterMode) -> Unit = {},
    onAddIncludedFolder: (String) -> Unit = {},
    onRemoveIncludedFolder: (String) -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onRescanMedia: () -> Unit = {},
    onToggleShowHiddenItems: (Boolean) -> Unit = { preferences.setShowHiddenItems(it) },
    backupActions: BackupSettingsActions = BackupSettingsActions(),
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val minisPalette by MinisPaletteProvider.palette.collectAsState()
    val minisThemeActive = settings.accentColor == AccentColor.MATERIAL_YOU && minisPalette != null

    val backupController = rememberBackupSettingsController(
        settings = settings,
        preferences = preferences,
        actions = backupActions,
    )

    var showResetDialog by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showDisablePinDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showDateFormatDialog by remember { mutableStateOf(false) }
    var showViewerHeaderDialog by remember { mutableStateOf(false) }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var showExcludedFoldersDialog by remember { mutableStateOf(false) }
    var showSelectionPillCustomizer by remember { mutableStateOf(false) }
    var showViewerBarCustomizer by remember { mutableStateOf(false) }
    var activePicker by remember { mutableStateOf<SettingsPickerSheet?>(null) }

    var activeCategory by rememberSaveable { mutableStateOf<SettingsCategory?>(null) }
    var isSearching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }

    var hasStorageAccess by remember(context) { mutableStateOf(StorageAccess.hasWriteAccess(context)) }
    var hasAllFiles by remember(context) {
        mutableStateOf(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager())
    }
    var hasManageMedia by remember(context) { mutableStateOf(StorageAccess.canManageMedia(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasStorageAccess = StorageAccess.hasWriteAccess(context)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    hasAllFiles = Environment.isExternalStorageManager()
                }
                hasManageMedia = StorageAccess.canManageMedia(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(isSearching) {
        if (isSearching) searchFocusRequester.requestFocus()
    }

    BackHandler(enabled = isSearching) {
        isSearching = false
        searchQuery = ""
    }
    BackHandler(enabled = !isSearching && activeCategory != null) {
        activeCategory = null
    }

    val searchTokens = remember(searchQuery) {
        searchQuery.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    }
    fun matches(vararg texts: String): Boolean {
        if (searchTokens.isEmpty()) return true
        return searchTokens.all { token -> texts.any { it.contains(token, ignoreCase = true) } }
    }

    fun clearCache() {
        ThumbnailCache.clear()
        runCatching {
            context.cacheDir.deleteRecursively()
            context.externalCacheDir?.deleteRecursively()
        }
        Toast.makeText(context, context.getString(R.string.toast_cache_cleared), Toast.LENGTH_SHORT).show()
    }

    val currentLang = remember(settings.language) {
        SUPPORTED_LANGUAGES.firstOrNull { it.code == settings.language } ?: SUPPORTED_LANGUAGES.first()
    }

    val languageSectionTitle = stringResource(R.string.settings_section_language)
    val languageTitle = stringResource(R.string.settings_language_title)
    val languageSysDefault = stringResource(R.string.settings_language_system_default)
    val langLabel = if (currentLang.code.isEmpty()) {
        val sysLocale = getSystemDefaultLocale(context)
        "${currentLang.flag} $languageSysDefault (${sysLocale.getDisplayLanguage(sysLocale).replaceFirstChar { it.uppercase() }})"
    } else {
        "${currentLang.flag} ${currentLang.nativeName}"
    }
    val showLanguageSection = matches(languageSectionTitle) || matches(languageTitle, langLabel)

    val appearanceSectionTitle = stringResource(R.string.settings_section_appearance)
    val appearanceSectionMatch = matches(appearanceSectionTitle)
    val themeModeTitle = stringResource(R.string.settings_theme_mode)
    val themeSystemStr = stringResource(R.string.settings_theme_system)
    val themeLightStr = stringResource(R.string.settings_theme_light)
    val themeDarkStr = stringResource(R.string.settings_theme_dark)
    val showThemeMode = appearanceSectionMatch || matches(themeModeTitle, themeSystemStr, themeLightStr, themeDarkStr)
    val amoledTitle = stringResource(R.string.settings_amoled_black_title)
    val amoledDesc = stringResource(R.string.settings_amoled_black_desc)
    val showAmoled = appearanceSectionMatch || matches(amoledTitle, amoledDesc)
    val materialYouTitle = stringResource(R.string.settings_material_you_title)
    val materialYouDesc = stringResource(R.string.settings_material_you_desc)
    val showMaterialYou = appearanceSectionMatch || matches(materialYouTitle, materialYouDesc)
    val customAccentsTitle = stringResource(R.string.settings_custom_accents)
    val showCustomAccents = appearanceSectionMatch || matches(customAccentsTitle)

    val layoutSectionTitle = stringResource(R.string.settings_section_layout)
    val layoutSectionMatch = matches(layoutSectionTitle)
    val gridLayoutTitle = stringResource(R.string.settings_grid_layout_title)
    val gridLayoutMosaic = stringResource(R.string.settings_grid_layout_mosaic)
    val gridLayoutSquare = stringResource(R.string.settings_grid_layout_square)
    val showGridLayout = layoutSectionMatch || matches(gridLayoutTitle, gridLayoutMosaic, gridLayoutSquare)
    val animateGifsTitle = stringResource(R.string.settings_animate_gif_thumbs_title)
    val animateGifsDesc = stringResource(R.string.settings_animate_gif_thumbs_desc)
    val showAnimateGifs = layoutSectionMatch || matches(animateGifsTitle, animateGifsDesc)
    val groupRawJpegTitle = stringResource(R.string.settings_group_raw_jpeg_title)
    val groupRawJpegDesc = stringResource(R.string.settings_group_raw_jpeg_desc)
    val showGroupRawJpeg = layoutSectionMatch || matches(groupRawJpegTitle, groupRawJpegDesc, "raw", "dng", "jpeg")
    val showFastScrollbarSetting = layoutSectionMatch || matches(
        stringResource(R.string.settings_fast_scrollbar_title),
        stringResource(R.string.settings_fast_scrollbar_desc),
        "scroll", "bar", "scrubber",
    )
    val cornerStyleTitle = stringResource(R.string.settings_corner_style)
    val cornerSharp = stringResource(R.string.settings_corner_sharp)
    val cornerSubtle = stringResource(R.string.settings_corner_subtle)
    val cornerRounded = stringResource(R.string.settings_corner_rounded)
    val cornerPill = stringResource(R.string.settings_corner_pill)
    val showCornerStyle = layoutSectionMatch || matches(cornerStyleTitle, cornerSharp, cornerSubtle, cornerRounded, cornerPill)
    val gridSpacingTitle = stringResource(R.string.settings_grid_spacing)
    val spacingCompact = stringResource(R.string.settings_spacing_compact)
    val spacingStandard = stringResource(R.string.settings_spacing_standard)
    val spacingRelaxed = stringResource(R.string.settings_spacing_relaxed)
    val showGridSpacing = layoutSectionMatch || matches(gridSpacingTitle, spacingCompact, spacingStandard, spacingRelaxed)
    val photosTileTitle = stringResource(R.string.settings_photos_tile_size)
    val showPhotosTileSize = settings.photoGridLayout == PhotoGridLayout.GRID &&
        (layoutSectionMatch || matches(photosTileTitle))
    val albumsTileTitle = stringResource(R.string.settings_albums_tile_size)
    val showAlbumsTileSize = layoutSectionMatch || matches(albumsTileTitle)

    val badgesSectionTitle = stringResource(R.string.settings_section_badges)
    val badgesSectionMatch = matches(badgesSectionTitle)
    val timelineTitle = stringResource(R.string.settings_show_timeline_title)
    val timelineDesc = stringResource(R.string.settings_show_timeline_desc)
    val timelineDateSourceTitle = stringResource(R.string.settings_timeline_date_source_title)
    val showTimelineDateSource = badgesSectionMatch || matches(
        timelineDateSourceTitle,
        stringResource(R.string.settings_timeline_date_source_taken),
        stringResource(R.string.settings_timeline_date_source_modified),
        stringResource(R.string.settings_timeline_date_source_added),
        "sort", "exposure", "exif",
    )
    val dateFormatTitle = stringResource(R.string.settings_date_format_title)
    val relativeDatesTitle = stringResource(R.string.settings_relative_dates_title)
    val relativeDatesDesc = stringResource(R.string.settings_relative_dates_desc)
    val dayOfWeekTitle = stringResource(R.string.settings_show_day_of_week_title)
    val dayOfWeekDesc = stringResource(R.string.settings_show_day_of_week_desc)
    val abbrevDayTitle = stringResource(R.string.settings_abbreviate_day_title)
    val abbrevDayDesc = stringResource(R.string.settings_abbreviate_day_desc)
    val smartYearTitle = stringResource(R.string.settings_smart_year_title)
    val smartYearDesc = stringResource(R.string.settings_smart_year_desc)
    val showTimeline = badgesSectionMatch || matches(
        timelineTitle, timelineDesc, dateFormatTitle, relativeDatesTitle, relativeDatesDesc,
        dayOfWeekTitle, dayOfWeekDesc, abbrevDayTitle, abbrevDayDesc, smartYearTitle, smartYearDesc,
    )
    val badgeDurationTitle = stringResource(R.string.settings_badge_duration_title)
    val badgeDurationDesc = stringResource(R.string.settings_badge_duration_desc)
    val showBadgeDuration = badgesSectionMatch || matches(badgeDurationTitle, badgeDurationDesc)
    val badgeFormatsTitle = stringResource(R.string.settings_badge_formats_title)
    val badgeFormatsDesc = stringResource(R.string.settings_badge_formats_desc)
    val showBadgeFormats = badgesSectionMatch || matches(badgeFormatsTitle, badgeFormatsDesc)
    val albumCountTitle = stringResource(R.string.settings_album_count_title)
    val albumCountDesc = stringResource(R.string.settings_album_count_desc)
    val showAlbumCount = badgesSectionMatch || matches(albumCountTitle, albumCountDesc)
    val albumLabelsTitle = stringResource(R.string.settings_album_labels_title)
    val albumLabelsDesc = stringResource(R.string.settings_album_labels_desc)
    val showAlbumLabels = badgesSectionMatch || matches(albumLabelsTitle, albumLabelsDesc)
    val showFileNamesSetting = badgesSectionMatch || matches(
        stringResource(R.string.settings_file_names_title),
        stringResource(R.string.settings_file_names_desc),
        "filename", "title",
    )

    val viewerSectionTitle = stringResource(R.string.settings_section_viewer)
    val viewerSectionMatch = matches(viewerSectionTitle)
    val viewerHeaderTitle = stringResource(R.string.settings_viewer_header_title)
    val viewerHeaderStyleLabel = stringResource(settings.viewerHeaderStyle.getDisplayNameRes())
    val showViewerHeader = viewerSectionMatch || matches(viewerHeaderTitle, viewerHeaderStyleLabel)
    val showViewerBottomBarSetting = viewerSectionMatch || matches(
        stringResource(R.string.settings_viewer_bottom_bar_title),
        stringResource(R.string.settings_viewer_bottom_bar_desc),
    )
    val autoplayTitle = stringResource(R.string.settings_autoplay_video_title)
    val autoplayDesc = stringResource(R.string.settings_autoplay_video_desc)
    val showAutoplay = viewerSectionMatch || matches(autoplayTitle, autoplayDesc)
    val loopTitle = stringResource(R.string.settings_loop_video_title)
    val loopDesc = stringResource(R.string.settings_loop_video_desc)
    val showLoop = viewerSectionMatch || matches(loopTitle, loopDesc)
    val videoDoubleTapTitle = stringResource(R.string.settings_video_double_tap_zoom_title)
    val videoDoubleTapDesc = stringResource(R.string.settings_video_double_tap_zoom_desc)
    val showVideoDoubleTap = viewerSectionMatch || matches(videoDoubleTapTitle, videoDoubleTapDesc)
    val videoGesturesTitle = stringResource(R.string.settings_video_gesture_controls_title)
    val videoGesturesDesc = stringResource(R.string.settings_video_gesture_controls_desc)
    val showVideoGestures = viewerSectionMatch || matches(videoGesturesTitle, videoGesturesDesc)
    val userCommentsTitle = stringResource(R.string.settings_show_user_comments_title)
    val userCommentsDesc = stringResource(R.string.settings_show_user_comments_desc)
    val showUserComments = viewerSectionMatch || matches(userCommentsTitle, userCommentsDesc)
    val filmstripTitle = stringResource(R.string.settings_show_filmstrip_title)
    val filmstripDesc = stringResource(R.string.settings_show_filmstrip_desc)
    val showFilmstrip = viewerSectionMatch || matches(filmstripTitle, filmstripDesc)
    val pinchRotateTitle = stringResource(R.string.settings_pinch_to_rotate_title)
    val pinchRotateDesc = stringResource(R.string.settings_pinch_to_rotate_desc)
    val showPinchRotate = viewerSectionMatch || matches(pinchRotateTitle, pinchRotateDesc)
    val imageRotateBtnTitle = stringResource(R.string.settings_image_rotate_button_title)
    val imageRotateBtnDesc = stringResource(R.string.settings_image_rotate_button_desc)
    val showImageRotateBtn = viewerSectionMatch || matches(imageRotateBtnTitle, imageRotateBtnDesc)
    val multiStageZoomTitle = stringResource(R.string.settings_multi_stage_zoom_title)
    val multiStageZoomDesc = stringResource(R.string.settings_multi_stage_zoom_desc)
    val zoomScaleTitle = stringResource(R.string.settings_zoom_scale_title)
    val showMultiStageZoom = viewerSectionMatch || matches(multiStageZoomTitle, multiStageZoomDesc, zoomScaleTitle)

    val memoriesSectionTitle = stringResource(R.string.settings_section_memories)
    val memoriesSectionMatch = matches(memoriesSectionTitle)
    val memoriesNotifTitle = stringResource(R.string.setting_memories_notifications)
    val memoriesNotifDesc = stringResource(R.string.setting_memories_notifications_desc)
    val memoriesTimeTitle = stringResource(R.string.setting_memories_time)
    val memoriesTimeDesc = stringResource(R.string.setting_memories_time_desc)
    val showMemories = memoriesSectionMatch || matches(memoriesNotifTitle, memoriesNotifDesc, memoriesTimeTitle, memoriesTimeDesc)

    val behaviorSectionTitle = stringResource(R.string.settings_section_nav_behavior)
    val privacySectionTitle = stringResource(R.string.settings_section_privacy_security)
    val legacyBehaviorSectionTitle = stringResource(R.string.settings_section_behavior)
    val behaviorSectionMatch = matches(behaviorSectionTitle, legacyBehaviorSectionTitle)
    val privacySectionMatch = matches(privacySectionTitle, legacyBehaviorSectionTitle)
    val navTabsTitle = stringResource(R.string.settings_navigation_tabs_title)
    val navTabsDesc = stringResource(R.string.settings_navigation_tabs_desc)
    val tabMediaStr = stringResource(R.string.tab_media)
    val tabAlbumsStr = stringResource(R.string.tab_albums)
    val tabFavoritesStr = stringResource(R.string.tab_favorites)
    val tabLibraryStr = stringResource(R.string.tab_library)
    val tabVaultStr = stringResource(R.string.tab_vault)
    val showNavTabs = behaviorSectionMatch || matches(navTabsTitle, navTabsDesc, tabMediaStr, tabAlbumsStr, tabFavoritesStr, tabLibraryStr, tabVaultStr)
    val tiltNavIconsTitle = stringResource(R.string.settings_tilt_nav_icons_title)
    val tiltNavIconsDesc = stringResource(R.string.settings_tilt_nav_icons_desc)
    val showTiltNavIcons = behaviorSectionMatch || matches(tiltNavIconsTitle, tiltNavIconsDesc)
    val navBarStyleTitle = stringResource(R.string.settings_nav_bar_style_title)
    val navBarDockedStr = stringResource(R.string.settings_nav_bar_docked)
    val navBarFloatingStr = stringResource(R.string.settings_nav_bar_floating)
    val showNavBarStyle = behaviorSectionMatch || matches(navBarStyleTitle, navBarDockedStr, navBarFloatingStr)
    val navLabelModeTitle = stringResource(R.string.settings_nav_label_mode_title)
    val navLabelAlwaysStr = stringResource(R.string.settings_nav_label_always)
    val navLabelSelectedStr = stringResource(R.string.settings_nav_label_selected)
    val navLabelHiddenStr = stringResource(R.string.settings_nav_label_hidden)
    val showNavLabelMode = behaviorSectionMatch || matches(navLabelModeTitle, navLabelAlwaysStr, navLabelSelectedStr, navLabelHiddenStr)
    val floatingSelectionTitle = stringResource(R.string.settings_floating_selection_toolbar_title)
    val floatingSelectionDesc = stringResource(R.string.settings_floating_selection_toolbar_desc)
    val selectionPillTitle = stringResource(R.string.settings_selection_pill_title)
    val selectionPillDesc = stringResource(R.string.settings_selection_pill_desc)
    val showSelectionPillSetting = behaviorSectionMatch || matches(floatingSelectionTitle, floatingSelectionDesc, selectionPillTitle, selectionPillDesc)
    val albumTopTitle = stringResource(R.string.settings_album_top_section_title)
    val albumFiltersTitle = stringResource(R.string.settings_album_filters_title)
    val albumFiltersDesc = stringResource(R.string.settings_album_filters_desc)
    val showAlbumFilters = behaviorSectionMatch || matches(albumTopTitle, albumFiltersTitle, albumFiltersDesc)
    val globalAlbumSearchTitle = stringResource(R.string.settings_global_album_search_title)
    val globalAlbumSearchDesc = stringResource(R.string.settings_global_album_search_desc)
    val showGlobalAlbumSearch = behaviorSectionMatch || matches(globalAlbumSearchTitle, globalAlbumSearchDesc)
    val showHiddenItemsTitle = stringResource(R.string.settings_show_hidden_items_title)
    val showHiddenItemsDesc = stringResource(R.string.settings_show_hidden_items_desc)
    val showHiddenItemsToggle = behaviorSectionMatch || matches(showHiddenItemsTitle, showHiddenItemsDesc)
    val startupTabTitle = stringResource(R.string.settings_startup_tab)
    val showStartupTab = behaviorSectionMatch || matches(startupTabTitle, tabMediaStr, tabAlbumsStr, tabFavoritesStr, tabLibraryStr, tabVaultStr)

    val privacyMatches = rememberPrivacySearchMatches(
        settings = settings,
        privacySectionMatch = privacySectionMatch,
        matches = { texts -> matches(*texts) },
    )

    val prefEditorTitle = stringResource(R.string.settings_preferred_editor_title)
    val prefEditorDesc = stringResource(R.string.settings_preferred_editor_desc)
    val editorAsk = stringResource(R.string.settings_editor_always_ask)
    val editorBuiltin = stringResource(R.string.settings_editor_builtin)
    val editorExternal = stringResource(R.string.settings_editor_external)
    val editorResetLabel = stringResource(R.string.settings_editor_reset)
    val savedExternalEditorName = remember(settings.preferredEditorComponent) {
        resolveEditorLabel(context, settings.preferredEditorComponent)
    }
    val savedVideoEditorName = remember(settings.preferredVideoEditorComponent) {
        resolveEditorLabel(context, settings.preferredVideoEditorComponent)
    }
    val showPreferredEditor = behaviorSectionMatch || matches(
        prefEditorTitle, prefEditorDesc, editorAsk, editorBuiltin, editorExternal,
        editorResetLabel, savedExternalEditorName.orEmpty(), savedVideoEditorName.orEmpty(), "video",
    )
    val overwriteTitle = stringResource(R.string.settings_editor_overwrite_title)
    val overwriteDesc = stringResource(R.string.settings_editor_overwrite_desc)
    val showOverwrite = behaviorSectionMatch || matches(overwriteTitle, overwriteDesc)

    val storageSectionTitle = stringResource(R.string.settings_section_storage)
    val storageSectionMatch = matches(storageSectionTitle)
    val showBackupRestore = storageSectionMatch || matches(
        stringResource(R.string.settings_backup_title),
        stringResource(R.string.settings_backup_desc),
        stringResource(R.string.settings_backup_export),
        stringResource(R.string.settings_backup_import),
        stringResource(R.string.settings_auto_backup_title),
        stringResource(R.string.settings_auto_backup_desc),
    )
    val showVaultBackup = storageSectionMatch || matches(
        stringResource(R.string.settings_vault_backup_title),
        stringResource(R.string.settings_vault_backup_desc),
        stringResource(R.string.settings_vault_backup_export),
        stringResource(R.string.settings_vault_backup_import),
    )
    val rescanMediaLabel = stringResource(R.string.settings_rescan_media)
    val excludedFoldersLabel = stringResource(R.string.folder_filter_title)
    val clearCacheLabel = stringResource(R.string.settings_clear_cache)
    val resetAllLabel = stringResource(R.string.settings_reset_all)
    val showRescanMedia = storageSectionMatch || matches(rescanMediaLabel)
    val showExcludedFoldersBtn = storageSectionMatch || matches(
        excludedFoldersLabel,
        stringResource(R.string.excluded_folders_title),
        stringResource(R.string.folder_filter_mode_whitelist),
        stringResource(R.string.folder_filter_mode_blacklist),
    )
    val showClearCache = storageSectionMatch || matches(clearCacheLabel)
    val showResetAll = storageSectionMatch || matches(resetAllLabel)

    val aboutTitle = stringResource(R.string.library_about_title)
    val aboutSubtitle = stringResource(R.string.library_about_subtitle)
    val showAboutSection = matches(aboutTitle, aboutSubtitle)

    val hasAnyAppearance = showThemeMode || showAmoled || showMaterialYou || showCustomAccents
    val hasAnyLayout = showGridLayout || showAnimateGifs || showGroupRawJpeg || showFastScrollbarSetting ||
        showCornerStyle || showGridSpacing || showPhotosTileSize || showAlbumsTileSize
    val hasAnyBadges = showTimeline || showTimelineDateSource || showBadgeDuration || showBadgeFormats ||
        showAlbumCount || showAlbumLabels || showFileNamesSetting
    val hasAnyViewer = showViewerHeader || showViewerBottomBarSetting || showAutoplay || showLoop ||
        showVideoDoubleTap || showVideoGestures || showUserComments || showFilmstrip || showPinchRotate ||
        showImageRotateBtn || showMultiStageZoom
    val hasAnyNavBehavior = showNavTabs || showTiltNavIcons || showNavBarStyle || showNavLabelMode ||
        showSelectionPillSetting || showAlbumFilters || showGlobalAlbumSearch || showHiddenItemsToggle ||
        showStartupTab || showPreferredEditor || showOverwrite
    val hasAnyPrivacySecurity = privacyMatches.hasAny
    val hasAnyStorage = showBackupRestore || showVaultBackup || showRescanMedia || showExcludedFoldersBtn ||
        showClearCache || showResetAll
    val hasAnyMatches = showLanguageSection || hasAnyAppearance || hasAnyLayout || hasAnyBadges ||
        hasAnyViewer || showMemories || hasAnyNavBehavior || hasAnyPrivacySecurity || hasAnyStorage || showAboutSection

    val autoBackupExpired = remember(settings.autoBackupTreeUri, settings.lastAutoBackupTimestamp, settings.lastAutoBackupError) {
        settings.autoBackupTreeUri.isNotBlank() &&
            !AutoBackupManager.hasPersistedTreePermission(context, settings.autoBackupTreeUri)
    }

    val headerTitle = stringResource(
        when (activeCategory) {
            SettingsCategory.APPEARANCE -> R.string.settings_section_appearance
            SettingsCategory.LAYOUT -> R.string.settings_section_layout
            SettingsCategory.TIMELINE_BADGES -> R.string.settings_section_badges
            SettingsCategory.VIEWER -> R.string.settings_section_viewer
            SettingsCategory.NAVIGATION_BEHAVIOR -> R.string.settings_section_nav_behavior
            SettingsCategory.PRIVACY_SECURITY -> R.string.settings_section_privacy_security
            SettingsCategory.MEMORIES -> R.string.settings_section_memories
            SettingsCategory.STORAGE -> R.string.settings_section_storage
            null -> R.string.section_settings
        }
    )

    val showAllForSearch = searchTokens.isNotEmpty()
    val currentViewKey = if (showAllForSearch) "search" else activeCategory?.name ?: "hub"

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            SettingsTopBar(
                title = headerTitle,
                onBack = {
                    if (isSearching) {
                        isSearching = false
                        searchQuery = ""
                    } else if (activeCategory != null) {
                        activeCategory = null
                    } else {
                        onBack()
                    }
                },
                titleContent = if (isSearching) {
                    {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester),
                            textStyle = MaterialTheme.typography.bodyMedium,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.search_settings_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Clear, stringResource(R.string.clear_search))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }
                } else null,
                trailing = if (!isSearching) {
                    {
                        IconButton(onClick = { isSearching = true }) {
                            Icon(
                                Icons.Outlined.Search,
                                contentDescription = stringResource(R.string.action_search),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                } else null,
            )

            AnimatedContent(
                targetState = currentViewKey,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    when {
                        targetState == "search" || initialState == "search" -> {
                            fadeIn(tween(160)) togetherWith fadeOut(tween(120))
                        }
                        targetState == "hub" -> {
                            (fadeIn(tween(200)) + slideInHorizontally(tween(200)) { -it / 4 }) togetherWith
                                (fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { it / 4 })
                        }
                        else -> {
                            (fadeIn(tween(200)) + slideInHorizontally(tween(200)) { it / 4 }) togetherWith
                                (fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { -it / 4 })
                        }
                    }
                },
                label = "settings_navigation",
            ) { viewKey ->
                if (viewKey == "hub") {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    ) {
                        item(key = "hub_rows") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                SettingsCategoryRow(
                                    icon = Icons.Outlined.Palette,
                                    title = appearanceSectionTitle,
                                    subtitle = stringResource(R.string.settings_hub_appearance_desc),
                                    onClick = { activeCategory = SettingsCategory.APPEARANCE },
                                )
                                SettingsCategoryRow(
                                    icon = Icons.Outlined.GridView,
                                    title = layoutSectionTitle,
                                    subtitle = stringResource(R.string.settings_hub_layout_desc),
                                    onClick = { activeCategory = SettingsCategory.LAYOUT },
                                )
                                SettingsCategoryRow(
                                    icon = Icons.Outlined.ViewDay,
                                    title = badgesSectionTitle,
                                    subtitle = stringResource(R.string.settings_hub_badges_desc),
                                    onClick = { activeCategory = SettingsCategory.TIMELINE_BADGES },
                                )
                                SettingsCategoryRow(
                                    icon = Icons.Outlined.PlayCircle,
                                    title = viewerSectionTitle,
                                    subtitle = stringResource(R.string.settings_hub_viewer_desc),
                                    onClick = { activeCategory = SettingsCategory.VIEWER },
                                )
                                SettingsCategoryRow(
                                    icon = Icons.Outlined.Dashboard,
                                    title = behaviorSectionTitle,
                                    subtitle = stringResource(R.string.settings_hub_nav_behavior_desc),
                                    onClick = { activeCategory = SettingsCategory.NAVIGATION_BEHAVIOR },
                                )
                                SettingsCategoryRow(
                                    icon = Icons.Outlined.Security,
                                    title = privacySectionTitle,
                                    subtitle = stringResource(R.string.settings_hub_privacy_desc),
                                    showBadge = Build.VERSION.SDK_INT <= 29 && !hasStorageAccess,
                                    onClick = { activeCategory = SettingsCategory.PRIVACY_SECURITY },
                                )
                                SettingsCategoryRow(
                                    icon = Icons.Outlined.Notifications,
                                    title = memoriesSectionTitle,
                                    subtitle = stringResource(R.string.settings_hub_memories_desc),
                                    onClick = { activeCategory = SettingsCategory.MEMORIES },
                                )
                                SettingsCategoryRow(
                                    icon = Icons.Outlined.CleaningServices,
                                    title = storageSectionTitle,
                                    subtitle = stringResource(R.string.settings_hub_storage_desc),
                                    showBadge = autoBackupExpired,
                                    onClick = { activeCategory = SettingsCategory.STORAGE },
                                )
                                SettingsCategoryRow(
                                    icon = Icons.Outlined.Language,
                                    title = languageTitle,
                                    subtitle = langLabel,
                                    accentSubtitle = true,
                                    onClick = { showLanguageDialog = true },
                                )
                                SettingsCategoryRow(
                                    icon = Icons.Outlined.Info,
                                    title = aboutTitle,
                                    subtitle = aboutSubtitle,
                                    onClick = onOpenAbout,
                                )
                            }
                        }
                        item(key = "hub_footer") {
                            SettingsFooter(
                                versionName = BuildConfig.VERSION_NAME,
                                licenseLabel = "Apache-2.0",
                                repoLabel = "github.com/agaruppa/minis-photo",
                                onRepoClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/agaruppa/minis-photo"))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                },
                            )
                        }
                    }
                } else {
                    val isSearchView = viewKey == "search"
                    val selectedCategory = if (isSearchView) null else runCatching { SettingsCategory.valueOf(viewKey) }.getOrNull()
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    ) {
                        if (isSearchView && !hasAnyMatches) {
                            item(key = "settings_empty_search") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 64.dp, horizontal = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.empty_search_settings, searchQuery.trim()),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }

                        if (isSearchView && showLanguageSection) {
                            item(key = "search_language") {
                                SectionHeader(languageSectionTitle)
                                SettingsAction(
                                    title = languageTitle,
                                    value = langLabel,
                                    accentValue = true,
                                    onClick = { showLanguageDialog = true },
                                )
                            }
                        }

                        // Appearance & Theme
                        if ((isSearchView && hasAnyAppearance) || selectedCategory == SettingsCategory.APPEARANCE) {
                            item(key = "sec_appearance") {
                                if (isSearchView) SectionHeader(appearanceSectionTitle)
                                if (showMaterialYou) {
                                    SettingsToggle(
                                        title = materialYouTitle,
                                        subtitle = materialYouDesc,
                                        checked = settings.accentColor == AccentColor.MATERIAL_YOU,
                                        onCheckedChange = { isChecked ->
                                            preferences.setAccentColor(if (isChecked) AccentColor.MATERIAL_YOU else AccentColor.VIOLET)
                                        },
                                    )
                                }
                                if (showThemeMode) {
                                    val themeValue = when (settings.themeMode) {
                                        ThemeMode.SYSTEM -> themeSystemStr
                                        ThemeMode.LIGHT -> themeLightStr
                                        ThemeMode.DARK -> themeDarkStr
                                    }
                                    SettingsAction(
                                        title = themeModeTitle,
                                        value = if (minisThemeActive) materialYouTitle else themeValue,
                                        subtitle = if (minisThemeActive) materialYouDesc else null,
                                        enabled = !minisThemeActive,
                                        onClick = { activePicker = SettingsPickerSheet.THEME_MODE },
                                    )
                                }
                                if (showAmoled) {
                                    SettingsToggle(
                                        title = amoledTitle,
                                        subtitle = if (minisThemeActive) materialYouDesc else amoledDesc,
                                        checked = settings.amoledBlack,
                                        enabled = !minisThemeActive,
                                        onCheckedChange = { preferences.setAmoledBlack(it) },
                                    )
                                }
                                if (showCustomAccents) {
                                    SectionHeader(customAccentsTitle)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        listOf(
                                            AccentColor.VIOLET to Brush.linearGradient(listOf(Color(0xFF8A4AF3), Color(0xFF6C5CE7))),
                                            AccentColor.LAPIS_MESOPOTAMIA to Brush.linearGradient(listOf(Color(0xFF1976D2), Color(0xFF0288D1))),
                                            AccentColor.EMERALD to Brush.linearGradient(listOf(Color(0xFF00897B), Color(0xFF26A69A))),
                                            AccentColor.ISHTAR_AMBER to Brush.linearGradient(listOf(Color(0xFFF57C00), Color(0xFFFFA726))),
                                            AccentColor.ROSE to Brush.linearGradient(listOf(Color(0xFFD81B60), Color(0xFFEC407A))),
                                            AccentColor.MONOCHROME to Brush.linearGradient(listOf(Color(0xFF18181B), Color(0xFFA1A1AA))),
                                        ).forEach { (accent, brush) ->
                                            val isSelected = settings.accentColor == accent
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(brush)
                                                    .clickable { preferences.setAccentColor(accent) }
                                                    .then(
                                                        if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                                        else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), CircleShape)
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        Icons.Outlined.Check,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Layout & Grid
                        if ((isSearchView && hasAnyLayout) || selectedCategory == SettingsCategory.LAYOUT) {
                            item(key = "sec_layout") {
                                if (isSearchView) SectionHeader(layoutSectionTitle)
                                LayoutSettingsContent(
                                    settings = settings,
                                    preferences = preferences,
                                    showGridLayout = showGridLayout,
                                    showAnimateGifs = showAnimateGifs,
                                    showGroupRawJpeg = showGroupRawJpeg,
                                    showFastScrollbarSetting = showFastScrollbarSetting,
                                    showCornerStyle = showCornerStyle,
                                    showGridSpacing = showGridSpacing,
                                    showPhotosTileSize = showPhotosTileSize,
                                    showAlbumsTileSize = showAlbumsTileSize,
                                    onOpenGridLayout = { activePicker = SettingsPickerSheet.GRID_LAYOUT },
                                    onOpenCornerStyle = { activePicker = SettingsPickerSheet.CORNER_STYLE },
                                    onOpenGridSpacing = { activePicker = SettingsPickerSheet.GRID_SPACING },
                                )
                            }
                        }

                        // Timeline & Badges
                        if ((isSearchView && hasAnyBadges) || selectedCategory == SettingsCategory.TIMELINE_BADGES) {
                            item(key = "sec_badges") {
                                if (isSearchView) SectionHeader(badgesSectionTitle)
                                if (showTimelineDateSource) {
                                    SettingsAction(
                                        title = timelineDateSourceTitle,
                                        value = stringResource(settings.timelineDateSource.getTitleRes()),
                                        subtitle = stringResource(settings.timelineDateSource.getDescriptionRes()),
                                        onClick = { activePicker = SettingsPickerSheet.TIMELINE_DATE_SOURCE },
                                    )
                                }
                                if (showTimeline) {
                                    SettingsToggle(
                                        title = timelineTitle,
                                        subtitle = timelineDesc,
                                        checked = settings.showTimelineHeaders,
                                        onCheckedChange = { preferences.setShowTimelineHeaders(it) },
                                    )
                                    AnimatedVisibility(
                                        visible = settings.showTimelineHeaders,
                                        enter = fadeIn() + expandVertically(),
                                        exit = fadeOut() + shrinkVertically(),
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            SettingsAction(
                                                title = dateFormatTitle,
                                                value = if (settings.timelineDateFormat == TimelineDateFormat.CUSTOM) {
                                                    "${stringResource(R.string.settings_date_format_custom)} (${settings.customTimelineDateFormat})"
                                                } else {
                                                    stringResource(settings.timelineDateFormat.getDisplayNameRes())
                                                },
                                                accentValue = true,
                                                onClick = { showDateFormatDialog = true },
                                            )
                                            SettingsToggle(
                                                title = relativeDatesTitle,
                                                subtitle = relativeDatesDesc,
                                                checked = settings.useRelativeDates,
                                                onCheckedChange = { preferences.setUseRelativeDates(it) },
                                            )
                                            SettingsToggle(
                                                title = dayOfWeekTitle,
                                                subtitle = dayOfWeekDesc,
                                                checked = settings.showDayOfWeek,
                                                onCheckedChange = { preferences.setShowDayOfWeek(it) },
                                            )
                                            AnimatedVisibility(
                                                visible = settings.showDayOfWeek,
                                                enter = fadeIn() + expandVertically(),
                                                exit = fadeOut() + shrinkVertically(),
                                            ) {
                                                SettingsToggle(
                                                    title = abbrevDayTitle,
                                                    subtitle = abbrevDayDesc,
                                                    checked = settings.abbreviateDayOfWeek,
                                                    onCheckedChange = { preferences.setAbbreviateDayOfWeek(it) },
                                                )
                                            }
                                            SettingsToggle(
                                                title = smartYearTitle,
                                                subtitle = smartYearDesc,
                                                checked = settings.smartYearHiding,
                                                onCheckedChange = { preferences.setSmartYearHiding(it) },
                                            )
                                        }
                                    }
                                }
                                if (showBadgeDuration) {
                                    SettingsToggle(
                                        title = badgeDurationTitle,
                                        subtitle = badgeDurationDesc,
                                        checked = settings.showVideoDurationBadge,
                                        onCheckedChange = { preferences.setShowVideoDurationBadge(it) },
                                    )
                                }
                                if (showBadgeFormats) {
                                    SettingsToggle(
                                        title = badgeFormatsTitle,
                                        subtitle = badgeFormatsDesc,
                                        checked = settings.showMediaFormatBadge,
                                        onCheckedChange = { preferences.setShowMediaFormatBadge(it) },
                                    )
                                }
                                if (showAlbumCount) {
                                    SettingsToggle(
                                        title = albumCountTitle,
                                        subtitle = albumCountDesc,
                                        checked = settings.showAlbumCount,
                                        onCheckedChange = { preferences.setShowAlbumCount(it) },
                                    )
                                }
                                if (showAlbumLabels) {
                                    SettingsToggle(
                                        title = albumLabelsTitle,
                                        subtitle = albumLabelsDesc,
                                        checked = settings.showAlbumLabels,
                                        onCheckedChange = { preferences.setShowAlbumLabels(it) },
                                    )
                                }
                                if (showFileNamesSetting) {
                                    SettingsToggle(
                                        title = stringResource(R.string.settings_file_names_title),
                                        subtitle = stringResource(R.string.settings_file_names_desc),
                                        checked = settings.showFileNames,
                                        onCheckedChange = { preferences.setShowFileNames(it) },
                                    )
                                }
                            }
                        }

                        // Viewer & Playback
                        if ((isSearchView && hasAnyViewer) || selectedCategory == SettingsCategory.VIEWER) {
                            item(key = "sec_viewer") {
                                if (isSearchView) SectionHeader(viewerSectionTitle)
                                if (showViewerBottomBarSetting) {
                                    SettingsAction(
                                        title = stringResource(R.string.settings_viewer_bottom_bar_title),
                                        value = "${settings.viewerBottomActions.size}/${ALL_VIEWER_BOTTOM_ACTIONS.size}",
                                        subtitle = stringResource(R.string.settings_viewer_bottom_bar_desc),
                                        onClick = { showViewerBarCustomizer = true },
                                    )
                                }
                                if (showViewerHeader) {
                                    SettingsAction(
                                        title = viewerHeaderTitle,
                                        value = viewerHeaderStyleLabel,
                                        accentValue = true,
                                        onClick = { showViewerHeaderDialog = true },
                                    )
                                }
                                if (showAutoplay) {
                                    SettingsToggle(autoplayTitle, autoplayDesc, settings.autoPlayVideo) { preferences.setAutoPlayVideo(it) }
                                }
                                if (showLoop) {
                                    SettingsToggle(loopTitle, loopDesc, settings.loopVideo) { preferences.setLoopVideo(it) }
                                }
                                if (showVideoDoubleTap) {
                                    SettingsToggle(videoDoubleTapTitle, videoDoubleTapDesc, settings.videoDoubleTapToZoom) { preferences.setVideoDoubleTapToZoom(it) }
                                }
                                if (showVideoGestures) {
                                    SettingsToggle(videoGesturesTitle, videoGesturesDesc, settings.videoGestureControls) { preferences.setVideoGestureControls(it) }
                                }
                                if (showUserComments) {
                                    SettingsToggle(userCommentsTitle, userCommentsDesc, settings.showViewerUserComments) { preferences.setShowViewerUserComments(it) }
                                }
                                if (showFilmstrip) {
                                    SettingsToggle(filmstripTitle, filmstripDesc, settings.showFilmstrip) { preferences.setShowFilmstrip(it) }
                                }
                                if (showPinchRotate) {
                                    SettingsToggle(pinchRotateTitle, pinchRotateDesc, settings.pinchToRotate) { preferences.setPinchToRotate(it) }
                                }
                                if (showImageRotateBtn) {
                                    SettingsToggle(imageRotateBtnTitle, imageRotateBtnDesc, settings.showImageRotateButton) { preferences.setShowImageRotateButton(it) }
                                }
                                if (showMultiStageZoom) {
                                    SettingsToggle(multiStageZoomTitle, multiStageZoomDesc, settings.multiStageZoom) { preferences.setMultiStageZoom(it) }
                                    AnimatedVisibility(
                                        visible = !settings.multiStageZoom,
                                        enter = fadeIn() + expandVertically(),
                                        exit = fadeOut() + shrinkVertically(),
                                    ) {
                                        val zoomLabel = if (settings.doubleTapZoomLevel == -1.0f) "1:1" else "${settings.doubleTapZoomLevel}×"
                                        SettingsAction(
                                            title = zoomScaleTitle,
                                            value = zoomLabel,
                                            onClick = { activePicker = SettingsPickerSheet.DOUBLE_TAP_ZOOM },
                                        )
                                    }
                                }
                            }
                        }

                        // Memories & Notifications
                        if ((isSearchView && showMemories) || selectedCategory == SettingsCategory.MEMORIES) {
                            item(key = "sec_memories") {
                                if (isSearchView) SectionHeader(memoriesSectionTitle)
                                SettingsToggle(
                                    title = memoriesNotifTitle,
                                    subtitle = memoriesNotifDesc,
                                    checked = settings.memoriesNotificationEnabled,
                                    onCheckedChange = { enabled ->
                                        preferences.setMemoriesNotificationEnabled(enabled)
                                        io.github.agaruppa.minisphoto.MemoriesNotifications.schedule(
                                            context = context,
                                            enabled = enabled,
                                            hour = settings.memoriesNotificationHour,
                                            minute = settings.memoriesNotificationMinute,
                                        )
                                    },
                                )
                                AnimatedVisibility(
                                    visible = settings.memoriesNotificationEnabled,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically(),
                                ) {
                                    val formattedTime = remember(settings.memoriesNotificationHour, settings.memoriesNotificationMinute) {
                                        val cal = java.util.Calendar.getInstance().apply {
                                            set(java.util.Calendar.HOUR_OF_DAY, settings.memoriesNotificationHour)
                                            set(java.util.Calendar.MINUTE, settings.memoriesNotificationMinute)
                                        }
                                        java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(cal.time)
                                    }
                                    SettingsAction(
                                        title = memoriesTimeTitle,
                                        value = formattedTime,
                                        subtitle = memoriesTimeDesc,
                                        accentValue = true,
                                        onClick = { showTimePickerDialog = true },
                                    )
                                }
                            }
                        }

                        // Navigation & Behavior
                        if ((isSearchView && hasAnyNavBehavior) || selectedCategory == SettingsCategory.NAVIGATION_BEHAVIOR) {
                            item(key = "sec_nav_behavior") {
                                if (isSearchView) SectionHeader(behaviorSectionTitle)
                                if (showNavTabs) {
                                    SectionHeader(navTabsTitle)
                                    Text(
                                        text = navTabsDesc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 4.dp),
                                    )
                                    SettingsToggle(tabMediaStr, checked = settings.showMediaTab) { next ->
                                        preferences.setShowMediaTab(next)
                                        if (!next && settings.startupTab == StartupTab.MEDIA) {
                                            val fallback = when {
                                                settings.showAlbumsTab -> StartupTab.ALBUMS
                                                settings.showFavoritesTab -> StartupTab.FAVORITES
                                                settings.showLibraryTab -> StartupTab.LIBRARY
                                                else -> StartupTab.MEDIA
                                            }
                                            preferences.setStartupTab(fallback)
                                        }
                                    }
                                    SettingsToggle(tabAlbumsStr, checked = settings.showAlbumsTab) { next ->
                                        preferences.setShowAlbumsTab(next)
                                        if (!next && settings.startupTab == StartupTab.ALBUMS) {
                                            val fallback = when {
                                                settings.showMediaTab -> StartupTab.MEDIA
                                                settings.showFavoritesTab -> StartupTab.FAVORITES
                                                settings.showLibraryTab -> StartupTab.LIBRARY
                                                else -> StartupTab.MEDIA
                                            }
                                            preferences.setStartupTab(fallback)
                                        }
                                    }
                                    SettingsToggle(tabFavoritesStr, checked = settings.showFavoritesTab) { next ->
                                        preferences.setShowFavoritesTab(next)
                                        if (!next && settings.startupTab == StartupTab.FAVORITES) {
                                            val fallback = when {
                                                settings.showMediaTab -> StartupTab.MEDIA
                                                settings.showAlbumsTab -> StartupTab.ALBUMS
                                                settings.showLibraryTab -> StartupTab.LIBRARY
                                                else -> StartupTab.MEDIA
                                            }
                                            preferences.setStartupTab(fallback)
                                        }
                                    }
                                    SettingsToggle(tabLibraryStr, checked = settings.showLibraryTab) { next ->
                                        preferences.setShowLibraryTab(next)
                                        if (!next && settings.startupTab == StartupTab.LIBRARY) {
                                            val fallback = when {
                                                settings.showMediaTab -> StartupTab.MEDIA
                                                settings.showAlbumsTab -> StartupTab.ALBUMS
                                                settings.showFavoritesTab -> StartupTab.FAVORITES
                                                settings.showVaultTab -> StartupTab.VAULT
                                                else -> StartupTab.MEDIA
                                            }
                                            preferences.setStartupTab(fallback)
                                        }
                                    }
                                    SettingsToggle(tabVaultStr, checked = settings.showVaultTab) { next ->
                                        preferences.setShowVaultTab(next)
                                    }
                                }
                                if (showStartupTab) {
                                    val startupLabel = when (settings.startupTab) {
                                        StartupTab.MEDIA -> tabMediaStr
                                        StartupTab.ALBUMS -> tabAlbumsStr
                                        StartupTab.FAVORITES -> tabFavoritesStr
                                        StartupTab.LIBRARY -> tabLibraryStr
                                        StartupTab.VAULT -> tabVaultStr
                                    }
                                    SettingsAction(
                                        title = startupTabTitle,
                                        value = startupLabel,
                                        onClick = { activePicker = SettingsPickerSheet.STARTUP_TAB },
                                    )
                                }
                                if (showNavBarStyle) {
                                    SettingsAction(
                                        title = navBarStyleTitle,
                                        value = if (settings.navBarStyle == NavBarStyle.DOCKED) navBarDockedStr else navBarFloatingStr,
                                        onClick = { activePicker = SettingsPickerSheet.NAV_BAR_STYLE },
                                    )
                                }
                                if (showNavLabelMode) {
                                    val navLabelStr = when (settings.navLabelMode) {
                                        NavLabelMode.ALWAYS -> navLabelAlwaysStr
                                        NavLabelMode.SELECTED_ONLY -> navLabelSelectedStr
                                        NavLabelMode.HIDDEN -> navLabelHiddenStr
                                    }
                                    SettingsAction(
                                        title = navLabelModeTitle,
                                        value = navLabelStr,
                                        onClick = { activePicker = SettingsPickerSheet.NAV_LABEL_MODE },
                                    )
                                }
                                if (showTiltNavIcons) {
                                    SettingsToggle(tiltNavIconsTitle, tiltNavIconsDesc, settings.tiltNavIcons) { preferences.setTiltNavIcons(it) }
                                }
                                if (showSelectionPillSetting) {
                                    SettingsToggle(floatingSelectionTitle, floatingSelectionDesc, settings.useFloatingSelectionToolbar) {
                                        preferences.setUseFloatingSelectionToolbar(it)
                                    }
                                    AnimatedVisibility(
                                        visible = settings.useFloatingSelectionToolbar,
                                        enter = fadeIn() + expandVertically(),
                                        exit = fadeOut() + shrinkVertically(),
                                    ) {
                                        SettingsAction(
                                            title = selectionPillTitle,
                                            value = "${settings.selectionPillActions.size}/${ALL_SELECTION_PILL_ACTIONS.size}",
                                            subtitle = selectionPillDesc,
                                            onClick = { showSelectionPillCustomizer = true },
                                        )
                                    }
                                }
                                if (showAlbumFilters) {
                                    SettingsToggle(albumFiltersTitle, albumFiltersDesc, settings.showAlbumFilterChips) {
                                        preferences.setShowAlbumFilterChips(it)
                                    }
                                }
                                if (showGlobalAlbumSearch) {
                                    SettingsToggle(globalAlbumSearchTitle, globalAlbumSearchDesc, settings.globalAlbumSearch) {
                                        preferences.setGlobalAlbumSearch(it)
                                    }
                                }
                                if (showHiddenItemsToggle) {
                                    SettingsToggle(showHiddenItemsTitle, showHiddenItemsDesc, settings.showHiddenItems, onCheckedChange = onToggleShowHiddenItems)
                                }
                                if (showPreferredEditor) {
                                    val currentDefaultLabel = when (settings.preferredEditor) {
                                        PreferredEditor.ALWAYS_ASK -> editorAsk
                                        PreferredEditor.BUILT_IN -> editorBuiltin
                                        PreferredEditor.EXTERNAL -> savedExternalEditorName ?: editorExternal
                                    }
                                    SettingsAction(
                                        title = prefEditorTitle,
                                        value = currentDefaultLabel,
                                        subtitle = prefEditorDesc,
                                        onClick = { activePicker = SettingsPickerSheet.PREFERRED_EDITOR },
                                    )
                                    if (settings.preferredVideoEditorComponent.isNotBlank()) {
                                        SettingsAction(
                                            title = stringResource(
                                                R.string.settings_video_editor_default,
                                                savedVideoEditorName ?: editorExternal,
                                            ),
                                            value = editorResetLabel,
                                            accentValue = true,
                                            onClick = { preferences.resetPreferredVideoEditor() },
                                        )
                                    }
                                }
                                if (showOverwrite) {
                                    SettingsToggle(overwriteTitle, overwriteDesc, settings.editorOverwriteOriginal) {
                                        preferences.setEditorOverwriteOriginal(it)
                                    }
                                }
                            }
                        }

                        // Privacy & Security
                        if ((isSearchView && hasAnyPrivacySecurity) || selectedCategory == SettingsCategory.PRIVACY_SECURITY) {
                            item(key = "sec_privacy") {
                                if (isSearchView) SectionHeader(privacySectionTitle)
                                SettingsPrivacySecurityContent(
                                    settings = settings,
                                    preferences = preferences,
                                    matches = privacyMatches,
                                    hasStorageAccess = hasStorageAccess,
                                    hasAllFiles = hasAllFiles,
                                    hasManageMedia = hasManageMedia,
                                    onOpenSetPin = { showSetPinDialog = true },
                                    onOpenDisablePin = { showDisablePinDialog = true },
                                    onOpenChangePin = { showChangePinDialog = true },
                                    onOpenDeleteMode = { activePicker = SettingsPickerSheet.DELETE_MODE },
                                    onOpenSecureSharing = { activePicker = SettingsPickerSheet.SECURE_SHARING },
                                )
                            }
                        }

                        // Storage, Backup & Reset
                        if ((isSearchView && hasAnyStorage) || selectedCategory == SettingsCategory.STORAGE) {
                            item(key = "sec_storage") {
                                if (isSearchView) SectionHeader(storageSectionTitle)
                                if (showBackupRestore) {
                                    BackupAndRestoreCard(
                                        settings = settings,
                                        preferences = preferences,
                                        controller = backupController,
                                    )
                                }
                                if (showVaultBackup) {
                                    EncryptedVaultBackupCard(
                                        settings = settings,
                                        controller = backupController,
                                    )
                                }
                                if (showRescanMedia || showExcludedFoldersBtn || showClearCache || showResetAll) {
                                    SectionHeader(storageSectionTitle)
                                    if (showRescanMedia) {
                                        SettingsAction(title = rescanMediaLabel, onClick = onRescanMedia)
                                    }
                                    if (showExcludedFoldersBtn) {
                                        SettingsAction(title = excludedFoldersLabel, onClick = { showExcludedFoldersDialog = true })
                                    }
                                    if (showClearCache) {
                                        SettingsAction(title = clearCacheLabel, onClick = ::clearCache)
                                    }
                                    if (showResetAll) {
                                        SettingsAction(
                                            title = resetAllLabel,
                                            destructive = true,
                                            onClick = { showResetDialog = true },
                                        )
                                    }
                                }
                            }
                        }

                        if (isSearchView && showAboutSection) {
                            item(key = "search_about") {
                                SectionHeader(aboutTitle)
                                SettingsAction(
                                    title = aboutTitle,
                                    value = aboutSubtitle,
                                    onClick = onOpenAbout,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Bottom sheet pickers (Minis App Suite standard)
    when (activePicker) {
        SettingsPickerSheet.THEME_MODE -> {
            MinisPickerBottomSheet(title = themeModeTitle, onDismiss = { activePicker = null }) {
                ThemeMode.entries.forEach { mode ->
                    val label = when (mode) {
                        ThemeMode.SYSTEM -> themeSystemStr
                        ThemeMode.LIGHT -> themeLightStr
                        ThemeMode.DARK -> themeDarkStr
                    }
                    PickerOptionRow(
                        label = label,
                        selected = settings.themeMode == mode,
                        onClick = {
                            preferences.setThemeMode(mode)
                            activePicker = null
                        },
                    )
                }
            }
        }
        SettingsPickerSheet.GRID_LAYOUT -> {
            MinisPickerBottomSheet(title = gridLayoutTitle, onDismiss = { activePicker = null }) {
                PickerOptionRow(
                    label = gridLayoutMosaic,
                    selected = settings.photoGridLayout == PhotoGridLayout.MOSAIC,
                    onClick = {
                        preferences.setPhotoGridLayout(PhotoGridLayout.MOSAIC)
                        activePicker = null
                    },
                )
                PickerOptionRow(
                    label = gridLayoutSquare,
                    selected = settings.photoGridLayout == PhotoGridLayout.GRID,
                    onClick = {
                        preferences.setPhotoGridLayout(PhotoGridLayout.GRID)
                        activePicker = null
                    },
                )
            }
        }
        SettingsPickerSheet.CORNER_STYLE -> {
            MinisPickerBottomSheet(title = cornerStyleTitle, onDismiss = { activePicker = null }) {
                listOf(
                    CornerStyle.SHARP to cornerSharp,
                    CornerStyle.CLASSIC to cornerSubtle,
                    CornerStyle.ROUNDED to cornerRounded,
                    CornerStyle.SQUIRCLE to cornerPill,
                ).forEach { (style, label) ->
                    PickerOptionRow(
                        label = label,
                        selected = settings.cornerStyle == style,
                        onClick = {
                            preferences.setCornerStyle(style)
                            activePicker = null
                        },
                    )
                }
            }
        }
        SettingsPickerSheet.GRID_SPACING -> {
            MinisPickerBottomSheet(title = gridSpacingTitle, onDismiss = { activePicker = null }) {
                GridSpacing.entries.forEach { spacing ->
                    val label = when (spacing) {
                        GridSpacing.COMPACT -> spacingCompact
                        GridSpacing.STANDARD -> spacingStandard
                        GridSpacing.RELAXED -> spacingRelaxed
                    }
                    PickerOptionRow(
                        label = label,
                        selected = settings.gridSpacing == spacing,
                        onClick = {
                            preferences.setGridSpacing(spacing)
                            activePicker = null
                        },
                    )
                }
            }
        }
        SettingsPickerSheet.TIMELINE_DATE_SOURCE -> {
            MinisPickerBottomSheet(title = timelineDateSourceTitle, onDismiss = { activePicker = null }) {
                TimelineDateSource.entries.forEach { source ->
                    PickerOptionRow(
                        label = stringResource(source.getTitleRes()),
                        description = stringResource(source.getDescriptionRes()),
                        selected = settings.timelineDateSource == source,
                        onClick = {
                            preferences.setTimelineDateSource(source)
                            activePicker = null
                        },
                    )
                }
            }
        }
        SettingsPickerSheet.DOUBLE_TAP_ZOOM -> {
            MinisPickerBottomSheet(title = zoomScaleTitle, onDismiss = { activePicker = null }) {
                listOf(2.0f to "2.0×", 2.5f to "2.5×", 3.0f to "3.0×", 4.0f to "4.0×", -1.0f to "1:1").forEach { (zoom, label) ->
                    PickerOptionRow(
                        label = label,
                        selected = settings.doubleTapZoomLevel == zoom,
                        onClick = {
                            preferences.setDoubleTapZoomLevel(zoom)
                            activePicker = null
                        },
                    )
                }
            }
        }
        SettingsPickerSheet.NAV_BAR_STYLE -> {
            MinisPickerBottomSheet(title = navBarStyleTitle, onDismiss = { activePicker = null }) {
                PickerOptionRow(
                    label = navBarDockedStr,
                    selected = settings.navBarStyle == NavBarStyle.DOCKED,
                    onClick = {
                        preferences.setNavBarStyle(NavBarStyle.DOCKED)
                        activePicker = null
                    },
                )
                PickerOptionRow(
                    label = navBarFloatingStr,
                    selected = settings.navBarStyle == NavBarStyle.FLOATING,
                    onClick = {
                        preferences.setNavBarStyle(NavBarStyle.FLOATING)
                        activePicker = null
                    },
                )
            }
        }
        SettingsPickerSheet.NAV_LABEL_MODE -> {
            MinisPickerBottomSheet(title = navLabelModeTitle, onDismiss = { activePicker = null }) {
                listOf(
                    NavLabelMode.ALWAYS to navLabelAlwaysStr,
                    NavLabelMode.SELECTED_ONLY to navLabelSelectedStr,
                    NavLabelMode.HIDDEN to navLabelHiddenStr,
                ).forEach { (mode, label) ->
                    PickerOptionRow(
                        label = label,
                        selected = settings.navLabelMode == mode,
                        onClick = {
                            preferences.setNavLabelMode(mode)
                            activePicker = null
                        },
                    )
                }
            }
        }
        SettingsPickerSheet.STARTUP_TAB -> {
            MinisPickerBottomSheet(title = startupTabTitle, onDismiss = { activePicker = null }) {
                listOf(
                    Triple(StartupTab.MEDIA, tabMediaStr, settings.showMediaTab),
                    Triple(StartupTab.ALBUMS, tabAlbumsStr, settings.showAlbumsTab),
                    Triple(StartupTab.FAVORITES, tabFavoritesStr, settings.showFavoritesTab),
                    Triple(StartupTab.LIBRARY, tabLibraryStr, settings.showLibraryTab),
                    Triple(StartupTab.VAULT, tabVaultStr, settings.showVaultTab),
                ).forEach { (tab, label, enabled) ->
                    PickerOptionRow(
                        label = label,
                        selected = settings.startupTab == tab,
                        enabled = enabled,
                        onClick = {
                            preferences.setStartupTab(tab)
                            activePicker = null
                        },
                    )
                }
            }
        }
        SettingsPickerSheet.PREFERRED_EDITOR -> {
            MinisPickerBottomSheet(title = prefEditorTitle, subtitle = prefEditorDesc, onDismiss = { activePicker = null }) {
                PickerOptionRow(
                    label = editorAsk,
                    selected = settings.preferredEditor == PreferredEditor.ALWAYS_ASK,
                    onClick = {
                        preferences.resetPreferredEditor()
                        activePicker = null
                    },
                )
                PickerOptionRow(
                    label = editorBuiltin,
                    selected = settings.preferredEditor == PreferredEditor.BUILT_IN,
                    onClick = {
                        preferences.setPreferredEditor(PreferredEditor.BUILT_IN)
                        activePicker = null
                    },
                )
            }
        }
        SettingsPickerSheet.DELETE_MODE -> {
            MinisPickerBottomSheet(
                title = stringResource(R.string.settings_delete_mode_title),
                subtitle = stringResource(R.string.settings_delete_mode_desc),
                onDismiss = { activePicker = null },
            ) {
                listOf(
                    DeleteMode.TRASH to R.string.settings_delete_mode_trash,
                    DeleteMode.PERMANENT to R.string.settings_delete_mode_permanent,
                    DeleteMode.ALWAYS_ASK to R.string.settings_delete_mode_always_ask,
                ).forEach { (mode, labelRes) ->
                    PickerOptionRow(
                        label = stringResource(labelRes),
                        selected = settings.deleteMode == mode,
                        onClick = {
                            preferences.setDeleteMode(mode)
                            activePicker = null
                        },
                    )
                }
            }
        }
        SettingsPickerSheet.SECURE_SHARING -> {
            MinisPickerBottomSheet(
                title = stringResource(R.string.settings_secure_sharing_title),
                subtitle = stringResource(R.string.settings_secure_sharing_desc),
                onDismiss = { activePicker = null },
            ) {
                SecureSharingMode.entries.forEach { mode ->
                    PickerOptionRow(
                        label = stringResource(mode.getTitleRes()),
                        description = stringResource(mode.getDescriptionRes()),
                        selected = settings.secureSharingMode == mode,
                        onClick = {
                            preferences.setSecureSharingMode(mode)
                            activePicker = null
                        },
                    )
                }
            }
        }
        null -> Unit
    }

    if (showSelectionPillCustomizer) {
        SelectionPillCustomizerSheet(
            selectedActions = settings.selectionPillActions,
            onSave = { preferences.setSelectionPillActions(it) },
            onDismiss = { showSelectionPillCustomizer = false },
        )
    }

    if (showViewerBarCustomizer) {
        ViewerBottomBarCustomizerSheet(
            selectedActions = settings.viewerBottomActions,
            onSave = { preferences.setViewerBottomActions(it) },
            onDismiss = { showViewerBarCustomizer = false },
        )
    }

    if (showSetPinDialog) {
        PinSetupBottomSheet(
            onDismiss = { showSetPinDialog = false },
            onPinConfirmed = { pin ->
                preferences.setPin(pin)
                showSetPinDialog = false
                Toast.makeText(context, context.getString(R.string.toast_pin_enabled), Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showChangePinDialog) {
        PinChangeBottomSheet(
            onDismiss = { showChangePinDialog = false },
            onVerifyOldPin = { pin -> preferences.verifyPin(pin, recordFailure = true) },
            onVerifyOldPinSilent = { pin -> preferences.verifyPin(pin, recordFailure = false) },
            expectedPinLength = settings.appLockPinLength,
            pinLockoutRemainingMs = { preferences.pinLockoutRemainingMs() },
            onNewPinConfirmed = { pin ->
                preferences.setPin(pin)
                showChangePinDialog = false
                Toast.makeText(context, context.getString(R.string.toast_pin_changed), Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showDisablePinDialog) {
        PinDisableBottomSheet(
            onDismiss = { showDisablePinDialog = false },
            onVerifyPin = { pin -> preferences.verifyPin(pin, recordFailure = true) },
            onVerifyPinSilent = { pin -> preferences.verifyPin(pin, recordFailure = false) },
            expectedPinLength = settings.appLockPinLength,
            pinLockoutRemainingMs = { preferences.pinLockoutRemainingMs() },
            onSuccess = {
                preferences.removePin()
                showDisablePinDialog = false
                Toast.makeText(context, context.getString(R.string.toast_pin_disabled), Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.settings_reset_dialog_title)) },
            text = { Text(stringResource(R.string.settings_reset_dialog_desc)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val previousLanguage = settings.language
                        preferences.resetToDefaults()
                        io.github.agaruppa.minisphoto.MemoriesNotifications.scheduleFromSettings(context)
                        io.github.agaruppa.minisphoto.MinisPhotoWidget.refreshAll(context)
                        showResetDialog = false
                        Toast.makeText(context, context.getString(R.string.toast_settings_reset), Toast.LENGTH_SHORT).show()
                        if (previousLanguage.isNotEmpty()) {
                            setAppLanguage(context, "")
                        }
                    },
                ) {
                    Text(stringResource(R.string.settings_reset_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showLanguageDialog) {
        LanguageSelectionBottomSheet(
            currentLanguageCode = settings.language,
            onDismiss = { showLanguageDialog = false },
            onLanguageSelected = { code ->
                preferences.setLanguage(code)
                setAppLanguage(context, code)
            },
        )
    }

    if (showDateFormatDialog) {
        DateFormatBottomSheet(
            currentFormat = settings.timelineDateFormat,
            customPattern = settings.customTimelineDateFormat,
            showDayOfWeek = settings.showDayOfWeek,
            abbreviateDayOfWeek = settings.abbreviateDayOfWeek,
            onDismiss = { showDateFormatDialog = false },
            onFormatSelected = { format -> preferences.setTimelineDateFormat(format) },
            onCustomPatternChange = { pattern -> preferences.setCustomTimelineDateFormat(pattern) },
        )
    }

    if (showViewerHeaderDialog) {
        ViewerHeaderBottomSheet(
            currentStyle = settings.viewerHeaderStyle,
            showPageCount = settings.showViewerPageCount,
            showTime = settings.showViewerTime,
            onDismiss = { showViewerHeaderDialog = false },
            onStyleSelected = { style -> preferences.setViewerHeaderStyle(style) },
            onShowPageCountChange = { show -> preferences.setShowViewerPageCount(show) },
            onShowTimeChange = { show -> preferences.setShowViewerTime(show) },
        )
    }

    if (showTimePickerDialog) {
        val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
        val timePickerState = rememberTimePickerState(
            initialHour = settings.memoriesNotificationHour,
            initialMinute = settings.memoriesNotificationMinute,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    preferences.setMemoriesNotificationTime(timePickerState.hour, timePickerState.minute)
                    io.github.agaruppa.minisphoto.MemoriesNotifications.schedule(
                        context = context,
                        enabled = settings.memoriesNotificationEnabled,
                        hour = timePickerState.hour,
                        minute = timePickerState.minute,
                    )
                    showTimePickerDialog = false
                }) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            title = { Text(stringResource(R.string.setting_memories_time)) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timePickerState)
                }
            },
        )
    }

    if (showExcludedFoldersDialog) {
        ExcludedFoldersDialog(
            excludedFolders = excludedFolders,
            includedFolders = includedFolders,
            folderFilterMode = folderFilterMode,
            availableAlbums = availableAlbums,
            onRemoveExcludedFolder = onRemoveExcludedFolder,
            onAddExcludedFolder = onAddExcludedFolder,
            onSetFolderFilterMode = onSetFolderFilterMode,
            onAddIncludedFolder = onAddIncludedFolder,
            onRemoveIncludedFolder = onRemoveIncludedFolder,
            onDismissRequest = { showExcludedFoldersDialog = false },
        )
    }
}

@Composable
private fun LayoutSettingsContent(
    settings: SettingsState,
    preferences: SettingsPreferences,
    showGridLayout: Boolean,
    showAnimateGifs: Boolean,
    showGroupRawJpeg: Boolean,
    showFastScrollbarSetting: Boolean,
    showCornerStyle: Boolean,
    showGridSpacing: Boolean,
    showPhotosTileSize: Boolean,
    showAlbumsTileSize: Boolean,
    onOpenGridLayout: () -> Unit,
    onOpenCornerStyle: () -> Unit,
    onOpenGridSpacing: () -> Unit,
) {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.toFloat()
    val density = LocalDensity.current
    val photoSpacingDp = settings.gridSpacing.dp.toFloat()
    val photoAvailableWidth = (screenWidthDp - 2 * photoSpacingDp).coerceAtLeast(100f)
    val minPhotoDp = maxOf(36f, ((photoAvailableWidth + photoSpacingDp) / 6.8f - photoSpacingDp).coerceAtLeast(36f))
    val maxPhotoDp = (photoAvailableWidth * 0.72f).coerceIn(160f, 320f)
    val currentPhotoSize = settings.photoGridSize.coerceIn(minPhotoDp, maxPhotoDp)
    val photoColumns = GridCalculations.calculatePhotoColumns(screenWidthDp, currentPhotoSize, photoSpacingDp, density)

    val albumSpacingDp = (settings.gridSpacing.dp + 8).toFloat()
    val albumAvailableWidth = (screenWidthDp - 24f).coerceAtLeast(100f)
    val minAlbumDp = maxOf(48f, ((albumAvailableWidth + albumSpacingDp) / 4.8f - albumSpacingDp).coerceAtLeast(48f))
    val maxAlbumDp = (albumAvailableWidth * 0.85f).coerceIn(200f, 420f)
    val currentAlbumSize = settings.albumGridSize.coerceIn(minAlbumDp, maxAlbumDp)
    val albumColumns = GridCalculations.calculateAlbumColumns(screenWidthDp, currentAlbumSize, settings.gridSpacing.dp.toFloat(), density)

    val colorScheme = MaterialTheme.colorScheme
    val sampleTiles = listOf(
        Triple(listOf(colorScheme.primaryContainer, colorScheme.primary.copy(alpha = 0.35f)), colorScheme.onPrimaryContainer, Icons.Outlined.PhotoCamera),
        Triple(listOf(colorScheme.secondaryContainer, colorScheme.secondary.copy(alpha = 0.3f)), colorScheme.onSecondaryContainer, Icons.Outlined.Landscape),
        Triple(listOf(colorScheme.tertiaryContainer, colorScheme.tertiary.copy(alpha = 0.35f)), colorScheme.onTertiaryContainer, Icons.Outlined.Videocam),
        Triple(listOf(colorScheme.surfaceVariant, colorScheme.surfaceVariant.copy(alpha = 0.6f)), colorScheme.onSurfaceVariant, Icons.Outlined.AutoAwesome),
        Triple(listOf(colorScheme.inversePrimary.copy(alpha = 0.45f), colorScheme.primaryContainer), colorScheme.primary, Icons.Outlined.WbSunny),
        Triple(listOf(colorScheme.secondary.copy(alpha = 0.25f), colorScheme.tertiaryContainer), colorScheme.onSecondaryContainer, Icons.Outlined.Folder),
        Triple(listOf(colorScheme.tertiary.copy(alpha = 0.25f), colorScheme.primaryContainer), colorScheme.onTertiaryContainer, Icons.Outlined.Image),
        Triple(listOf(colorScheme.primary.copy(alpha = 0.2f), colorScheme.secondaryContainer), colorScheme.onPrimaryContainer, Icons.Outlined.PhotoAlbum),
    )

    if (showGridLayout) {
        SettingsAction(
            title = stringResource(R.string.settings_grid_layout_title),
            value = stringResource(
                if (settings.photoGridLayout == PhotoGridLayout.MOSAIC) R.string.settings_grid_layout_mosaic
                else R.string.settings_grid_layout_square
            ),
            onClick = onOpenGridLayout,
        )
    }
    if (showCornerStyle) {
        SettingsAction(
            title = stringResource(R.string.settings_corner_style),
            value = stringResource(
                when (settings.cornerStyle) {
                    CornerStyle.SHARP -> R.string.settings_corner_sharp
                    CornerStyle.CLASSIC -> R.string.settings_corner_subtle
                    CornerStyle.ROUNDED -> R.string.settings_corner_rounded
                    CornerStyle.SQUIRCLE -> R.string.settings_corner_pill
                }
            ),
            onClick = onOpenCornerStyle,
        )
    }
    if (showGridSpacing) {
        SettingsAction(
            title = stringResource(R.string.settings_grid_spacing),
            value = stringResource(
                when (settings.gridSpacing) {
                    GridSpacing.COMPACT -> R.string.settings_spacing_compact
                    GridSpacing.STANDARD -> R.string.settings_spacing_standard
                    GridSpacing.RELAXED -> R.string.settings_spacing_relaxed
                }
            ),
            onClick = onOpenGridSpacing,
        )
    }
    if (showAnimateGifs) {
        SettingsToggle(
            title = stringResource(R.string.settings_animate_gif_thumbs_title),
            subtitle = stringResource(R.string.settings_animate_gif_thumbs_desc),
            checked = settings.animateGifThumbnails,
            onCheckedChange = { preferences.setAnimateGifThumbnails(it) },
        )
    }
    if (showGroupRawJpeg) {
        SettingsToggle(
            title = stringResource(R.string.settings_group_raw_jpeg_title),
            subtitle = stringResource(R.string.settings_group_raw_jpeg_desc),
            checked = settings.groupRawJpegPairs,
            onCheckedChange = { preferences.setGroupRawJpegPairs(it) },
        )
    }
    if (showFastScrollbarSetting) {
        SettingsToggle(
            title = stringResource(R.string.settings_fast_scrollbar_title),
            subtitle = stringResource(R.string.settings_fast_scrollbar_desc),
            checked = settings.showFastScrollbar,
            onCheckedChange = { preferences.setShowFastScrollbar(it) },
        )
    }
    if (showPhotosTileSize) {
        SectionHeader(stringResource(R.string.settings_photos_tile_size))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .animateContentSize()
                .padding(vertical = 6.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(14.dp),
        ) {
            val spacing = settings.gridSpacing.dp.dp
            val numRows = if (photoColumns <= 3) 1 else 2
            Column(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                for (row in 0 until numRows) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        for (col in 0 until photoColumns) {
                            val idx = (row * photoColumns + col) % sampleTiles.size
                            val (gradient, tint, icon) = sampleTiles[idx]
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(settings.cornerStyle.dp.dp))
                                    .background(Brush.linearGradient(gradient)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(icon, null, tint = tint.copy(alpha = 0.45f), modifier = Modifier.size(if (photoColumns >= 5) 12.dp else 18.dp))
                                if (idx == 0 && settings.showVideoDurationBadge) {
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(3.dp),
                                        modifier = Modifier.align(Alignment.BottomStart).padding(2.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)) {
                                            Icon(Icons.Outlined.PlayArrow, null, tint = Color.White, modifier = Modifier.size(8.dp))
                                            Text("0:24", color = Color.White, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else if (idx == 2) {
                                    Icon(Icons.Filled.Favorite, null, tint = tint.copy(alpha = 0.9f), modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).size(10.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(2, 3, 4, 5, 6).forEach { targetCols ->
                val isCurrentCol = photoColumns == targetCols
                MinisFilterChip(
                    modifier = Modifier.weight(1f),
                    selected = isCurrentCol,
                    onClick = {
                        val idealDp = GridCalculations.idealPhotoCellSizeForColumns(targetCols, screenWidthDp, photoSpacingDp, density)
                            .coerceIn(minPhotoDp, maxPhotoDp)
                        preferences.setPhotoGridSize(idealDp)
                    },
                    label = { Text("$targetCols", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 12.sp) },
                    shape = CircleShape,
                )
            }
        }
        SettingsSliderRow(
            title = stringResource(R.string.settings_photos_tile_size),
            valueText = "${currentPhotoSize.roundToInt()} dp · $photoColumns",
            value = currentPhotoSize,
            valueRange = minPhotoDp..maxPhotoDp,
            onValueChange = { preferences.setPhotoGridSize(it) },
        )
    }
    if (showAlbumsTileSize) {
        SectionHeader(stringResource(R.string.settings_albums_tile_size))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .padding(vertical = 6.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(14.dp),
        ) {
            Row(modifier = Modifier.fillMaxSize().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val sampleAlbums = listOf(
                    Triple(stringResource(R.string.album_sample_camera), listOf(colorScheme.primaryContainer, colorScheme.primary.copy(alpha = 0.35f)), colorScheme.onPrimaryContainer),
                    Triple(stringResource(R.string.album_sample_screenshots), listOf(colorScheme.secondaryContainer, colorScheme.secondary.copy(alpha = 0.3f)), colorScheme.onSecondaryContainer),
                    Triple(stringResource(R.string.album_sample_downloads), listOf(colorScheme.tertiaryContainer, colorScheme.tertiary.copy(alpha = 0.35f)), colorScheme.onTertiaryContainer),
                    Triple(stringResource(R.string.album_sample_wallpapers), listOf(colorScheme.surfaceVariant, colorScheme.surfaceVariant.copy(alpha = 0.6f)), colorScheme.onSurfaceVariant),
                )
                for (i in 0 until minOf(albumColumns, sampleAlbums.size)) {
                    val (albumName, albumGrad, albumTint) = sampleAlbums[i]
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f, matchHeightConstraintsFirst = true)
                                .clip(RoundedCornerShape(settings.cornerStyle.dp.dp))
                                .background(Brush.linearGradient(albumGrad)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Outlined.Folder, null, tint = albumTint.copy(alpha = 0.5f), modifier = Modifier.size(16.dp))
                        }
                        Text(albumName, style = MaterialTheme.typography.labelSmall, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 2, 3, 4).forEach { targetCols ->
                val isCurrentCol = albumColumns == targetCols
                MinisFilterChip(
                    modifier = Modifier.weight(1f),
                    selected = isCurrentCol,
                    onClick = {
                        val idealDp = GridCalculations.idealAlbumCellSizeForColumns(targetCols, screenWidthDp, settings.gridSpacing.dp.toFloat(), density)
                            .coerceIn(minAlbumDp, maxAlbumDp)
                        preferences.setAlbumGridSize(idealDp)
                    },
                    label = { Text("$targetCols", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 12.sp) },
                    shape = CircleShape,
                )
            }
        }
        SettingsSliderRow(
            title = stringResource(R.string.settings_albums_tile_size),
            valueText = "${currentAlbumSize.roundToInt()} dp · $albumColumns",
            value = currentAlbumSize,
            valueRange = minAlbumDp..maxAlbumDp,
            onValueChange = { preferences.setAlbumGridSize(it) },
        )
    }
}

private data class PrivacySearchMatches(
    val showAppLock: Boolean,
    val showHideVault: Boolean,
    val showStorageAccess: Boolean,
    val showSilentVault: Boolean,
    val showManageMedia: Boolean,
    val showVaultBio: Boolean,
    val showConfirmDelete: Boolean,
    val showDeleteMode: Boolean,
    val showSystemTrash: Boolean,
    val showSecureSharing: Boolean,
) {
    val hasAny: Boolean
        get() = showAppLock || showHideVault || showStorageAccess || showSilentVault || showManageMedia ||
            showVaultBio || showConfirmDelete || showDeleteMode || showSystemTrash || showSecureSharing
}

@Composable
private fun rememberPrivacySearchMatches(
    settings: SettingsState,
    privacySectionMatch: Boolean,
    matches: (Array<out String>) -> Boolean,
): PrivacySearchMatches {
    val showAppLock = privacySectionMatch || matches(
        arrayOf(
            stringResource(R.string.settings_app_lock_title),
            stringResource(R.string.settings_app_lock_desc),
            stringResource(R.string.settings_change_pin),
            stringResource(R.string.settings_biometric_unlock_title),
            stringResource(R.string.settings_biometric_unlock_desc),
        )
    )
    val showHideVault = privacySectionMatch || matches(
        arrayOf(
            stringResource(R.string.settings_hide_vault_title),
            stringResource(R.string.settings_hide_vault_desc),
        )
    )
    val showStorageAccess = Build.VERSION.SDK_INT <= 29 && (
        privacySectionMatch || matches(
            arrayOf(
                stringResource(R.string.settings_storage_access_title),
                stringResource(R.string.settings_storage_access_desc_granted),
                stringResource(R.string.settings_storage_access_desc_prompt),
            )
        )
    )
    val showSilentVault = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && settings.vaultHideFromStorage && (
        privacySectionMatch || matches(
            arrayOf(
                stringResource(R.string.settings_silent_vault_title),
                stringResource(R.string.settings_silent_vault_desc_granted),
                stringResource(R.string.settings_silent_vault_desc_prompt),
            )
        )
    )
    val showManageMedia = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (
        privacySectionMatch || matches(
            arrayOf(
                stringResource(R.string.settings_manage_media_title),
                stringResource(R.string.settings_manage_media_desc_granted),
                stringResource(R.string.settings_manage_media_desc_prompt),
                "delete", "permission",
            )
        )
    )
    val showVaultBio = privacySectionMatch || matches(
        arrayOf(
            stringResource(R.string.settings_vault_biometric_title),
            stringResource(R.string.settings_vault_biometric_desc),
        )
    )
    val showConfirmDelete = privacySectionMatch || matches(
        arrayOf(
            stringResource(R.string.settings_confirm_delete_title),
            stringResource(R.string.settings_confirm_delete_desc),
        )
    )
    val showDeleteMode = privacySectionMatch || matches(
        arrayOf(
            stringResource(R.string.settings_delete_mode_title),
            stringResource(R.string.settings_delete_mode_desc),
            stringResource(R.string.settings_delete_mode_trash),
            stringResource(R.string.settings_delete_mode_permanent),
            stringResource(R.string.settings_delete_mode_always_ask),
        )
    )
    val showSystemTrash = Build.VERSION.SDK_INT >= 30 && (
        privacySectionMatch || matches(
            arrayOf(
                stringResource(R.string.settings_system_trash_title),
                stringResource(R.string.settings_system_trash_desc),
            )
        )
    )
    val showSecureSharing = privacySectionMatch || matches(
        arrayOf(
            stringResource(R.string.settings_secure_sharing_title),
            stringResource(settings.secureSharingMode.getTitleRes()),
            stringResource(settings.secureSharingMode.getDescriptionRes()),
        )
    )
    return PrivacySearchMatches(
        showAppLock = showAppLock,
        showHideVault = showHideVault,
        showStorageAccess = showStorageAccess,
        showSilentVault = showSilentVault,
        showManageMedia = showManageMedia,
        showVaultBio = showVaultBio,
        showConfirmDelete = showConfirmDelete,
        showDeleteMode = showDeleteMode,
        showSystemTrash = showSystemTrash,
        showSecureSharing = showSecureSharing,
    )
}

@Composable
private fun SettingsPrivacySecurityContent(
    settings: SettingsState,
    preferences: SettingsPreferences,
    matches: PrivacySearchMatches,
    hasStorageAccess: Boolean,
    hasAllFiles: Boolean,
    hasManageMedia: Boolean,
    onOpenSetPin: () -> Unit,
    onOpenDisablePin: () -> Unit,
    onOpenChangePin: () -> Unit,
    onOpenDeleteMode: () -> Unit,
    onOpenSecureSharing: () -> Unit,
) {
    val context = LocalContext.current

    if (matches.showAppLock) {
        SettingsToggle(
            title = stringResource(R.string.settings_app_lock_title),
            subtitle = stringResource(R.string.settings_app_lock_desc),
            checked = settings.appLockEnabled && settings.hasPin,
            onCheckedChange = { isChecked ->
                if (isChecked) {
                    if (settings.hasPin) preferences.setAppLockEnabled(true) else onOpenSetPin()
                } else {
                    if (settings.hasPin) onOpenDisablePin() else preferences.setAppLockEnabled(false)
                }
            },
        )
        if (settings.hasPin) {
            SettingsAction(
                title = stringResource(R.string.settings_change_pin),
                onClick = onOpenChangePin,
            )
            if (isBiometricHardwareAvailable(context)) {
                SettingsToggle(
                    title = stringResource(R.string.settings_biometric_unlock_title),
                    subtitle = stringResource(R.string.settings_biometric_unlock_desc),
                    checked = settings.appLockBiometricsEnabled,
                    onCheckedChange = { preferences.setAppLockBiometricsEnabled(it) },
                )
            }
        }
    }

    if (matches.showHideVault) {
        SettingsToggle(
            title = stringResource(R.string.settings_hide_vault_title),
            subtitle = stringResource(R.string.settings_hide_vault_desc),
            checked = settings.vaultHideFromStorage,
            onCheckedChange = { preferences.setVaultHideFromStorage(it) },
        )
    }

    if (matches.showVaultBio) {
        SettingsToggle(
            title = stringResource(R.string.settings_vault_biometric_title),
            subtitle = stringResource(R.string.settings_vault_biometric_desc),
            checked = settings.biometricLockEnabled,
            onCheckedChange = { enable ->
                if (enable) {
                    preferences.setBiometricLockEnabled(true)
                } else {
                    val keyguard = context.getSystemService(android.app.KeyguardManager::class.java)
                    if (keyguard == null || !keyguard.isDeviceSecure) {
                        preferences.setBiometricLockEnabled(false)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val builder = android.hardware.biometrics.BiometricPrompt.Builder(context)
                            .setTitle(context.getString(R.string.vault_unlock_title))
                            .setSubtitle(context.getString(R.string.settings_vault_biometric_title))
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            builder.setAllowedAuthenticators(
                                android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                    android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                    android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                            )
                        } else {
                            @Suppress("DEPRECATION")
                            builder.setDeviceCredentialAllowed(true)
                        }
                        runCatching {
                            builder.build().authenticate(
                                android.os.CancellationSignal(),
                                context.mainExecutor,
                                object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                                    override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult?) {
                                        preferences.setBiometricLockEnabled(false)
                                    }
                                }
                            )
                        }
                    } else {
                        Toast.makeText(context, R.string.vault_unlock_subtitle, Toast.LENGTH_SHORT).show()
                    }
                }
            },
        )
    }

    if (matches.showStorageAccess) {
        PermissionRow(
            title = stringResource(R.string.settings_storage_access_title),
            subtitle = if (hasStorageAccess) stringResource(R.string.settings_storage_access_desc_granted)
            else stringResource(R.string.settings_storage_access_desc_prompt),
            granted = hasStorageAccess,
            buttonText = stringResource(R.string.settings_storage_access_button),
            onGrant = {
                val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                runCatching { context.startActivity(intent) }
            },
        )
    }

    if (matches.showSilentVault) {
        PermissionRow(
            title = stringResource(R.string.settings_silent_vault_title),
            subtitle = if (hasAllFiles) stringResource(R.string.settings_silent_vault_desc_granted)
            else stringResource(R.string.settings_silent_vault_desc_prompt),
            granted = hasAllFiles,
            buttonText = stringResource(R.string.action_grant),
            onGrant = {
                val intent = Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                runCatching { context.startActivity(intent) }.onFailure {
                    runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
                }
            },
        )
    }

    if (matches.showManageMedia) {
        PermissionRow(
            title = stringResource(R.string.settings_manage_media_title),
            subtitle = if (hasManageMedia) stringResource(R.string.settings_manage_media_desc_granted)
            else stringResource(R.string.settings_manage_media_desc_prompt),
            granted = hasManageMedia,
            buttonText = stringResource(R.string.action_grant),
            onGrant = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val intent = Intent(android.provider.Settings.ACTION_REQUEST_MANAGE_MEDIA).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    runCatching { context.startActivity(intent) }.onFailure {
                        runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_REQUEST_MANAGE_MEDIA)) }
                    }
                }
            },
        )
    }

    if (matches.showConfirmDelete) {
        SettingsToggle(
            title = stringResource(R.string.settings_confirm_delete_title),
            subtitle = stringResource(R.string.settings_confirm_delete_desc),
            checked = settings.confirmDelete,
            onCheckedChange = { preferences.setConfirmDelete(it) },
        )
    }

    if (matches.showDeleteMode) {
        val deleteModeLabel = stringResource(
            when (settings.deleteMode) {
                DeleteMode.TRASH -> R.string.settings_delete_mode_trash
                DeleteMode.PERMANENT -> R.string.settings_delete_mode_permanent
                DeleteMode.ALWAYS_ASK -> R.string.settings_delete_mode_always_ask
            }
        )
        SettingsAction(
            title = stringResource(R.string.settings_delete_mode_title),
            value = deleteModeLabel,
            subtitle = stringResource(R.string.settings_delete_mode_desc),
            onClick = onOpenDeleteMode,
        )
    }

    if (matches.showSystemTrash) {
        SettingsToggle(
            title = stringResource(R.string.settings_system_trash_title),
            subtitle = stringResource(R.string.settings_system_trash_desc),
            checked = settings.useSystemTrash,
            onCheckedChange = { preferences.setUseSystemTrash(it) },
        )
    }

    if (matches.showSecureSharing) {
        SettingsAction(
            title = stringResource(R.string.settings_secure_sharing_title),
            value = stringResource(settings.secureSharingMode.getTitleRes()),
            subtitle = stringResource(settings.secureSharingMode.getDescriptionRes()),
            accentValue = settings.secureSharingMode != SecureSharingMode.OFF,
            onClick = onOpenSecureSharing,
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    buttonText: String,
    onGrant: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (granted) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                }
            }
        } else {
            Button(
                onClick = onGrant,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(buttonText, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

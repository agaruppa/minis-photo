package io.github.agaruppa.minisphoto.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Чтение палитры темы Minis Launcher (SPEC-IRIS §7.1–7.2).
 *
 * Контракт: `content://io.github.agaruppa.minislauncher.theme/v1/theme`, одна строка,
 * 11 колонок (`preset, dark, background, surface, surfaceVariant, primary, onPrimary,
 * cardContainer, textColor, textColorMode, updatedAt`) в текущем поколении и 8 колонок
 * в старом (`bg, surface, surfaceVariant, accent, onPrimary, text, muted, dark`).
 * Читаем терпимо: `query` без проекции, значения ищем по карте алиасов §7.2.
 *
 * Провайдер необязательный: нет лончера / нет разрешения / мусор в строке — возвращаем
 * `null`, приложение красится фолбэком (`MinisPalette.fallback`). Ни одно исключение наружу
 * не выходит.
 */
object MinisPaletteProvider {

    const val AUTHORITY = "io.github.agaruppa.minislauncher.theme"

    val ROOT_URI: Uri = Uri.parse("content://$AUTHORITY")
    val THEME_URI: Uri = Uri.parse("content://$AUTHORITY/v1/theme")

    /** Кэш живёт 12 часов. */
    private const val TTL_MS = 12 * 60 * 60 * 1000L

    private const val PREFS = "minis_palette"
    private const val KEY_JSON = "palette_json"
    private const val KEY_AT = "palette_at"
    private const val TAG = "MinisPalette"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _palette = MutableStateFlow<MinisPalette?>(null)

    /** Текущая палитра для Compose: `null` — палитры нет, тема как раньше. */
    val palette: StateFlow<MinisPalette?> = _palette.asStateFlow()

    @Volatile
    private var installed = false

    @Volatile
    private var observer: ContentObserver? = null

    /** Принудительно спросить провайдера и обновить кэш. `null` — палитры нет. */
    fun refresh(context: Context): MinisPalette? {
        val app = context.applicationContext
        val result = query(app)
        val prefs = prefs(app)
        val now = System.currentTimeMillis()
        if (result.answered) {
            if (result.palette != null) {
                prefs.edit()
                    .putString(KEY_JSON, result.palette.encode())
                    .putLong(KEY_AT, now)
                    .apply()
                _palette.value = result.palette
                return result.palette
            }
            // Провайдер ответил «палитры нет по дизайну» (preset = system) — кэш можно стереть.
            // Пустой/нечитаемый ответ приходит как answered = false и кэш не трогает (см. query).
            prefs.edit().remove(KEY_JSON).putLong(KEY_AT, now).apply()
            _palette.value = null
            return null
        }
        // Лончера нет / провайдер молчит: старый кэш не выбрасываем, но время проверки пишем.
        prefs.edit().putLong(KEY_AT, now).apply()
        val cached = MinisPalette.decode(prefs.getString(KEY_JSON, null))
        _palette.value = cached
        return cached
    }

    /**
     * Подписка на изменения темы в лончере (один ContentObserver на `ROOT_URI` с
     * `notifyForDescendants = true`, который покрывает `v1/theme` без двойного срабатывания).
     */
    @Synchronized
    fun observe(context: Context, onChange: () -> Unit) {
        val app = context.applicationContext
        if (observer != null) return
        val handler = Handler(Looper.getMainLooper())
        val notify = onChange
        val obs = object : ContentObserver(handler) {
            private fun handle() {
                prefs(app).edit().putLong(KEY_AT, 0L).apply()
                scope.launch {
                    runCatching { refresh(app) }
                    runCatching { notify() }
                }
            }

            override fun onChange(selfChange: Boolean) = handle()
            override fun onChange(selfChange: Boolean, uri: Uri?) = handle()
        }
        val ok = runCatching {
            app.contentResolver.registerContentObserver(ROOT_URI, true, obs)
        }.isSuccess
        if (ok) observer = obs else Log.w(TAG, "ContentObserver не зарегистрирован")
    }

    /**
     * Самолечение подписки (например, из `MainActivity.onResume`): если лончер был установлен
     * позже старта процесса или регистрация упала при холодном старте, повторяем `observe`
     * и обновляем палитру при протухании кэша.
     */
    fun ensureObservedAndRefresh(context: Context) {
        val app = context.applicationContext
        if (observer == null) {
            observe(app) { }
        }
        val at = prefs(app).getLong(KEY_AT, 0L)
        if (!isFresh(at) || observer == null) {
            scope.launch { runCatching { refresh(app) } }
        }
    }

    /**
     * Вызывается из `Application.onCreate`: кладёт кэш в [palette] сразу (холодный старт
     * не ждёт провайдера), вешает [observe] и в IO обновляет палитру, если кэш протух.
     */
    fun install(context: Context) {
        val app = context.applicationContext
        if (installed) return
        installed = true
        val prefs = prefs(app)
        _palette.value = MinisPalette.decode(prefs.getString(KEY_JSON, null))
        observe(app) { }
        val at = prefs.getLong(KEY_AT, 0L)
        if (!isFresh(at)) scope.launch { runCatching { refresh(app) } }
    }

    // ------------------------------------------------------------------ чтение провайдера

    private class QueryResult(val palette: MinisPalette?, val answered: Boolean)

    private fun query(context: Context): QueryResult {
        val cursor: Cursor? = try {
            context.contentResolver.query(THEME_URI, null, null, null, null)
        } catch (e: SecurityException) {
            Log.w(TAG, "провайдер темы недоступен: ${e.message}")
            null
        } catch (e: Exception) {
            Log.w(TAG, "провайдер темы не ответил: ${e.message}")
            null
        }
        if (cursor == null) return QueryResult(null, false)

        return try {
            cursor.use { c ->
                // Пустой курсор — не «палитры нет по дизайну», а нечитаемый ответ: кэш не трогаем.
                if (!c.moveToFirst()) return QueryResult(null, false)

                fun column(name: String): Int = c.getColumnIndex(name)

                fun str(vararg names: String): String? {
                    for (n in names) {
                        val i = column(n)
                        if (i >= 0 && !c.isNull(i)) {
                            val v = runCatching { c.getString(i) }.getOrNull()
                            if (!v.isNullOrBlank()) return v
                        }
                    }
                    return null
                }

                fun color(vararg names: String): Color? {
                    for (n in names) {
                        val i = column(n)
                        if (i < 0 || c.isNull(i)) continue
                        MinisPalette.parseColor(runCatching { c.getString(i) }.getOrNull())?.let { return it }
                        runCatching { c.getInt(i) }.getOrNull()?.let { return Color(it) }
                    }
                    return null
                }

                fun hasColumn(name: String): Boolean = column(name) >= 0

                // preset/theme_id = system → палитры нет по дизайну (§7.1), кэш можно стереть.
                // Пустой preset — нечитаемый ответ: отвечаем answered = false, прежний кэш остаётся.
                if (hasColumn("preset") || hasColumn("theme_id")) {
                    val preset = str("preset", "theme_id")?.trim()?.lowercase()
                    if (preset == "system") return QueryResult(null, true)
                    if (preset.isNullOrEmpty()) return QueryResult(null, false)
                }

                // Нет обязательной колонки цвета — строка не разобрана, кэш не трогаем.
                val background = color("bg", "background", "background_color")
                    ?: return QueryResult(null, false)

                val darkRaw = str("dark")
                val dark: Boolean = when {
                    darkRaw == null -> MinisPalette.luminance(background) < 0.5f
                    darkRaw.equals("true", true) -> true
                    darkRaw.equals("false", true) -> false
                    else -> (darkRaw.toIntOrNull() ?: 0) != 0
                }

                val surface = color("surface") ?: background
                val surfaceVariant = color("surfaceVariant", "surface_variant") ?: surface
                val cardContainer = color("cardContainer", "card_container") ?: surface
                val accent = color("accent", "primary", "accent_color")
                    ?: MinisPalette.fallback(dark).accent
                val onAccent = color("onPrimary", "on_primary")
                    ?: MinisPalette.fallback(dark).onAccent
                val text = color("text", "onSurface", "on_surface", "textColor")
                    ?: MinisPalette.fallback(dark).text
                val muted = color("muted", "textMuted")
                    ?: MinisPalette.blend(text, background, 0.30f)

                QueryResult(
                    MinisPalette(
                        background = background,
                        surface = surface,
                        surfaceVariant = surfaceVariant,
                        cardContainer = cardContainer,
                        accent = accent,
                        onAccent = onAccent,
                        text = text,
                        muted = muted,
                        isDark = dark,
                    ),
                    answered = true,
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "строка темы не разобрана: ${e.message}")
            QueryResult(null, false)
        }
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun isFresh(at: Long): Boolean {
        if (at <= 0L) return false
        val age = System.currentTimeMillis() - at
        return age in 0 until TTL_MS
    }
}

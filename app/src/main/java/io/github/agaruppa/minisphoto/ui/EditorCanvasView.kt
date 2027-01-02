package io.github.agaruppa.minisphoto.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Rect
import android.graphics.Shader
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class EditorTool { ADJUST, CROP, TRANSFORM, RESIZE, DRAW, SHAPE, TEXT, PIXELATE, BLUR }
enum class BrushEffect { PIXELATE, BLUR, COLOR }
enum class ShapeType { NONE, RECTANGLE, OVAL, ARROW, LINE }

data class BrushPoint(val x: Float, val y: Float)
data class BrushStroke(
    val effect: BrushEffect,
    val radius: Float,
    val strength: Int,
    val points: MutableList<BrushPoint> = mutableListOf(),
    val color: Int = android.graphics.Color.RED,
    val shape: ShapeType = ShapeType.NONE,
    val filled: Boolean = false
)

private val nextTextOverlayId = java.util.concurrent.atomic.AtomicLong(1L)

data class TextOverlay(
    val id: Long = nextTextOverlayId.getAndIncrement(),
    var text: String = "",
    var x: Float = 0.5f,
    var y: Float = 0.5f,
    var color: Int = android.graphics.Color.WHITE,
    var bgColor: Int = android.graphics.Color.argb(160, 0, 0, 0),
    var textSizeRatio: Float = 0.05f,
    var rotationDeg: Float = 0f
)

private enum class TextGesture { NONE, DRAG, RESIZE, ROTATE }

/** One undo step of the annotation layer (brush strokes + text overlays). */
private data class AnnotationSnapshot(
    val strokes: List<BrushStroke>,
    val overlays: List<TextOverlay>
)

private const val ROTATION_HANDLE_GAP_DP = 30f
private const val ROTATION_SNAP_DEG = 5f
private const val TEXT_SIZE_MIN = 0.02f
private const val TEXT_SIZE_MAX = 0.24f
private const val MAX_STROKE_HISTORY = 40
private const val MIN_ERASER_RADIUS = 0.012f

class EditorSession {
    val crop = RectF(0f, 0f, 1f, 1f)
    val strokes = mutableListOf<BrushStroke>()
    val textOverlays = mutableListOf<TextOverlay>()
}

class EditorCanvasView(context: Context) : View(context) {
    val session = EditorSession()
    var tool = EditorTool.ADJUST; set(value) { if (field != value) { openTextEditId = null; field = value; invalidate() } }
    var brushRadius = .06f
    var brushColor = android.graphics.Color.RED
    var currentShapeType: ShapeType = ShapeType.RECTANGLE; set(value) { field = value; invalidate() }
    var shapeFilled: Boolean = false; set(value) { field = value; invalidate() }
    var effectStrength = 18; set(value) { if (field != value) { field = value; rebuildEffects() } }
    var erasing = false
    var selectedTextId: Long? = null; set(value) { if (field != value) { openTextEditId = null; field = value; invalidate() } }
    var onTextSelected: ((TextOverlay?) -> Unit)? = null
    var onTextTransformed: ((TextOverlay) -> Unit)? = null
    var onCropChanged: ((Boolean) -> Unit)? = null
    private var lastErasePoint: BrushPoint? = null
    private var eraseDirtyEffects = false
    private var isDraggingText = false
    private var draggedTextOverlay: TextOverlay? = null
    private var textGesture = TextGesture.NONE
    private var textDragOffsetX = 0f
    private var textDragOffsetY = 0f
    private var resizeStartSize = 0f
    private var resizeStartDist = 1f
    private var rotateOffsetDeg = 0f
    private var isTwoFingerTextGesture = false
    private var twoFingerStartSpan = 1f
    private var twoFingerStartAngle = 0f
    private var twoFingerStartSize = 0.05f
    private var twoFingerStartRotation = 0f
    private var twoFingerStartOverlayX = 0.5f
    private var twoFingerStartOverlayY = 0.5f
    private var twoFingerStartMidPoint = BrushPoint(0.5f, 0.5f)
    var colorFilter: android.graphics.ColorFilter? = null; set(value) { field = value; invalidate() }
    var vignetteStrength: Float = 0f; set(value) { field = value; invalidate() }
    var comparingOriginal: Boolean = false; set(value) { field = value; invalidate() }
    var originalBitmap: Bitmap? = null; set(value) { field = value; if (comparingOriginal) invalidate() }
    private var bitmap: Bitmap? = null
    private var composite: Bitmap? = null
    private var pixelated: Bitmap? = null
    private var blurred: Bitmap? = null
    private val destination = RectF()
    private var activeStroke: BrushStroke? = null
    private val undoHistory = mutableListOf<AnnotationSnapshot>()
    private val redoHistory = mutableListOf<AnnotationSnapshot>()
    private var eraserCursor: BrushPoint? = null
    private var eraseGesturePushed = false
    private var textGesturePushed = false
    /** Overlay whose attribute edit currently owns the top undo step (see [pushTextEditHistory]). */
    private var openTextEditId: Long? = null
    private var cropHandle = -1
    private var lastCropPoint = BrushPoint(0f, 0f)
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    var straightenAngle: Float = 0f; set(value) { field = value; invalidate() }
    var perspectiveH: Float = 0f; set(value) { field = value; invalidate() }
    var perspectiveV: Float = 0f; set(value) { field = value; invalidate() }
    var isStraightening: Boolean = false; set(value) { field = value; invalidate() }

    var userZoom: Float = 1f; private set
    var userPanX: Float = 0f; private set
    var userPanY: Float = 0f; private set
    var onZoomChanged: ((Float) -> Unit)? = null

    val canUndo: Boolean get() = undoHistory.isNotEmpty()
    val canRedo: Boolean get() = redoHistory.isNotEmpty()
    var onHistoryChanged: ((canUndo: Boolean, canRedo: Boolean) -> Unit)? = null

    private fun notifyHistoryChanged() {
        onHistoryChanged?.invoke(canUndo, canRedo)
    }

    /** Snapshots the annotation layer so the next mutation can be undone. */
    private fun pushHistory() {
        undoHistory.add(currentSnapshot())
        if (undoHistory.size > MAX_STROKE_HISTORY) undoHistory.removeAt(0)
        redoHistory.clear()
        openTextEditId = null
        notifyHistoryChanged()
    }

    /**
     * Pushes one undo step for a text attribute edit. Consecutive edits of the same overlay
     * (dragging the size slider, cycling the background) collapse into that single step until
     * any other history action closes it.
     */
    private fun pushTextEditHistory(overlayId: Long) {
        if (openTextEditId == overlayId) return
        pushHistory()
        openTextEditId = overlayId
    }

    // BrushStroke.points and TextOverlay fields are mutable and mutated in place, so snapshots
    // must hold deep copies: a shallow toList() kept sharing the live objects and undo restored
    // the already-mutated state.
    private fun currentSnapshot() = AnnotationSnapshot(
        session.strokes.map { it.copy(points = it.points.toMutableList()) },
        session.textOverlays.map { it.copy() }
    )

    private fun restoreStrokes(snapshot: AnnotationSnapshot) {
        openTextEditId = null
        session.strokes.clear()
        session.strokes.addAll(snapshot.strokes.map { it.copy(points = it.points.toMutableList()) })
        session.textOverlays.clear()
        session.textOverlays.addAll(snapshot.overlays.map { it.copy() })
        val restoredSelected = session.textOverlays.find { it.id == selectedTextId }
        if (restoredSelected == null) {
            selectedTextId = null
            onTextSelected?.invoke(null)
        } else {
            onTextSelected?.invoke(restoredSelected.copy())
        }
        rebuildComposite()
        rebuildEffects()
        invalidate()
        notifyHistoryChanged()
    }

    private var lastMidX: Float? = null
    private var lastMidY: Float? = null
    private var isTwoFingerGesture = false

    fun resetZoom() {
        openTextEditId = null
        userZoom = 1f
        userPanX = 0f
        userPanY = 0f
        onZoomChanged?.invoke(1f)
        invalidate()
    }

    private fun clampPan() {
        val maxPanX = ((width * userZoom - width) / 2f).coerceAtLeast(0f)
        val maxPanY = ((height * userZoom - height) / 2f).coerceAtLeast(0f)
        userPanX = userPanX.coerceIn(-maxPanX, maxPanX)
        userPanY = userPanY.coerceIn(-maxPanY, maxPanY)
    }

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val oldZoom = userZoom
            userZoom = (userZoom * detector.scaleFactor).coerceIn(1f, 5f)
            if (userZoom <= 1.02f) {
                userZoom = 1f
                userPanX = 0f
                userPanY = 0f
            } else {
                val cx = width / 2f
                val cy = height / 2f
                val focalX = detector.focusX
                val focalY = detector.focusY
                val zoomChange = userZoom / oldZoom
                userPanX += (focalX - cx) * (1f - zoomChange)
                userPanY += (focalY - cy) * (1f - zoomChange)
            }
            clampPan()
            onZoomChanged?.invoke(userZoom)
            invalidate()
            return true
        }
    })

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (tool == EditorTool.TEXT) {
                val point = viewToNormalized(e.x, e.y, clampToVisible = false)
                val viewX = destination.left + (point.x - visibleLeft()) / visibleWidth() * destination.width()
                val viewY = destination.top + (point.y - visibleTop()) / visibleHeight() * destination.height()
                val density = resources.displayMetrics.density
                val invZoom = 1f / userZoom.coerceAtLeast(1f)
                val selected = session.textOverlays.find { it.id == selectedTextId }
                if (selected != null) {
                    val (_, halfH) = overlayHalfExtents(selected)
                    val local = overlayLocalPoint(selected, viewX, viewY)
                    val slop = 26f * density * invZoom
                    val rotHandleLocalY = -halfH - ROTATION_HANDLE_GAP_DP * density * invZoom
                    if (hypot(local.first, local.second - rotHandleLocalY) <= slop ||
                        overlayContainsPoint(selected, viewX, viewY, slop)) {
                        return false
                    }
                }
                if (session.textOverlays.any { overlayContainsPoint(it, viewX, viewY, 16f * density * invZoom) }) {
                    return false
                }
            }
            if (userZoom > 1.05f) {
                resetZoom()
            } else {
                userZoom = 2.5f
                val cx = width / 2f
                val cy = height / 2f
                userPanX = (cx - e.x) * 1.5f
                userPanY = (cy - e.y) * 1.5f
                clampPan()
                onZoomChanged?.invoke(userZoom)
                invalidate()
            }
            return true
        }
    })

    fun setSource(value: Bitmap?) {
        if (bitmap === value) return
        bitmap = value
        rebuildComposite()
        rebuildEffects()
        invalidate()
        notifyHistoryChanged()
    }

    fun clearBitmaps() {
        session.strokes.clear()
        session.textOverlays.clear()
        selectedTextId = null
        openTextEditId = null
        undoHistory.clear()
        redoHistory.clear()
        eraserCursor = null
        pixelated?.recycle(); pixelated = null
        blurred?.recycle(); blurred = null
        composite?.takeIf { it !== bitmap }?.recycle(); composite = null
        bitmap = null
        notifyHistoryChanged()
        onCropChanged?.invoke(hasCustomCrop())
    }

    var lockedAspect: Float? = null

    fun resetCrop() {
        lockedAspect = null
        session.crop.set(0f, 0f, 1f, 1f)
        onCropChanged?.invoke(false)
        invalidate()
    }

    fun hasCustomCrop(): Boolean {
        return session.crop.left > 0.001f ||
            session.crop.top > 0.001f ||
            session.crop.right < 0.999f ||
            session.crop.bottom < 0.999f
    }

    fun setCropAspect(aspect: Float?) {
        lockedAspect = aspect?.takeIf { it > 0f }
        val targetAspect = lockedAspect ?: run {
            invalidate()
            return
        }
        val source = bitmap ?: return
        val normalizedAspect = targetAspect * source.height / source.width
        val centerX = session.crop.centerX()
        val centerY = session.crop.centerY()
        var width = session.crop.width()
        var height = width / normalizedAspect
        if (height > 1f) {
            height = 1f
            width = height * normalizedAspect
        }
        if (width > 1f) {
            width = 1f
            height = width / normalizedAspect
        }
        val left = (centerX - width / 2f).coerceIn(0f, (1f - width).coerceAtLeast(0f))
        val top = (centerY - height / 2f).coerceIn(0f, (1f - height).coerceAtLeast(0f))
        session.crop.set(left, top, left + width, top + height)
        keepCropInBounds()
        onCropChanged?.invoke(hasCustomCrop())
        invalidate()
    }

    fun undoStroke() {
        if (undoHistory.isEmpty()) return
        redoHistory.add(currentSnapshot())
        if (redoHistory.size > MAX_STROKE_HISTORY) redoHistory.removeAt(0)
        restoreStrokes(undoHistory.removeAt(undoHistory.lastIndex))
    }
    fun redoStroke() {
        if (redoHistory.isEmpty()) return
        undoHistory.add(currentSnapshot())
        if (undoHistory.size > MAX_STROKE_HISTORY) undoHistory.removeAt(0)
        restoreStrokes(redoHistory.removeAt(redoHistory.lastIndex))
    }
    fun clearStrokes() {
        if (session.strokes.isEmpty() && session.textOverlays.isEmpty()) return
        pushHistory()
        session.strokes.clear()
        session.textOverlays.clear()
        if (selectedTextId != null) {
            selectedTextId = null
            onTextSelected?.invoke(null)
        }
        rebuildComposite()
        rebuildEffects()
        invalidate()
        notifyHistoryChanged()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (comparingOriginal) {
            val orig = originalBitmap ?: bitmap ?: return
            fitRect(orig, destination, cropped = false)
            canvas.save()
            if (userZoom > 1f || userPanX != 0f || userPanY != 0f) {
                canvas.translate(userPanX, userPanY)
                canvas.scale(userZoom, userZoom, width / 2f, height / 2f)
            }
            imagePaint.colorFilter = null
            canvas.drawBitmap(orig, null, destination, imagePaint)
            canvas.restore()
            return
        }
        val source = composite ?: bitmap ?: return
        fitRect(source, destination, cropped = tool != EditorTool.CROP)

        canvas.save()
        if (userZoom > 1f || userPanX != 0f || userPanY != 0f) {
            canvas.translate(userPanX, userPanY)
            canvas.scale(userZoom, userZoom, width / 2f, height / 2f)
        }

        val hasGeometryTransform = straightenAngle != 0f || perspectiveH != 0f || perspectiveV != 0f
        if (hasGeometryTransform) {
            canvas.save()
            canvas.clipRect(destination)
            if (perspectiveH != 0f || perspectiveV != 0f) {
                canvas.concat(buildPerspectiveMatrix(destination, perspectiveH, perspectiveV))
            }
            if (straightenAngle != 0f) {
                val rad = Math.toRadians(kotlin.math.abs(straightenAngle).toDouble())
                val r = destination.width() / destination.height().coerceAtLeast(1f)
                val maxR = maxOf(r, 1f / r)
                val scale = (Math.cos(rad) + Math.sin(rad) * maxR).toFloat()
                canvas.rotate(straightenAngle, destination.centerX(), destination.centerY())
                canvas.scale(scale, scale, destination.centerX(), destination.centerY())
            }
        }

        imagePaint.colorFilter = colorFilter
        canvas.drawBitmap(source, sourcePixelRect(source), destination, imagePaint)
        imagePaint.colorFilter = null

        if (vignetteStrength > 0.005f) {
            drawEditorVignette(canvas, destination, vignetteStrength)
        }

        canvas.save(); canvas.clipRect(destination)
        activeStroke?.let { drawStroke(canvas, it) }
        drawTextOverlays(canvas)
        eraserCursor?.let { drawEraserCursor(canvas, it) }
        canvas.restore()

        if (tool == EditorTool.TEXT) {
            session.textOverlays.find { it.id == selectedTextId }?.let { drawTextSelectionChrome(canvas, it) }
        }

        if (hasGeometryTransform) {
            canvas.restore()
        }

        if (tool == EditorTool.CROP) drawCrop(canvas)

        if (isStraightening) {
            drawStraightenGrid(canvas)
        }

        canvas.restore()
    }

    private fun drawStraightenGrid(canvas: Canvas) {
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(130, 255, 255, 255)
            strokeWidth = 1.5f
        }
        val cols = 6
        val rows = 6
        val stepX = destination.width() / cols
        val stepY = destination.height() / rows
        for (i in 1 until cols) {
            val x = destination.left + i * stepX
            canvas.drawLine(x, destination.top, x, destination.bottom, gridPaint)
        }
        for (i in 1 until rows) {
            val y = destination.top + i * stepY
            canvas.drawLine(destination.left, y, destination.right, y, gridPaint)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(160, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRect(destination, borderPaint)
    }

    private fun drawStroke(canvas: Canvas, stroke: BrushStroke) {
        val visW = visibleWidth().coerceAtLeast(1e-4f)
        val visH = visibleHeight().coerceAtLeast(1e-4f)
        val scaledWidth = (stroke.radius / visW) * destination.width()
        if (stroke.shape != ShapeType.NONE && stroke.points.size >= 2) {
            val p1 = stroke.points.first()
            val p2 = stroke.points.last()
            val x1 = destination.left + (p1.x - visibleLeft()) / visW * destination.width()
            val y1 = destination.top + (p1.y - visibleTop()) / visH * destination.height()
            val x2 = destination.left + (p2.x - visibleLeft()) / visW * destination.width()
            val y2 = destination.top + (p2.y - visibleTop()) / visH * destination.height()
            renderShape(canvas, stroke, x1, y1, x2, y2, scaledWidth)
            return
        }
        val path = Path()
        stroke.points.forEachIndexed { index, point ->
            val vx = destination.left + (point.x - visibleLeft()) / visW * destination.width()
            val vy = destination.top + (point.y - visibleTop()) / visH * destination.height()
            if (index == 0) {
                path.moveTo(vx, vy)
                if (stroke.points.size == 1) path.lineTo(vx + 0.1f, vy + 0.1f)
            } else {
                path.lineTo(vx, vy)
            }
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = scaledWidth
            if (stroke.effect == BrushEffect.COLOR) {
                color = stroke.color
            } else {
                val effectBmp = if (stroke.effect == BrushEffect.PIXELATE) pixelated ?: return else blurred ?: return
                val srcRect = RectF(
                    visibleLeft() * effectBmp.width,
                    visibleTop() * effectBmp.height,
                    (visibleLeft() + visW) * effectBmp.width,
                    (visibleTop() + visH) * effectBmp.height,
                )
                val shaderMatrix = Matrix().apply {
                    setRectToRect(srcRect, destination, Matrix.ScaleToFit.FILL)
                }
                shader = BitmapShader(effectBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(shaderMatrix)
                }
            }
        }
        canvas.drawPath(path, strokePaint)
    }

    private fun drawEraserCursor(canvas: Canvas, point: BrushPoint) {
        val (vx, vy) = normToView(point)
        val radius = eraserRadiusPx()
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * resources.displayMetrics.density
            color = Color.WHITE
        }
        val outline = Paint(ring).apply {
            strokeWidth = 5f * resources.displayMetrics.density
            color = Color.argb(120, 0, 0, 0)
        }
        canvas.drawCircle(vx, vy, radius, outline)
        canvas.drawCircle(vx, vy, radius, ring)
    }

    private fun eraserRadiusPx(): Float =
        brushRadius.coerceAtLeast(MIN_ERASER_RADIUS) * destination.width()

    private fun normToView(point: BrushPoint): Pair<Float, Float> =
        (destination.left + (point.x - visibleLeft()) / visibleWidth() * destination.width()) to
            (destination.top + (point.y - visibleTop()) / visibleHeight() * destination.height())

    private fun viewToNorm(vx: Float, vy: Float): BrushPoint {
        val dw = destination.width()
        val dh = destination.height()
        if (dw <= 1e-3f || dh <= 1e-3f) return BrushPoint(0.5f, 0.5f)
        return BrushPoint(
            visibleLeft() + (vx - destination.left) / dw * visibleWidth(),
            visibleTop() + (vy - destination.top) / dh * visibleHeight()
        )
    }

    private fun textOverlayPaint(overlay: TextOverlay): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = overlay.color
        val minPx = (destination.width() * 0.008f).coerceAtLeast(4f)
        textSize = overlayPxSize(overlay).coerceAtLeast(minPx)
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    private fun overlayPxSize(overlay: TextOverlay): Float = (overlay.textSizeRatio / visibleWidth()) * destination.width()

    private fun overlayCenterView(overlay: TextOverlay): Pair<Float, Float> =
        (destination.left + (overlay.x - visibleLeft()) / visibleWidth() * destination.width()) to
            (destination.top + (overlay.y - visibleTop()) / visibleHeight() * destination.height())

    private fun overlayHalfExtents(overlay: TextOverlay): Pair<Float, Float> {
        val paint = textOverlayPaint(overlay)
        val bounds = Rect()
        paint.getTextBounds(overlay.text, 0, overlay.text.length, bounds)
        val pxSize = paint.textSize
        val bodyH = textOverlayBodyHeight(paint, bounds)
        val halfW = bounds.width() / 2f + pxSize * 0.4f
        val halfH = maxOf(bodyH / 2f, paint.fontMetrics.descent) + pxSize * 0.3f
        return halfW to halfH
    }

    private fun textOverlayBodyHeight(paint: Paint, bounds: Rect): Float {
        val capBounds = Rect()
        paint.getTextBounds("H", 0, 1, capBounds)
        val capH = capBounds.height().toFloat()
        val inkTop = -bounds.top.toFloat()
        return if (capH <= 0f) inkTop else minOf(inkTop, capH)
    }

    private fun overlayLocalPoint(overlay: TextOverlay, viewX: Float, viewY: Float): Pair<Float, Float> {
        val center = overlayCenterView(overlay)
        val dx = viewX - center.first
        val dy = viewY - center.second
        if (overlay.rotationDeg == 0f) return dx to dy
        val rad = Math.toRadians(-overlay.rotationDeg.toDouble())
        val cos = Math.cos(rad).toFloat()
        val sin = Math.sin(rad).toFloat()
        return (dx * cos - dy * sin) to (dx * sin + dy * cos)
    }

    private fun overlayContainsPoint(overlay: TextOverlay, viewX: Float, viewY: Float, pad: Float): Boolean {
        val local = overlayLocalPoint(overlay, viewX, viewY)
        val (halfW, halfH) = overlayHalfExtents(overlay)
        return kotlin.math.abs(local.first) <= halfW + pad && kotlin.math.abs(local.second) <= halfH + pad
    }

    private fun normalizeAngle(deg: Float): Float = ((deg + 180f) % 360f + 360f) % 360f - 180f

    private fun drawTextOverlays(canvas: Canvas) {
        if (session.textOverlays.isEmpty()) return
        session.textOverlays.forEach { overlay ->
            val (vx, vy) = overlayCenterView(overlay)
            val textPaint = textOverlayPaint(overlay)
            val bounds = Rect()
            textPaint.getTextBounds(overlay.text, 0, overlay.text.length, bounds)
            val pxSize = textPaint.textSize
            val bodyH = textOverlayBodyHeight(textPaint, bounds)
            val paddingX = pxSize * 0.4f
            val paddingY = pxSize * 0.3f
            val halfW = bounds.width() / 2f + paddingX
            val halfH = maxOf(bodyH / 2f, textPaint.fontMetrics.descent) + paddingY
            val bgRect = RectF(vx - halfW, vy - halfH, vx + halfW, vy + halfH)
            canvas.save()
            canvas.rotate(overlay.rotationDeg, vx, vy)
            if (overlay.bgColor != 0) {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = overlay.bgColor
                    style = Paint.Style.FILL
                }
                canvas.drawRoundRect(bgRect, pxSize * 0.25f, pxSize * 0.25f, bgPaint)
            }
            val textY = vy + bodyH / 2f
            val drawX = vx + (textPaint.measureText(overlay.text) / 2f - (bounds.left + bounds.right) / 2f)
            canvas.drawText(overlay.text, drawX, textY, textPaint)
            canvas.restore()
        }
    }

    private fun drawTextSelectionChrome(canvas: Canvas, overlay: TextOverlay) {
        val (vx, vy) = overlayCenterView(overlay)
        val textPaint = textOverlayPaint(overlay)
        val bounds = Rect()
        textPaint.getTextBounds(overlay.text, 0, overlay.text.length, bounds)
        val pxSize = textPaint.textSize
        val bodyH = textOverlayBodyHeight(textPaint, bounds)
        val halfW = bounds.width() / 2f + pxSize * 0.4f
        val halfH = maxOf(bodyH / 2f, textPaint.fontMetrics.descent) + pxSize * 0.3f
        val density = resources.displayMetrics.density
        val invZoom = 1f / userZoom.coerceAtLeast(1f)
        val handleR = 7f * density * invZoom
        val rotHandleR = 9f * density * invZoom
        val gap = ROTATION_HANDLE_GAP_DP * density * invZoom

        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * density * invZoom
        }
        val handleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val handleStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 0, 0, 0)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * density * invZoom
        }
        val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 0, 0, 0)
            style = Paint.Style.STROKE
            strokeWidth = 2f * density * invZoom
            strokeCap = Paint.Cap.ROUND
        }

        canvas.save()
        canvas.rotate(overlay.rotationDeg, vx, vy)
        val cornerRadius = pxSize * 0.25f
        canvas.drawRoundRect(RectF(vx - halfW, vy - halfH, vx + halfW, vy + halfH), cornerRadius, cornerRadius, framePaint)

        val rotY = vy - halfH - gap
        canvas.drawLine(vx, vy - halfH, vx, rotY, framePaint)
        canvas.drawCircle(vx, rotY, rotHandleR, handleFill)
        canvas.drawCircle(vx, rotY, rotHandleR, handleStroke)
        val arcR = rotHandleR * 0.55f
        canvas.drawArc(RectF(vx - arcR, rotY - arcR, vx + arcR, rotY + arcR), -60f, 300f, false, glyphPaint)

        listOf(-halfW to -halfH, halfW to -halfH, halfW to halfH, -halfW to halfH).forEach { (dx, dy) ->
            canvas.drawCircle(vx + dx, vy + dy, handleR, handleFill)
            canvas.drawCircle(vx + dx, vy + dy, handleR, handleStroke)
        }
        canvas.restore()
    }

    fun addTextOverlay(text: String, color: Int, bgColor: Int, sizeRatio: Float): TextOverlay {
        val scaledRatio = (sizeRatio * visibleWidth()).coerceIn(TEXT_SIZE_MIN * 0.25f, TEXT_SIZE_MAX)
        val overlay = TextOverlay(
            text = text,
            x = visibleLeft() + visibleWidth() / 2f,
            y = visibleTop() + visibleHeight() / 2f,
            color = color,
            bgColor = bgColor,
            textSizeRatio = scaledRatio
        )
        pushHistory()
        session.textOverlays.add(overlay)
        selectedTextId = overlay.id
        invalidate()
        return overlay
    }

    fun updateSelectedText(text: String, color: Int, bgColor: Int, sizeRatio: Float) {
        val overlay = session.textOverlays.find { it.id == selectedTextId } ?: return
        if (overlay.text == text && overlay.color == color && overlay.bgColor == bgColor &&
            overlay.textSizeRatio == sizeRatio) return
        pushTextEditHistory(overlay.id)
        overlay.text = text
        overlay.color = color
        overlay.bgColor = bgColor
        overlay.textSizeRatio = sizeRatio
        invalidate()
    }

    fun setSelectedTextRotation(deg: Float) {
        val overlay = session.textOverlays.find { it.id == selectedTextId } ?: return
        val normalized = normalizeAngle(deg)
        if (overlay.rotationDeg == normalized) return
        pushTextEditHistory(overlay.id)
        overlay.rotationDeg = normalized
        invalidate()
    }

    fun removeSelectedText() {
        if (session.textOverlays.none { it.id == selectedTextId }) return
        pushHistory()
        session.textOverlays.removeAll { it.id == selectedTextId }
        selectedTextId = null
        invalidate()
    }

    fun clearTextOverlays() {
        openTextEditId = null
        session.textOverlays.clear()
        selectedTextId = null
        invalidate()
    }

    private fun drawCrop(canvas: Canvas) {
        val cropRect = cropViewRect()
        val dimPaint = Paint().apply { color = Color.argb(160, 0, 0, 0) }
        canvas.drawRect(destination.left, destination.top, destination.right, cropRect.top, dimPaint)
        canvas.drawRect(destination.left, cropRect.bottom, destination.right, destination.bottom, dimPaint)
        canvas.drawRect(destination.left, cropRect.top, cropRect.left, cropRect.bottom, dimPaint)
        canvas.drawRect(cropRect.right, cropRect.top, destination.right, cropRect.bottom, dimPaint)

        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 3f }
        canvas.drawRect(cropRect, framePaint)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 255, 255, 255); strokeWidth = 1.5f }
        val thirdW = cropRect.width() / 3f; val thirdH = cropRect.height() / 3f
        canvas.drawLine(cropRect.left + thirdW, cropRect.top, cropRect.left + thirdW, cropRect.bottom, gridPaint)
        canvas.drawLine(cropRect.left + thirdW * 2, cropRect.top, cropRect.left + thirdW * 2, cropRect.bottom, gridPaint)
        canvas.drawLine(cropRect.left, cropRect.top + thirdH, cropRect.right, cropRect.top + thirdH, gridPaint)
        canvas.drawLine(cropRect.left, cropRect.top + thirdH * 2, cropRect.right, cropRect.top + thirdH * 2, gridPaint)

        val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        val handleSize = 14f
        listOf(cropRect.left to cropRect.top, cropRect.right to cropRect.top,
            cropRect.right to cropRect.bottom, cropRect.left to cropRect.bottom).forEach { (hx, hy) ->
            canvas.drawCircle(hx, hy, handleSize, handlePaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (tool != EditorTool.ADJUST && tool != EditorTool.CROP && tool != EditorTool.PIXELATE &&
            tool != EditorTool.BLUR && tool != EditorTool.DRAW && tool != EditorTool.SHAPE && tool != EditorTool.TEXT
        ) return super.onTouchEvent(event)

        gestureDetector.onTouchEvent(event)

        val pointers = event.pointerCount
        val selectedTextForTwoFinger = if (tool == EditorTool.TEXT) {
            session.textOverlays.find { it.id == selectedTextId }
        } else null

        if (pointers >= 2) {
            if (activeStroke != null) {
                activeStroke = null
                invalidate()
            }
            if (isDraggingText) {
                isDraggingText = false
                draggedTextOverlay = null
            }
            textGesture = TextGesture.NONE

            if (selectedTextForTwoFinger != null) {
                val x0 = event.getX(0)
                val y0 = event.getY(0)
                val x1 = event.getX(1)
                val y1 = event.getY(1)
                val midX = (x0 + x1) / 2f
                val midY = (y0 + y1) / 2f
                val span = hypot(x1 - x0, y1 - y0).coerceAtLeast(1f)
                val angle = Math.toDegrees(atan2((y1 - y0).toDouble(), (x1 - x0).toDouble())).toFloat()
                val midPoint = viewToNormalized(midX, midY, clampToVisible = false)

                if (!isTwoFingerTextGesture) {
                    isTwoFingerTextGesture = true
                    textGesturePushed = false
                    twoFingerStartSpan = span
                    twoFingerStartAngle = angle
                    twoFingerStartSize = selectedTextForTwoFinger.textSizeRatio
                    twoFingerStartRotation = selectedTextForTwoFinger.rotationDeg
                    twoFingerStartOverlayX = selectedTextForTwoFinger.x
                    twoFingerStartOverlayY = selectedTextForTwoFinger.y
                    twoFingerStartMidPoint = midPoint
                } else {
                    val scaleRatio = span / twoFingerStartSpan.coerceAtLeast(1f)
                    val newSize = (twoFingerStartSize * scaleRatio).coerceIn(TEXT_SIZE_MIN, TEXT_SIZE_MAX)
                    var newAngle = normalizeAngle(twoFingerStartRotation + (angle - twoFingerStartAngle))
                    val snapped = (newAngle / 90f).roundToInt() * 90f
                    if (kotlin.math.abs(newAngle - snapped) <= ROTATION_SNAP_DEG) {
                        newAngle = normalizeAngle(snapped)
                    }
                    val newX = (twoFingerStartOverlayX + (midPoint.x - twoFingerStartMidPoint.x)).coerceIn(0.02f, 0.98f)
                    val newY = (twoFingerStartOverlayY + (midPoint.y - twoFingerStartMidPoint.y)).coerceIn(0.02f, 0.98f)
                    if (newSize != selectedTextForTwoFinger.textSizeRatio ||
                        newAngle != selectedTextForTwoFinger.rotationDeg ||
                        newX != selectedTextForTwoFinger.x || newY != selectedTextForTwoFinger.y
                    ) {
                        if (!textGesturePushed) {
                            // One undo step for the whole pinch/rotate gesture.
                            pushHistory()
                            textGesturePushed = true
                        }
                        selectedTextForTwoFinger.textSizeRatio = newSize
                        selectedTextForTwoFinger.rotationDeg = newAngle
                        selectedTextForTwoFinger.x = newX
                        selectedTextForTwoFinger.y = newY
                        invalidate()
                        onTextTransformed?.invoke(selectedTextForTwoFinger)
                    }
                }
                isTwoFingerGesture = true
                return true
            }

            scaleDetector.onTouchEvent(event)
            val midX = (event.getX(0) + event.getX(1)) / 2f
            val midY = (event.getY(0) + event.getY(1)) / 2f
            if (isTwoFingerGesture && lastMidX != null && lastMidY != null) {
                userPanX += (midX - lastMidX!!)
                userPanY += (midY - lastMidY!!)
                clampPan()
                invalidate()
            }
            lastMidX = midX
            lastMidY = midY
            isTwoFingerGesture = true
            return true
        }

        if (!isTwoFingerTextGesture) {
            scaleDetector.onTouchEvent(event)
        }

        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            if (isTwoFingerTextGesture) {
                session.textOverlays.find { it.id == selectedTextId }?.let { onTextTransformed?.invoke(it) }
            }
            lastMidX = null
            lastMidY = null
            isTwoFingerGesture = false
            isTwoFingerTextGesture = false
        }

        if (isTwoFingerGesture) {
            return true
        }

        val cx = width / 2f
        val cy = height / 2f
        val unpannedX = event.x - userPanX
        val unpannedY = event.y - userPanY
        val canvasX = cx + (unpannedX - cx) / userZoom
        val canvasY = cy + (unpannedY - cy) / userZoom

        if (event.action == MotionEvent.ACTION_DOWN && tool != EditorTool.TEXT) {
            val touchSlop = if (tool == EditorTool.CROP) 48f * resources.displayMetrics.density else 0f
            val extendedDest = RectF(destination).apply { inset(-touchSlop, -touchSlop) }
            if (!extendedDest.contains(canvasX, canvasY)) return true
        }

        val point = viewToNormalized(event.x, event.y, clampToVisible = tool != EditorTool.TEXT)
        when (tool) {
            EditorTool.CROP -> handleCropTouch(event, point, canvasX, canvasY)
            EditorTool.PIXELATE, EditorTool.BLUR, EditorTool.DRAW -> handleBrushTouch(event, point)
            EditorTool.SHAPE -> handleShapeTouch(event, point)
            EditorTool.TEXT -> handleTextTouch(event, point)
            else -> {}
        }
        return true
    }

    private fun handleBrushTouch(event: MotionEvent, point: BrushPoint) {
        if (erasing) {
            handleEraseTouch(event, point)
            return
        }
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                val effect = when (tool) {
                    EditorTool.PIXELATE -> BrushEffect.PIXELATE
                    EditorTool.BLUR -> BrushEffect.BLUR
                    else -> BrushEffect.COLOR
                }
                activeStroke = BrushStroke(
                    effect = effect,
                    radius = brushRadius,
                    strength = effectStrength,
                    points = mutableListOf(point),
                    color = brushColor
                )
            }
            MotionEvent.ACTION_MOVE -> activeStroke?.points?.add(point)
            MotionEvent.ACTION_UP -> activeStroke?.let {
                pushHistory()
                session.strokes.add(it)
                notifyHistoryChanged()
            }.also {
                activeStroke = null; rebuildComposite(); rebuildEffects()
            }
            MotionEvent.ACTION_CANCEL -> {
                activeStroke = null
            }
        }
        invalidate()
    }

    private fun handleShapeTouch(event: MotionEvent, point: BrushPoint) {
        if (erasing) {
            handleEraseTouch(event, point)
            return
        }
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                activeStroke = BrushStroke(
                    effect = BrushEffect.COLOR,
                    radius = brushRadius,
                    strength = 0,
                    points = mutableListOf(point, point),
                    color = brushColor,
                    shape = currentShapeType,
                    filled = shapeFilled
                )
            }
            MotionEvent.ACTION_MOVE -> {
                val stroke = activeStroke ?: return
                if (stroke.points.size >= 2) {
                    stroke.points[1] = point
                } else {
                    stroke.points.add(point)
                }
            }
            MotionEvent.ACTION_UP -> {
                val stroke = activeStroke
                if (stroke != null && stroke.points.size >= 2) {
                    val p1 = stroke.points.first()
                    val p2 = stroke.points.last()
                    if (hypot(p2.x - p1.x, p2.y - p1.y) > 0.006f) {
                        pushHistory()
                        session.strokes.add(stroke)
                        notifyHistoryChanged()
                    }
                }
                activeStroke = null
                rebuildComposite()
            }
            MotionEvent.ACTION_CANCEL -> {
                activeStroke = null
            }
        }
        invalidate()
    }

    private fun handleEraseTouch(event: MotionEvent, point: BrushPoint) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                eraseGesturePushed = false
                eraseDirtyEffects = false
                lastErasePoint = point
                eraserCursor = point
                eraseAt(point)
            }
            MotionEvent.ACTION_MOVE -> {
                eraserCursor = point
                val prev = lastErasePoint
                if (prev != null && destination.width() > 1f) {
                    val (x0, y0) = normToView(prev)
                    val (x1, y1) = normToView(point)
                    val distPx = hypot(x1 - x0, y1 - y0)
                    val stepPx = (eraserRadiusPx() * 0.5f).coerceAtLeast(4f)
                    val steps = (distPx / stepPx).toInt().coerceIn(1, 32)
                    for (s in 1..steps) {
                        val t = s.toFloat() / steps
                        val interp = BrushPoint(prev.x + (point.x - prev.x) * t, prev.y + (point.y - prev.y) * t)
                        eraseAt(interp)
                    }
                } else {
                    eraseAt(point)
                }
                lastErasePoint = point
            }
            else -> {
                eraserCursor = null
                lastErasePoint = null
                eraseGesturePushed = false
                if (eraseDirtyEffects) {
                    eraseDirtyEffects = false
                    rebuildEffects()
                }
                invalidate()
            }
        }
    }

    /**
     * Erases everything under the eraser circle: freehand strokes (brush, blur, pixelate) are cut
     * into the pieces that survive, shapes are removed as a whole when the eraser touches them.
     */
    private fun eraseAt(point: BrushPoint) {
        if (destination.width() <= 1e-3f || destination.height() <= 1e-3f) return
        if (session.strokes.isEmpty() && session.textOverlays.isEmpty()) {
            invalidate()
            return
        }
        val radiusPx = eraserRadiusPx()
        val (cx, cy) = normToView(point)
        var changed = false
        val result = ArrayList<BrushStroke>(session.strokes.size + 2)
        session.strokes.forEach { stroke ->
            val pieces = eraseFromStroke(stroke, point, cx, cy, radiusPx)
            if (pieces == null) {
                result.add(stroke)
            } else {
                changed = true
                result.addAll(pieces)
            }
        }
        val removedOverlays = if (session.textOverlays.isEmpty()) emptyList()
        else session.textOverlays.filter { overlayContainsPoint(it, cx, cy, radiusPx) }
        if (removedOverlays.isNotEmpty()) {
            changed = true
            if (removedOverlays.any { it.id == selectedTextId }) {
                selectedTextId = null
                onTextSelected?.invoke(null)
            }
        }
        if (changed) {
            if (!eraseGesturePushed) {
                pushHistory()
                eraseGesturePushed = true
            }
            session.strokes.clear()
            session.strokes.addAll(result)
            if (removedOverlays.isNotEmpty()) {
                val removedIds = removedOverlays.map { it.id }.toSet()
                session.textOverlays.removeAll { it.id in removedIds }
            }
            rebuildComposite()
            eraseDirtyEffects = true
            notifyHistoryChanged()
        }
        invalidate()
    }

    /** null = the stroke is untouched by the eraser, otherwise the strokes that remain. */
    private fun eraseFromStroke(
        stroke: BrushStroke,
        point: BrushPoint,
        cx: Float,
        cy: Float,
        radiusPx: Float
    ): List<BrushStroke>? {
        val visW = visibleWidth().coerceAtLeast(1e-4f)
        if (stroke.shape != ShapeType.NONE) {
            val threshold = (radiusPx / destination.width()) * visW + stroke.radius * 0.5f
            return if (isPointNearStrokeOrShape(point, stroke, threshold)) emptyList() else null
        }
        val strokeHalfPx = (stroke.radius / visW) * destination.width() * 0.5f
        return cutStrokeByCircle(stroke, cx, cy, radiusPx + strokeHalfPx)
    }

    /**
     * Splits a freehand stroke along the eraser circle. Points and segments outside the circle are
     * kept as separate strokes, the covered part is dropped, and degenerate sub-pixel dots are pruned.
     */
    private fun cutStrokeByCircle(
        stroke: BrushStroke,
        cx: Float,
        cy: Float,
        radiusPx: Float
    ): List<BrushStroke>? {
        val pts = stroke.points
        if (pts.isEmpty()) return null
        val view = pts.map { normToView(it) }
        val r2 = radiusPx * radiusPx
        fun dist2(p: Pair<Float, Float>): Float {
            val dx = p.first - cx
            val dy = p.second - cy
            return dx * dx + dy * dy
        }
        if (pts.size == 1) return if (dist2(view[0]) <= r2) emptyList() else null

        var modified = false
        val pieces = ArrayList<MutableList<BrushPoint>>()
        var current: MutableList<BrushPoint>? = null
        fun closePiece() {
            current?.let { piece ->
                if (piece.size >= 2) {
                    var lenPx = 0f
                    for (k in 0 until piece.size - 1) {
                        val p0 = normToView(piece[k])
                        val p1 = normToView(piece[k + 1])
                        lenPx += hypot(p1.first - p0.first, p1.second - p0.second)
                        if (lenPx >= 1.5f) break
                    }
                    if (lenPx >= 1.5f) pieces.add(piece)
                }
            }
            current = null
        }
        for (i in 0 until pts.size - 1) {
            val a = view[i]
            val b = view[i + 1]
            val inA = dist2(a) <= r2
            val inB = dist2(b) <= r2
            if (inA && inB) {
                modified = true
                closePiece()
                continue
            }
            val dx = b.first - a.first
            val dy = b.second - a.second
            val fx = a.first - cx
            val fy = a.second - cy
            val qa = dx * dx + dy * dy
            val qb = 2f * (fx * dx + fy * dy)
            val qc = fx * fx + fy * fy - r2
            var t0 = 0f
            var t1 = 0f
            var hasCross = false
            if (qa > 1e-4f) {
                val disc = qb * qb - 4f * qa * qc
                if (disc >= 0f) {
                    val sq = kotlin.math.sqrt(disc)
                    t0 = (-qb - sq) / (2f * qa)
                    t1 = (-qb + sq) / (2f * qa)
                    hasCross = t0 < t1 && t1 > 0f && t0 < 1f
                }
            }
            if (!inA && !inB && !hasCross) {
                if (current == null) current = mutableListOf(pts[i])
                current!!.add(pts[i + 1])
                continue
            }
            modified = true
            fun pointAt(t: Float): BrushPoint = viewToNorm(a.first + dx * t, a.second + dy * t)
            if (!inA) {
                val clampedT0 = t0.coerceIn(0f, 1f)
                if (clampedT0 > 1e-3f) {
                    if (current == null) current = mutableListOf(pts[i])
                    current!!.add(pointAt(clampedT0))
                }
                closePiece()
            } else {
                closePiece()
            }
            if (!inB) {
                val clampedT1 = t1.coerceIn(0f, 1f)
                if (1f - clampedT1 > 1e-3f) {
                    current = mutableListOf(pointAt(clampedT1), pts[i + 1])
                } else {
                    closePiece()
                }
            } else {
                closePiece()
            }
        }
        closePiece()
        if (!modified) return null
        return pieces.map { stroke.copy(points = it) }
    }

    private fun handleTextTouch(event: MotionEvent, point: BrushPoint) {
        val viewX = destination.left + (point.x - visibleLeft()) / visibleWidth() * destination.width()
        val viewY = destination.top + (point.y - visibleTop()) / visibleHeight() * destination.height()
        val density = resources.displayMetrics.density
        val invZoom = 1f / userZoom.coerceAtLeast(1f)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                textGesturePushed = false
                val selected = session.textOverlays.find { it.id == selectedTextId }
                var consumed = false
                if (selected != null) {
                    val center = overlayCenterView(selected)
                    val (halfW, halfH) = overlayHalfExtents(selected)
                    val local = overlayLocalPoint(selected, viewX, viewY)
                    val slop = 26f * density * invZoom
                    val rotHandleLocalY = -halfH - ROTATION_HANDLE_GAP_DP * density * invZoom
                    if (hypot(local.first, local.second - rotHandleLocalY) <= slop) {
                        textGesture = TextGesture.ROTATE
                        val pointerAngle = Math.toDegrees(
                            atan2((viewY - center.second).toDouble(), (viewX - center.first).toDouble())
                        ).toFloat()
                        rotateOffsetDeg = selected.rotationDeg - pointerAngle
                        consumed = true
                    } else if (listOf(-halfW to -halfH, halfW to -halfH, halfW to halfH, -halfW to halfH)
                            .any { (cx, cy) -> hypot(local.first - cx, local.second - cy) <= slop }) {
                        textGesture = TextGesture.RESIZE
                        resizeStartSize = selected.textSizeRatio
                        resizeStartDist = hypot(viewX - center.first, viewY - center.second).coerceAtLeast(4f * density * invZoom)
                        consumed = true
                    } else if (kotlin.math.abs(local.first) <= halfW + 12f * density * invZoom &&
                        kotlin.math.abs(local.second) <= halfH + 12f * density * invZoom) {
                        textGesture = TextGesture.DRAG
                        isDraggingText = true
                        draggedTextOverlay = selected
                        textDragOffsetX = selected.x - point.x
                        textDragOffsetY = selected.y - point.y
                        consumed = true
                    }
                }
                if (!consumed) {
                    val hit = session.textOverlays.findLast { overlay ->
                        overlayContainsPoint(overlay, viewX, viewY, 12f * density * invZoom)
                    }
                    if (hit != null) {
                        selectedTextId = hit.id
                        draggedTextOverlay = hit
                        isDraggingText = true
                        textGesture = TextGesture.DRAG
                        textDragOffsetX = hit.x - point.x
                        textDragOffsetY = hit.y - point.y
                        onTextSelected?.invoke(hit)
                    } else {
                        selectedTextId = null
                        draggedTextOverlay = null
                        isDraggingText = false
                        textGesture = TextGesture.NONE
                        onTextSelected?.invoke(null)
                    }
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val overlay = draggedTextOverlay ?: session.textOverlays.find { it.id == selectedTextId } ?: return
                var newX = overlay.x
                var newY = overlay.y
                var newSize = overlay.textSizeRatio
                var newRotation = overlay.rotationDeg
                when (textGesture) {
                    TextGesture.DRAG -> {
                        newX = (point.x + textDragOffsetX).coerceIn(0.02f, 0.98f)
                        newY = (point.y + textDragOffsetY).coerceIn(0.02f, 0.98f)
                    }
                    TextGesture.RESIZE -> {
                        val center = overlayCenterView(overlay)
                        val dist = hypot(viewX - center.first, viewY - center.second)
                        newSize = (resizeStartSize * (dist / resizeStartDist))
                            .coerceIn(TEXT_SIZE_MIN, TEXT_SIZE_MAX)
                    }
                    TextGesture.ROTATE -> {
                        val center = overlayCenterView(overlay)
                        val pointerAngle = Math.toDegrees(
                            atan2((viewY - center.second).toDouble(), (viewX - center.first).toDouble())
                        ).toFloat()
                        var angle = normalizeAngle(pointerAngle + rotateOffsetDeg)
                        val snapped = (angle / 90f).roundToInt() * 90f
                        if (kotlin.math.abs(angle - snapped) <= ROTATION_SNAP_DEG) angle = normalizeAngle(snapped)
                        newRotation = angle
                    }
                    TextGesture.NONE -> return
                }
                // A wobble that changes nothing must not leave an empty undo step behind.
                if (newX == overlay.x && newY == overlay.y &&
                    newSize == overlay.textSizeRatio && newRotation == overlay.rotationDeg) return
                if (!textGesturePushed) {
                    // One undo step per gesture, taken right before the first real mutation.
                    pushHistory()
                    textGesturePushed = true
                }
                overlay.x = newX
                overlay.y = newY
                overlay.textSizeRatio = newSize
                overlay.rotationDeg = newRotation
                invalidate()
                onTextTransformed?.invoke(overlay)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (textGesture != TextGesture.NONE) {
                    session.textOverlays.find { it.id == selectedTextId }?.let { onTextTransformed?.invoke(it) }
                }
                isDraggingText = false
                draggedTextOverlay = null
                textGesture = TextGesture.NONE
            }
        }
    }

    private fun handleCropTouch(event: MotionEvent, point: BrushPoint, canvasX: Float, canvasY: Float) {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                openTextEditId = null
                val cropRect = cropViewRect()
                val cornersPx = listOf(
                    cropRect.left to cropRect.top,
                    cropRect.right to cropRect.top,
                    cropRect.right to cropRect.bottom,
                    cropRect.left to cropRect.bottom
                )
                val cornerSlopPx = 44f * resources.displayMetrics.density
                val nearestCornerIdx = cornersPx.indices.minByOrNull {
                    hypot(cornersPx[it].first - canvasX, cornersPx[it].second - canvasY)
                } ?: -1

                if (nearestCornerIdx >= 0 && hypot(cornersPx[nearestCornerIdx].first - canvasX, cornersPx[nearestCornerIdx].second - canvasY) <= cornerSlopPx) {
                    cropHandle = nearestCornerIdx
                } else if (cropRect.contains(canvasX, canvasY)) {
                    cropHandle = 4
                } else {
                    cropHandle = -1
                }
                lastCropPoint = point
            }
            MotionEvent.ACTION_MOVE -> {
                val source = bitmap
                if (cropHandle == 4) {
                    val dx = point.x - lastCropPoint.x
                    val dy = point.y - lastCropPoint.y
                    session.crop.offset(dx, dy)
                    keepCropInBounds()
                } else if (lockedAspect != null && source != null) {
                    val normalizedAspect = lockedAspect!! * source.height / source.width
                    when (cropHandle) {
                        0 -> {
                            val rawW = session.crop.right - point.x
                            val rawH = session.crop.bottom - point.y
                            val maxW = session.crop.right.coerceIn(0.08f, 1f)
                            val maxH = session.crop.bottom.coerceIn(0.08f, 1f)
                            val cap = minOf(maxW, maxH * normalizedAspect)
                            val w = maxOf(rawW, rawH * normalizedAspect).coerceIn(minOf(0.08f, cap), cap)
                            val h = w / normalizedAspect
                            session.crop.left = session.crop.right - w
                            session.crop.top = session.crop.bottom - h
                        }
                        1 -> {
                            val rawW = point.x - session.crop.left
                            val rawH = session.crop.bottom - point.y
                            val maxW = (1f - session.crop.left).coerceIn(0.08f, 1f)
                            val maxH = session.crop.bottom.coerceIn(0.08f, 1f)
                            val cap = minOf(maxW, maxH * normalizedAspect)
                            val w = maxOf(rawW, rawH * normalizedAspect).coerceIn(minOf(0.08f, cap), cap)
                            val h = w / normalizedAspect
                            session.crop.right = session.crop.left + w
                            session.crop.top = session.crop.bottom - h
                        }
                        2 -> {
                            val rawW = point.x - session.crop.left
                            val rawH = point.y - session.crop.top
                            val maxW = (1f - session.crop.left).coerceIn(0.08f, 1f)
                            val maxH = (1f - session.crop.top).coerceIn(0.08f, 1f)
                            val cap = minOf(maxW, maxH * normalizedAspect)
                            val w = maxOf(rawW, rawH * normalizedAspect).coerceIn(minOf(0.08f, cap), cap)
                            val h = w / normalizedAspect
                            session.crop.right = session.crop.left + w
                            session.crop.bottom = session.crop.top + h
                        }
                        3 -> {
                            val rawW = session.crop.right - point.x
                            val rawH = point.y - session.crop.top
                            val maxW = session.crop.right.coerceIn(0.08f, 1f)
                            val maxH = (1f - session.crop.top).coerceIn(0.08f, 1f)
                            val cap = minOf(maxW, maxH * normalizedAspect)
                            val w = maxOf(rawW, rawH * normalizedAspect).coerceIn(minOf(0.08f, cap), cap)
                            val h = w / normalizedAspect
                            session.crop.left = session.crop.right - w
                            session.crop.bottom = session.crop.top + h
                        }
                    }
                    normalizeCrop()
                    keepCropInBounds()
                } else {
                    when (cropHandle) {
                        0 -> {
                            session.crop.left = point.x.coerceIn(0f, session.crop.right - 0.08f)
                            session.crop.top = point.y.coerceIn(0f, session.crop.bottom - 0.08f)
                        }
                        1 -> {
                            session.crop.right = point.x.coerceIn(session.crop.left + 0.08f, 1f)
                            session.crop.top = point.y.coerceIn(0f, session.crop.bottom - 0.08f)
                        }
                        2 -> {
                            session.crop.right = point.x.coerceIn(session.crop.left + 0.08f, 1f)
                            session.crop.bottom = point.y.coerceIn(session.crop.top + 0.08f, 1f)
                        }
                        3 -> {
                            session.crop.left = point.x.coerceIn(0f, session.crop.right - 0.08f)
                            session.crop.bottom = point.y.coerceIn(session.crop.top + 0.08f, 1f)
                        }
                    }
                    normalizeCrop()
                    keepCropInBounds()
                }
                lastCropPoint = point
                onCropChanged?.invoke(hasCustomCrop())
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                cropHandle = -1
                onCropChanged?.invoke(hasCustomCrop())
            }
        }
    }

    private fun normalizeCrop() {
        if (session.crop.width() < .08f) session.crop.right = session.crop.left + .08f
        if (session.crop.height() < .08f) session.crop.bottom = session.crop.top + .08f
    }
    private fun keepCropInBounds() {
        if (session.crop.left < 0f) session.crop.offset(-session.crop.left, 0f)
        if (session.crop.top < 0f) session.crop.offset(0f, -session.crop.top)
        if (session.crop.right > 1f) session.crop.offset(1f - session.crop.right, 0f)
        if (session.crop.bottom > 1f) session.crop.offset(0f, 1f - session.crop.bottom)
    }
    private fun cropViewRect() = RectF(destination.left + session.crop.left * destination.width(),
        destination.top + session.crop.top * destination.height(), destination.left + session.crop.right * destination.width(),
        destination.top + session.crop.bottom * destination.height())
    private fun viewToNormalized(x: Float, y: Float, clampToVisible: Boolean = true): BrushPoint {
        val cx = width / 2f
        val cy = height / 2f
        val unpannedX = x - userPanX
        val unpannedY = y - userPanY
        var canvasX = cx + (unpannedX - cx) / userZoom
        var canvasY = cy + (unpannedY - cy) / userZoom

        if (straightenAngle != 0f) {
            val rad = Math.toRadians(kotlin.math.abs(straightenAngle).toDouble())
            val r = destination.width() / destination.height().coerceAtLeast(1f)
            val maxR = maxOf(r, 1f / r)
            val scale = (Math.cos(rad) + Math.sin(rad) * maxR).toFloat()
            val destCx = destination.centerX()
            val destCy = destination.centerY()
            val angleRad = Math.toRadians(straightenAngle.toDouble())
            val cosA = Math.cos(angleRad).toFloat()
            val sinA = Math.sin(angleRad).toFloat()
            val relX = canvasX - destCx
            val relY = canvasY - destCy
            val unrotX = (relX * cosA + relY * sinA) / scale
            val unrotY = (-relX * sinA + relY * cosA) / scale
            canvasX = destCx + unrotX
            canvasY = destCy + unrotY
        }

        return BrushPoint(
            visibleLeft() + (if (clampToVisible) ((canvasX - destination.left) / destination.width()).coerceIn(0f, 1f)
                else (canvasX - destination.left) / destination.width()) * visibleWidth(),
            visibleTop() + (if (clampToVisible) ((canvasY - destination.top) / destination.height()).coerceIn(0f, 1f)
                else (canvasY - destination.top) / destination.height()) * visibleHeight()
        )
    }
    private fun fitRect(source: Bitmap, out: RectF, cropped: Boolean) {
        val sourceWidth = source.width * if (cropped) session.crop.width() else 1f
        val sourceHeight = source.height * if (cropped) session.crop.height() else 1f
        val scale = minOf(width / sourceWidth, height / sourceHeight)
        val w = sourceWidth * scale; val h = sourceHeight * scale
        out.set((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2)
    }
    private fun visibleLeft() = if (tool == EditorTool.CROP) 0f else session.crop.left
    private fun visibleTop() = if (tool == EditorTool.CROP) 0f else session.crop.top
    private fun visibleWidth() = if (tool == EditorTool.CROP) 1f else session.crop.width()
    private fun visibleHeight() = if (tool == EditorTool.CROP) 1f else session.crop.height()
    private fun sourcePixelRectF(source: Bitmap) = RectF(visibleLeft() * source.width, visibleTop() * source.height,
        (visibleLeft() + visibleWidth()) * source.width, (visibleTop() + visibleHeight()) * source.height)
    private fun sourcePixelRect(source: Bitmap): Rect {
        val rect = sourcePixelRectF(source)
        return Rect(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())
    }
    private fun rebuildEffects() {
        val source = composite ?: bitmap ?: return
        if (source.isRecycled) return
        pixelated?.takeIf { it !== source }?.recycle()
        blurred?.takeIf { it !== source }?.recycle()
        val block = effectStrength.coerceAtLeast(2)
        val tinyPixel = Bitmap.createScaledBitmap(source, (source.width / block).coerceAtLeast(1), (source.height / block).coerceAtLeast(1), false)
        val scaledPixel = Bitmap.createScaledBitmap(tinyPixel, source.width, source.height, false)
        if (tinyPixel !== source && tinyPixel !== scaledPixel) tinyPixel.recycle()
        pixelated = scaledPixel
        blurred = createBlurredBitmap(source, effectStrength)
        invalidate()
    }

    private fun rebuildComposite() {
        val source = bitmap ?: return
        if (source.isRecycled) return
        composite?.takeIf { it !== source }?.recycle()
        val copied = source.copy(Bitmap.Config.ARGB_8888, true) ?: return
        session.strokes.forEach { applyStroke(copied, it) }
        composite = copied
    }

    private fun applyStroke(target: Bitmap, stroke: BrushStroke) {
        if (stroke.shape != ShapeType.NONE && stroke.points.size >= 2) {
            val p1 = stroke.points.first()
            val p2 = stroke.points.last()
            val x1 = p1.x * target.width
            val y1 = p1.y * target.height
            val x2 = p2.x * target.width
            val y2 = p2.y * target.height
            val strokeWidth = stroke.radius * target.width
            renderShape(Canvas(target), stroke, x1, y1, x2, y2, strokeWidth)
            return
        }
        if (stroke.effect == BrushEffect.COLOR) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
                strokeWidth = stroke.radius * target.width; color = stroke.color
            }
            val path = Path()
            stroke.points.forEachIndexed { index, point ->
                val x = point.x * target.width; val y = point.y * target.height
                if (index == 0) { path.moveTo(x, y); path.lineTo(x + .1f, y + .1f) } else path.lineTo(x, y)
            }
            Canvas(target).drawPath(path, paint)
            return
        }
        val effect = if (stroke.effect == BrushEffect.PIXELATE) createPixelatedBitmap(target, stroke.strength)
            else createBlurredBitmap(target, stroke.strength)
        val shader = BitmapShader(effect, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            strokeWidth = stroke.radius * target.width; this.shader = shader
        }
        val path = Path()
        stroke.points.forEachIndexed { index, point ->
            val x = point.x * target.width; val y = point.y * target.height
            if (index == 0) { path.moveTo(x, y); path.lineTo(x + .1f, y + .1f) } else path.lineTo(x, y)
        }
        Canvas(target).drawPath(path, paint); effect.recycle()
    }
}

internal fun buildPerspectiveMatrix(
    rect: RectF,
    horizontalDeg: Float,
    verticalDeg: Float,
): Matrix {
    val matrix = Matrix()
    if ((horizontalDeg == 0f && verticalDeg == 0f) || rect.width() <= 1f || rect.height() <= 1f) {
        return matrix
    }
    val cx = rect.centerX()
    val cy = rect.centerY()
    val hw = rect.width() / 2f
    val hh = rect.height() / 2f
    val focal = 2.4f * maxOf(rect.width(), rect.height())

    val yawRad = Math.toRadians(horizontalDeg.coerceIn(-45f, 45f).toDouble())
    val pitchRad = Math.toRadians(verticalDeg.coerceIn(-45f, 45f).toDouble())
    val cosY = Math.cos(yawRad)
    val sinY = Math.sin(yawRad)
    val cosP = Math.cos(pitchRad)
    val sinP = Math.sin(pitchRad)

    // Corners in local coordinates centered at (0, 0): TL, TR, BR, BL (clockwise).
    val localX = floatArrayOf(-hw, hw, hw, -hw)
    val localY = floatArrayOf(-hh, -hh, hh, hh)
    val projX = FloatArray(4)
    val projY = FloatArray(4)

    for (i in 0 until 4) {
        val x0 = localX[i].toDouble()
        val y0 = localY[i].toDouble()
        // Rotate around Y axis (horizontal perspective), then around X axis (vertical perspective).
        val x1 = x0 * cosY
        val z1 = x0 * sinY
        val y2 = y0 * cosP - z1 * sinP
        val z2 = y0 * sinP + z1 * cosP
        val denom = (focal + z2).coerceAtLeast(focal * 0.25)
        val factor = focal / denom
        projX[i] = (x1 * factor).toFloat()
        projY[i] = (y2 * factor).toFloat()
    }

    // Compute exact minimum uniform scale so the warped quad fully covers rect with zero black corners.
    var requiredScale = 1f
    for (i in 0 until 4) {
        val next = (i + 1) % 4
        val ex = projX[next] - projX[i]
        val ey = projY[next] - projY[i]
        val len = hypot(ex, ey).coerceAtLeast(1e-4f)
        // Outward normal for clockwise polygon in screen (Y-down) coordinates is (ey, -ex) / len.
        val nx = ey / len
        val ny = -ex / len
        // Distance from origin to edge along outward normal.
        val edgeDist = (projX[i] * nx + projY[i] * ny)
        val rectSupport = hw * kotlin.math.abs(nx) + hh * kotlin.math.abs(ny)
        if (edgeDist > 1e-3f) {
            requiredScale = maxOf(requiredScale, rectSupport / edgeDist)
        }
    }

    val src = floatArrayOf(
        rect.left, rect.top,
        rect.right, rect.top,
        rect.right, rect.bottom,
        rect.left, rect.bottom,
    )
    val dst = floatArrayOf(
        cx + projX[0] * requiredScale, cy + projY[0] * requiredScale,
        cx + projX[1] * requiredScale, cy + projY[1] * requiredScale,
        cx + projX[2] * requiredScale, cy + projY[2] * requiredScale,
        cx + projX[3] * requiredScale, cy + projY[3] * requiredScale,
    )
    matrix.setPolyToPoly(src, 0, dst, 0, 4)
    return matrix
}

internal fun createPixelatedBitmap(source: Bitmap, strength: Int, fullWidthReference: Float = source.width.toFloat()): Bitmap {
    // Normalize pixel block size to a 1600px preview baseline so 50MP exports keep the exact
    // same visual privacy strength as the editor preview.
    val scale = (fullWidthReference / 1600f).coerceAtLeast(0.5f)
    val block = (strength * scale).toInt().coerceAtLeast(2)
    val tiny = Bitmap.createScaledBitmap(source, (source.width / block).coerceAtLeast(1),
        (source.height / block).coerceAtLeast(1), false)
    val scaled = Bitmap.createScaledBitmap(tiny, source.width, source.height, false)
    if (tiny !== source && tiny !== scaled) tiny.recycle()
    return scaled
}

internal fun createBlurredBitmap(source: Bitmap, strength: Int, fullWidthReference: Float = source.width.toFloat()): Bitmap {
    // Downscale proportionally to fullWidthReference so blur radius represents the same fraction
    // of the image width on 1600px previews and 50MP exports.
    val baseDown = maxOf(3f, fullWidthReference / 533f)
    val width = (source.width / baseDown).toInt().coerceIn(1, source.width)
    val height = (source.height / baseDown).toInt().coerceIn(1, source.height)
    val downscaled = Bitmap.createScaledBitmap(source, width, height, true)
    val small = downscaled.copy(Bitmap.Config.ARGB_8888, true) ?: downscaled
    if (downscaled !== source && downscaled !== small) downscaled.recycle()
    val pixels = IntArray(width * height); small.getPixels(pixels, 0, width, 0, 0, width, height)
    val radius = (strength / 3f).toInt().coerceIn(1, 24)
    repeat(3) { boxBlur(pixels, width, height, radius) }
    small.setPixels(pixels, 0, width, 0, 0, width, height)
    val result = Bitmap.createScaledBitmap(small, source.width, source.height, true)
    if (small !== source && small !== result) small.recycle()
    return result
}

private fun boxBlur(pixels: IntArray, width: Int, height: Int, radius: Int) {
    val source = pixels.copyOf(); val diameter = radius * 2 + 1
    for (y in 0 until height) {
        var a=0; var r=0; var g=0; var b=0
        for (dx in -radius..radius) { val c=source[y*width+dx.coerceIn(0,width-1)]
            a+=c ushr 24; r+=c shr 16 and 255; g+=c shr 8 and 255; b+=c and 255 }
        for (x in 0 until width) {
            pixels[y*width+x]=(a/diameter shl 24) or (r/diameter shl 16) or (g/diameter shl 8) or b/diameter
            val remove=source[y*width+(x-radius).coerceIn(0,width-1)]
            val add=source[y*width+(x+radius+1).coerceIn(0,width-1)]
            a+=(add ushr 24)-(remove ushr 24); r+=(add shr 16 and 255)-(remove shr 16 and 255)
            g+=(add shr 8 and 255)-(remove shr 8 and 255); b+=(add and 255)-(remove and 255)
        }
    }
    val horizontal = pixels.copyOf()
    for (x in 0 until width) {
        var a=0; var r=0; var g=0; var b=0
        for (dy in -radius..radius) { val c=horizontal[dy.coerceIn(0,height-1)*width+x]
            a+=c ushr 24; r+=c shr 16 and 255; g+=c shr 8 and 255; b+=c and 255 }
        for (y in 0 until height) {
            pixels[y*width+x]=(a/diameter shl 24) or (r/diameter shl 16) or (g/diameter shl 8) or b/diameter
            val remove=horizontal[(y-radius).coerceIn(0,height-1)*width+x]
            val add=horizontal[(y+radius+1).coerceIn(0,height-1)*width+x]
            a+=(add ushr 24)-(remove ushr 24); r+=(add shr 16 and 255)-(remove shr 16 and 255)
            g+=(add shr 8 and 255)-(remove shr 8 and 255); b+=(add and 255)-(remove and 255)
        }
    }
}

internal fun renderShape(
    canvas: Canvas,
    stroke: BrushStroke,
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
    strokeWidth: Float
) {
    val isFilled = stroke.filled && (stroke.shape == ShapeType.RECTANGLE || stroke.shape == ShapeType.OVAL)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = stroke.color
        style = if (isFilled) Paint.Style.FILL else Paint.Style.STROKE
        this.strokeWidth = strokeWidth
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    when (stroke.shape) {
        ShapeType.RECTANGLE -> {
            val left = minOf(x1, x2)
            val top = minOf(y1, y2)
            val right = maxOf(x1, x2)
            val bottom = maxOf(y1, y2)
            val rect = RectF(left, top, right, bottom)
            val cornerRadius = (strokeWidth * 1.2f).coerceIn(4f, 32f)
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)
        }
        ShapeType.OVAL -> {
            val left = minOf(x1, x2)
            val top = minOf(y1, y2)
            val right = maxOf(x1, x2)
            val bottom = maxOf(y1, y2)
            val rect = RectF(left, top, right, bottom)
            canvas.drawOval(rect, paint)
        }
        ShapeType.ARROW -> {
            drawArrow(canvas, x1, y1, x2, y2, paint, strokeWidth)
        }
        ShapeType.LINE -> {
            val linePaint = Paint(paint).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(x1, y1, x2, y2, linePaint)
        }
        else -> {}
    }
}

internal fun drawArrow(
    canvas: Canvas,
    x1: Float,
    y1: Float,
    x2: Float,
    y2: Float,
    paint: Paint,
    strokeWidth: Float
) {
    val dx = (x2 - x1).toDouble()
    val dy = (y2 - y1).toDouble()
    val length = kotlin.math.hypot(dx, dy)
    if (length < 2f) return

    val angle = kotlin.math.atan2(dy, dx)
    val maxHead = (length * 0.45).toFloat().coerceAtLeast(2f)
    val minHead = minOf(16f, maxHead)
    val headSize = (strokeWidth * 4f).coerceIn(minHead, maxHead)
    val arrowAngle = Math.toRadians(28.0)

    val tipX = x2
    val tipY = y2

    val shaftEndX = (tipX - (headSize * 0.7f * kotlin.math.cos(angle)).toFloat())
    val shaftEndY = (tipY - (headSize * 0.7f * kotlin.math.sin(angle)).toFloat())

    val linePaint = Paint(paint).apply {
        style = Paint.Style.STROKE
        this.strokeWidth = strokeWidth
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawLine(x1, y1, shaftEndX, shaftEndY, linePaint)

    val wing1X = tipX - headSize * kotlin.math.cos(angle - arrowAngle).toFloat()
    val wing1Y = tipY - headSize * kotlin.math.sin(angle - arrowAngle).toFloat()
    val wing2X = tipX - headSize * kotlin.math.cos(angle + arrowAngle).toFloat()
    val wing2Y = tipY - headSize * kotlin.math.sin(angle + arrowAngle).toFloat()

    val path = Path().apply {
        moveTo(tipX, tipY)
        lineTo(wing1X, wing1Y)
        lineTo(shaftEndX, shaftEndY)
        lineTo(wing2X, wing2Y)
        close()
    }
    val headPaint = Paint(paint).apply {
        style = Paint.Style.FILL_AND_STROKE
        strokeJoin = Paint.Join.ROUND
        this.strokeWidth = (strokeWidth * 0.4f).coerceAtLeast(1f)
    }
    canvas.drawPath(path, headPaint)
}

internal fun isPointNearStrokeOrShape(point: BrushPoint, stroke: BrushStroke, threshold: Float): Boolean {
    if (stroke.shape == ShapeType.NONE) {
        val pts = stroke.points
        if (pts.isEmpty()) return false
        if (pts.size == 1) return hypot(pts[0].x - point.x, pts[0].y - point.y) < threshold
        // Distance to the drawn segments, not only to the recorded points: a fast stroke stores
        // points far apart and the visible line between them must be erasable too.
        for (i in 0 until pts.size - 1) {
            if (distToSegment(point.x, point.y, pts[i].x, pts[i].y, pts[i + 1].x, pts[i + 1].y) < threshold) {
                return true
            }
        }
        return false
    }
    if (stroke.points.size < 2) return false
    val p1 = stroke.points.first()
    val p2 = stroke.points.last()
    val left = minOf(p1.x, p2.x) - threshold
    val right = maxOf(p1.x, p2.x) + threshold
    val top = minOf(p1.y, p2.y) - threshold
    val bottom = maxOf(p1.y, p2.y) + threshold

    if (point.x !in left..right || point.y !in top..bottom) return false

    return when (stroke.shape) {
        ShapeType.RECTANGLE -> {
            if (stroke.filled) {
                true
            } else {
                val minX = minOf(p1.x, p2.x)
                val maxX = maxOf(p1.x, p2.x)
                val minY = minOf(p1.y, p2.y)
                val maxY = maxOf(p1.y, p2.y)
                val nearHoriz = (kotlin.math.abs(point.y - minY) < threshold || kotlin.math.abs(point.y - maxY) < threshold) && point.x in (minX - threshold)..(maxX + threshold)
                val nearVert = (kotlin.math.abs(point.x - minX) < threshold || kotlin.math.abs(point.x - maxX) < threshold) && point.y in (minY - threshold)..(maxY + threshold)
                nearHoriz || nearVert
            }
        }
        ShapeType.OVAL -> {
            val cx = (p1.x + p2.x) / 2f
            val cy = (p1.y + p2.y) / 2f
            val rx = kotlin.math.abs(p2.x - p1.x) / 2f
            val ry = kotlin.math.abs(p2.y - p1.y) / 2f
            if (rx < 0.001f || ry < 0.001f) return false
            val normDist = ((point.x - cx) * (point.x - cx)) / (rx * rx) + ((point.y - cy) * (point.y - cy)) / (ry * ry)
            if (stroke.filled) {
                normDist <= 1.0f
            } else {
                kotlin.math.abs(kotlin.math.sqrt(normDist) - 1.0f) < (threshold / minOf(rx, ry).coerceAtLeast(0.01f))
            }
        }
        ShapeType.ARROW, ShapeType.LINE -> {
            distToSegment(point.x, point.y, p1.x, p1.y, p2.x, p2.y) < threshold
        }
        else -> false
    }
}

private fun distToSegment(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
    val dx = x2 - x1
    val dy = y2 - y1
    val lenSq = dx * dx + dy * dy
    if (lenSq < 1e-6f) return hypot(px - x1, py - y1)
    val t = ((px - x1) * dx + (py - y1) * dy) / lenSq
    val clampedT = t.coerceIn(0f, 1f)
    val projX = x1 + clampedT * dx
    val projY = y1 + clampedT * dy
    return hypot(px - projX, py - projY)
}

package dev.dayatlas.map

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import dev.dayatlas.model.Location
import dev.dayatlas.model.Point
import dev.dayatlas.model.Shape
import kotlin.math.cos
import kotlin.math.hypot

class SavedPlacesCanvas(context: Context, onHit: (MapHit) -> Unit) : MapProvider {
    private val canvas = PinCanvas(context, onHit)
    override val view: View get() = canvas
    override fun show(scene: MapScene) { canvas.scene = scene; canvas.invalidate() }
    override fun focus(point: Point) { canvas.center = point; canvas.invalidate() }
    override fun fit(points: List<Point>) = canvas.fit(points)
    override fun zoom(inward: Boolean) = canvas.zoom(if (inward) 1.45f else 1 / 1.45f, canvas.width / 2f, canvas.height / 2f)

}

private class PinCanvas(context: Context, private val onHit: (MapHit) -> Unit) : View(context) {
    var scene = MapScene()
    var center = Point.Shanghai
    private val density = resources.displayMetrics.density
    private var magnification = 1f
    private val baseScale get() = maxOf(7400f, width / density * 16f)
    private val scale get() = baseScale * magnification
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val artwork = Path()
    private val gesture = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, dx: Float, dy: Float): Boolean {
            if (!pinch.isInProgress) {
                center = point(width / 2f + dx, height / 2f + dy)
                invalidate()
            }
            return true
        }
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            performClick()
            val pin = if (scene.editing) null else scene.pins.lastOrNull {
                hypot(x(it.location.point) - e.x, y(it.location.point) - e.y) < 25 * density
            }
            onHit(MapHit(pin?.location?.point ?: point(e.x, e.y), pin?.id))
            return true
        }
    }).apply { setOnDoubleTapListener(null) }
    private val pinch = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            zoom(detector.scaleFactor, detector.focusX, detector.focusY)
            return true
        }
    })

    init { contentDescription = "Saved places" }

    private fun x(p: Point) = (width / 2 + (p.lng - center.lng) * scale * density * 0.855).toFloat()
    private fun y(p: Point) = (height / 2 - (p.lat - center.lat) * scale * density).toFloat()
    private fun point(x: Float, y: Float) = Point(
        (center.lng + (x - width / 2) / (scale * density * 0.855)).coerceIn(-180.0, 180.0),
        (center.lat - (y - height / 2) / (scale * density)).coerceIn(-85.0, 85.0)
    )

    fun fit(points: List<Point>) {
        if (points.isEmpty()) return
        val west = points.minOf { it.lng }
        val east = points.maxOf { it.lng }
        val north = points.maxOf { it.lat }
        val south = points.minOf { it.lat }
        center = Point((west + east) / 2, (north + south) / 2)
        val horizontal = (width / density - 112).coerceAtLeast(1f) / ((east - west).coerceAtLeast(.002) * .855)
        val vertical = (height / density - 80).coerceAtLeast(1f) / (north - south).coerceAtLeast(.002)
        magnification = minOf(horizontal, vertical).coerceIn(130.0, 50_000.0).toFloat() / baseScale
        invalidate()
    }

    fun zoom(factor: Float, x: Float, y: Float) {
        val anchor = point(x, y)
        magnification = (scale * factor).coerceIn(130f, 100_000f) / baseScale
        val shifted = point(x, y)
        center = Point(
            (center.lng + anchor.lng - shifted.lng).coerceIn(-180.0, 180.0),
            (center.lat + anchor.lat - shifted.lat).coerceIn(-85.0, 85.0)
        )
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        pinch.onTouchEvent(event)
        gesture.onTouchEvent(event)
        return true
    }

    override fun performClick() = super.performClick()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(0xFFF5F5F7.toInt())
        scene.routes.forEach { line(canvas, it.path, Blue, 3.5f) }
        for (pin in scene.pins) {
            area(canvas, pin.location)
            marker(canvas, pin.location.point, Blue, pin.id == scene.selected)
        }
        scene.draft?.let {
            area(canvas, it)
            marker(canvas, it.point, Blue, true)
            it.vertices.forEach { vertex ->
                paint.color = Blue
                canvas.drawCircle(x(vertex), y(vertex), 4 * density, paint)
            }
        }
    }

    private fun marker(canvas: Canvas, p: Point, color: Int, active: Boolean) {
        paint.color = if (active) 0x700066CC else Color.WHITE
        canvas.drawCircle(x(p), y(p), (if (active) 14 else 9) * density, paint)
        paint.color = color
        canvas.drawCircle(x(p), y(p), 7 * density, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(x(p), y(p), 2 * density, paint)
    }

    private fun area(canvas: Canvas, location: Location) {
        val p = location.point
        if (location.shape == Shape.Polygon) {
            line(canvas, location.vertices, 0x380066CC, close = location.vertices.size >= 3, width = if (location.vertices.size >= 3) 0f else 2f)
            line(canvas, location.vertices, Blue, width = 1.5f, close = location.vertices.size >= 3)
        } else if (location.shape == Shape.Circle || location.shape == Shape.Area) {
            val radius = location.radius?.let {
                it / (111_320.0 * cos(Math.toRadians(p.lat))) * scale * density * 0.855
            }?.toFloat() ?: (15 * density)
            paint.color = 0x380066CC
            canvas.drawCircle(x(p), y(p), radius, paint)
            paint.color = Blue
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = density
            canvas.drawCircle(x(p), y(p), radius, paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun line(canvas: Canvas, points: List<Point>, color: Int, width: Float = 0f, close: Boolean = false) {
        if (points.size < 2) return
        artwork.rewind()
        artwork.moveTo(x(points.first()), y(points.first()))
        for (index in 1 until points.size) artwork.lineTo(x(points[index]), y(points[index]))
        if (close) artwork.close()
        paint.color = color
        paint.style = if (width > 0) Paint.Style.STROKE else Paint.Style.FILL
        paint.strokeWidth = width * density
        canvas.drawPath(artwork, paint)
        paint.style = Paint.Style.FILL
    }

}

private const val Blue = 0xFF0066CC.toInt()

package dev.flexdeck.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.widget.FrameLayout
import dev.flexdeck.client.ScreenCare
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class SaverView(context: Context, val style: String) : FrameLayout(context) {
    private val density = resources.displayMetrics.density

    private var status: String = ""

    private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        color = INK
        textAlign = Paint.Align.CENTER
    }
    private val colonPaint = Paint(clockPaint).apply { color = SIGNAL }
    private val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        color = MUTED
        textAlign = Paint.Align.CENTER
        letterSpacing = 0.2f
    }
    private val dustPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
    }

    private val mark: MarkView? = if (style == ScreenCare.STYLE_MARK) MarkView(context) else null
    private val dust = List(DUST) { Mote(Random.nextFloat(), Random.nextFloat(), GLYPHS.random(), Random.nextFloat() * 6.28f) }
    private val startedAt = SystemClock.uptimeMillis()
    private val time = SimpleDateFormat("HH mm", Locale.getDefault())
    private val date = SimpleDateFormat("EEE d MMM", Locale.getDefault())

    private val tick = object : Runnable {
        override fun run() {
            place()
            invalidate()
            postDelayed(this, FRAME_MS)
        }
    }

    init {
        setBackgroundColor(Color.BLACK)
        setWillNotDraw(false)
        mark?.let { addView(it, LayoutParams(LayoutParams.WRAP_CONTENT, (96 * density).toInt())) }
    }

    fun setStatus(text: String) {
        if (text == status) return
        status = text
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        alpha = 0f
        animate().alpha(1f).setDuration(600).start()
        tick.run()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(tick)
        super.onDetachedFromWindow()
    }

    private fun seconds() = (SystemClock.uptimeMillis() - startedAt) / 1000f

    private fun wander(spanX: Float, spanY: Float): Pair<Float, Float> {
        val t = seconds()
        return width / 2f + spanX * sin(t * 0.031f) to height / 2f + spanY * sin(t * 0.047f + 1.3f)
    }

    private fun place() {
        val view = mark ?: return
        if (width == 0 || view.width == 0) return
        val (x, y) = wander((width - view.width) / 2f * 0.85f, (height - view.height) / 2f * 0.7f)
        view.translationX = x - view.width / 2f
        view.translationY = y - view.height / 2f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        when (style) {
            ScreenCare.STYLE_MARK -> mark?.let { drawStatus(canvas, it.translationY + it.height + 28 * density, it.translationX + it.width / 2f) }
            ScreenCare.STYLE_DRIFT -> drawDust(canvas)
            else -> drawClock(canvas)
        }
    }

    private fun drawClock(canvas: Canvas) {
        val size = minOf(width, height) * 0.22f
        clockPaint.textSize = size
        colonPaint.textSize = size
        smallPaint.textSize = 12 * density
        val now = Date()
        val (hours, minutes) = time.format(now).split(" ")
        val (x, y) = wander(width * 0.22f, height * 0.18f)
        val half = clockPaint.measureText("00") / 2f + clockPaint.measureText(":") / 2f
        canvas.drawText(hours, x - half, y, clockPaint)
        canvas.drawText(minutes, x + half, y, clockPaint)
        if ((System.currentTimeMillis() / 1000) % 2 == 0L) canvas.drawText(":", x, y, colonPaint)
        canvas.drawText(date.format(now).uppercase(Locale.getDefault()), x, y + size * 0.45f, smallPaint)
        drawStatus(canvas, y + size * 0.45f + 24 * density, x)
    }

    private fun drawDust(canvas: Canvas) {
        val t = seconds()
        dustPaint.textSize = 18 * density
        for (mote in dust) {
            val x = ((mote.x + t * 0.004f * (0.5f + mote.phase / 6.28f)) % 1f) * width
            val y = ((mote.y + 0.02f * sin(t * 0.2f + mote.phase)) % 1f + 1f) % 1f * height
            val glow = (0.35f + 0.65f * (0.5f + 0.5f * cos(t * 0.6f + mote.phase))).coerceIn(0f, 1f)
            dustPaint.color = if (mote.glyph == "*") SIGNAL else INK
            dustPaint.alpha = (glow * 200).toInt()
            canvas.drawText(mote.glyph, x, y, dustPaint)
        }
        val (x, y) = wander(width * 0.2f, height * 0.2f)
        smallPaint.textSize = 12 * density
        drawStatus(canvas, y, x)
    }

    private fun drawStatus(canvas: Canvas, y: Float, x: Float) {
        if (status.isEmpty()) return
        smallPaint.textSize = 12 * density
        canvas.drawText(status.uppercase(Locale.getDefault()), x, y, smallPaint)
    }

    private class Mote(val x: Float, val y: Float, val glyph: String, val phase: Float)

    private companion object {
        const val FRAME_MS = 50L
        const val DUST = 36
        val GLYPHS = listOf(".", "·", "+", "*", "°", ".", "·")
        val INK = Color.parseColor("#ECEBE6")
        val MUTED = Color.parseColor("#8B8A85")
        val SIGNAL = Color.parseColor("#FF5A1F")
    }
}

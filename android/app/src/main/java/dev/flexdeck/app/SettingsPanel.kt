package dev.flexdeck.app

import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.flexdeck.client.ScreenCare

class SettingsPanel(
    context: Context,
    host: String,
    port: Int,
    private var online: Boolean,
    private var care: ScreenCare,
    version: String,
    private val onEdit: (ScreenCare) -> Unit,
    private val onPreview: (String) -> Unit,
    private val onSwitch: () -> Unit,
    private val onDisconnect: () -> Unit,
) : FrameLayout(context) {
    private val density = resources.displayMetrics.density
    private fun dp(value: Float) = (value * density).toInt()

    var onClosed: (() -> Unit)? = null

    private val card = LinearLayout(context)
    private val binders = mutableListOf<() -> Unit>()
    private val statusLine = mono("", MUTED)
    private val offlineNote = note("Connect to the PC to change these.")
    private var armed = false

    init {
        setBackgroundColor(SCRIM)
        isClickable = true
        setOnClickListener { close() }

        card.apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(18f), dp(20f), dp(20f))
            isClickable = true
        }

        heading("SCREENSAVER")
        card.addView(offlineNote)
        choice("After", ScreenCare.SAVER_AFTER_CHOICES.map { (if (it == 0) "Off" else "${it}m") to it }, { it.saverAfter }) { c, v -> c.copy(saverAfter = v) }
        choice("Animation", ScreenCare.STYLES.map { it.replaceFirstChar(Char::uppercase) to it }, { it.saverStyle }) { c, v -> c.copy(saverStyle = v) }
        choice("Brightness", LEVELS.map { "$it%" to it }, { it.saverLevel }) { c, v -> c.copy(saverLevel = v) }
        choice("When the PC goes away while charging", ON_OFF, { it.saverWhenLost }) { c, v -> c.copy(saverWhenLost = v) }
        card.addView(
            button("Preview", danger = false) { onPreview(care.saverStyle) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44f)).apply { topMargin = dp(12f) },
        )

        heading("SCREEN CARE")
        choice("Shift against burn-in", ON_OFF, { it.shift }) { c, v -> c.copy(shift = v) }
        choice("Dim at night", ON_OFF, { it.dim }) { c, v ->
            if (v && c.dimFrom == 0 && c.dimTo == 0) c.copy(dim = true, dimFrom = 22 * 60, dimTo = 7 * 60) else c.copy(dim = v)
        }
        dimTimes()
        choice("Night brightness", LEVELS.map { "$it%" to it }, { it.dimLevel }) { c, v -> c.copy(dimLevel = v) }

        heading("CONNECTION")
        card.addView(
            TextView(context).apply {
                text = host
                typeface = Typeface.MONOSPACE
                textSize = 18f
                setTextColor(INK)
                setPadding(0, dp(4f), 0, dp(2f))
            },
        )
        card.addView(statusLine.apply { setPadding(0, 0, 0, dp(12f)) })
        binders += { statusLine.text = "PORT $port · ${if (online) "ONLINE" else "NOT CONNECTED"}" }
        card.addView(
            button("⇄  Switch PC", danger = false) { onSwitch() },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44f)),
        )
        val disconnect = button("Disconnect", danger = true) {}
        disconnect.setOnClickListener {
            if (!armed) {
                armed = true
                disconnect.text = "Tap again to forget this PC"
                disconnect.postDelayed({
                    armed = false
                    disconnect.text = "Disconnect"
                }, 3000)
            } else {
                onDisconnect()
            }
        }
        card.addView(disconnect, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44f)).apply { topMargin = dp(10f) })
        card.addView(note("Disconnecting forgets this PC here and removes this tablet from the PC. If the PC is off, remove it there later."))

        heading("ABOUT")
        card.addView(mono("FLEXDECK $version", MUTED))

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            background = GradientDrawable().apply {
                cornerRadius = dp(16f).toFloat()
                setColor(CARD)
                setStroke(dp(1f), LINE)
            }
            elevation = dp(16f).toFloat()
            isClickable = true
            addView(card)
        }
        addView(
            scroll,
            LayoutParams(dp(420f), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                topMargin = dp(44f)
                marginEnd = dp(12f)
                bottomMargin = dp(12f)
                marginStart = dp(12f)
            },
        )

        bind(care, online)

        alpha = 0f
        scroll.translationY = -dp(12f).toFloat()
        animate().alpha(1f).setDuration(160).start()
        scroll.animate().translationY(0f).setDuration(260).setInterpolator(OvershootInterpolator(1.2f)).start()
    }

    fun bind(care: ScreenCare, online: Boolean) {
        this.care = care
        this.online = online
        offlineNote.visibility = if (online) View.GONE else View.VISIBLE
        binders.forEach { it() }
    }

    fun close() {
        animate().alpha(0f).setDuration(140).withEndAction {
            (parent as? ViewGroup)?.removeView(this)
            onClosed?.invoke()
        }.start()
    }

    private fun edit(next: ScreenCare) {
        if (!online || next == care) return
        care = next
        binders.forEach { it() }
        onEdit(next)
    }

    private fun heading(text: String) {
        card.addView(mono(text, MUTED).apply { setPadding(0, if (card.childCount == 0) 0 else dp(22f), 0, dp(8f)) })
    }

    private fun <T> choice(label: String, options: List<Pair<String, T>>, current: (ScreenCare) -> T, apply: (ScreenCare, T) -> ScreenCare) {
        card.addView(
            TextView(context).apply {
                text = label
                textSize = 13f
                setTextColor(INK)
                setPadding(0, dp(8f), 0, dp(6f))
            },
        )
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val chips = options.map { (name, value) ->
            chip(name) { edit(apply(care, value)) }.also {
                row.addView(it, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36f)).apply { marginEnd = dp(6f) })
            } to value
        }
        card.addView(HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        })
        binders += {
            val selected = current(care)
            chips.forEach { (view, value) -> paintChip(view, value == selected, online) }
        }
    }

    private fun dimTimes() {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8f), 0, 0)
        }
        val from = chip("") { pick(care.dimFrom) { edit(care.copy(dimFrom = it)) } }
        val to = chip("") { pick(care.dimTo) { edit(care.copy(dimTo = it)) } }
        row.addView(mono("FROM", MUTED), LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8f) })
        row.addView(from, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36f)).apply { marginEnd = dp(12f) })
        row.addView(mono("TO", MUTED), LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8f) })
        row.addView(to, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36f)))
        card.addView(row)
        binders += {
            row.visibility = if (care.dim) View.VISIBLE else View.GONE
            from.text = clock(care.dimFrom)
            to.text = clock(care.dimTo)
            paintChip(from, false, online)
            paintChip(to, false, online)
        }
    }

    private fun pick(minutes: Int, done: (Int) -> Unit) {
        if (!online) return
        TimePickerDialog(context, { _, hour, minute -> done(hour * 60 + minute) }, minutes / 60, minutes % 60, true).show()
    }

    private fun clock(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)

    private fun chip(text: String, onTap: () -> Unit) = TextView(context).apply {
        this.text = text
        gravity = Gravity.CENTER
        textSize = 13f
        typeface = Typeface.MONOSPACE
        setPadding(dp(14f), 0, dp(14f), 0)
        isClickable = true
        setOnClickListener { onTap() }
    }

    private fun paintChip(view: TextView, selected: Boolean, enabled: Boolean) {
        view.isEnabled = enabled
        view.alpha = if (enabled) 1f else 0.45f
        view.setTextColor(if (selected) SIGNAL else INK)
        view.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, if (selected) intArrayOf(KEY_BOTTOM, KEY_BOTTOM) else intArrayOf(KEY_TOP, KEY_BOTTOM)).apply {
            cornerRadius = dp(10f).toFloat()
            setStroke(dp(1f), if (selected) SIGNAL else LINE)
        }
    }

    private fun mono(text: String, color: Int) = TextView(context).apply {
        this.text = text
        typeface = Typeface.MONOSPACE
        textSize = 10f
        letterSpacing = 0.2f
        setTextColor(color)
    }

    private fun note(text: String) = TextView(context).apply {
        this.text = text
        textSize = 12f
        setTextColor(MUTED)
        setLineSpacing(0f, 1.25f)
        setPadding(0, dp(10f), 0, 0)
    }

    private fun button(text: String, danger: Boolean, onTap: () -> Unit) = TextView(context).apply {
        this.text = text
        gravity = Gravity.CENTER
        textSize = 15f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        setTextColor(if (danger) BAD else INK)
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, if (danger) intArrayOf(BAD_SOFT, BAD_SOFT) else intArrayOf(KEY_TOP, KEY_BOTTOM)).apply {
            cornerRadius = dp(12f).toFloat()
            setStroke(dp(1f), if (danger) BAD_LINE else LINE)
        }
        isClickable = true
        setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(70).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    view.animate().scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(OvershootInterpolator(3f)).start()
            }
            false
        }
        setOnClickListener { onTap() }
    }

    private companion object {
        val LEVELS = listOf(2, 5, 10, 20, 40)
        val ON_OFF = listOf("On" to true, "Off" to false)
        val SCRIM = Color.parseColor("#99000000")
        val CARD = Color.parseColor("#131316")
        val LINE = Color.parseColor("#2A2A2F")
        val KEY_TOP = Color.parseColor("#26262B")
        val KEY_BOTTOM = Color.parseColor("#18181B")
        val INK = Color.parseColor("#ECEBE6")
        val MUTED = Color.parseColor("#8B8A85")
        val SIGNAL = Color.parseColor("#FF5A1F")
        val BAD = Color.parseColor("#F87171")
        val BAD_SOFT = Color.parseColor("#2A1414")
        val BAD_LINE = Color.parseColor("#5A2626")
    }
}

package com.minimal.launcher

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** One row of a "?map" / "?tr" result list. */
sealed class QuickRow {
    /** A result line, optionally with a small dim [hint] under it. Tap runs [onClick]. */
    class Line(val text: String, val hint: String? = null, val onClick: (() -> Unit)? = null,
               /** The headline of a list ("?sys": the phone): bigger and in the main text color. */
               val primary: Boolean = false,
               /** "?sys" rows: same look as a normal "?tr" result line, with slightly tighter rows (~46dp). */
               val compact: Boolean = false) : QuickRow()

    /** A bordered inline panel: a [title], then [options] listed under it, then [buttons] side by side. */
    class Panel(
        val title: String,
        val options: List<Pair<String, () -> Unit>> = emptyList(),
        val buttons: List<Pair<String, () -> Unit>> = emptyList(),
        val busy: Boolean = false
    ) : QuickRow()
}

/** Rows for "?map" and "?tr": a result line or an inline panel (language pack prompt, picker). */
class QuickAdapter : RecyclerView.Adapter<QuickAdapter.VH>() {

    private var items: List<QuickRow> = emptyList()
    private var typeface: Typeface = Typeface.MONOSPACE
    private var sizeMultiplier = 1f

    fun update(list: List<QuickRow>) {
        items = list
        notifyDataSetChanged()
    }

    fun setTypeface(tf: Typeface, mult: Float) {
        if (tf == typeface && mult == sizeMultiplier) return
        typeface = tf; sizeMultiplier = mult
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    override fun getItemViewType(position: Int) = if (items[position] is QuickRow.Panel) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        return VH(box)
    }

    private fun dp(v: View, n: Int) = (n * v.resources.displayMetrics.density).toInt()

    private fun text(parent: View, s: String, sp: Float, color: Int): TextView = TextView(parent.context).apply {
        text = s
        typeface = this@QuickAdapter.typeface
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * sizeMultiplier)
        setTextColor(color)
        AppAdapter.wallpaperStyle(this)
    }

    private fun pressable(v: View, onClick: (() -> Unit)?) {
        if (onClick == null) { v.isClickable = false; return }
        v.setBackgroundResource(R.drawable.ripple_item)
        v.setOnClickListener { onClick() }
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val box = holder.box
        box.removeAllViews()
        box.background = null
        box.setPadding(0, 0, 0, 0)
        (box.layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin = 0
        when (val row = items[position]) {
            is QuickRow.Line -> bindLine(box, row)
            is QuickRow.Panel -> bindPanel(box, row)
        }
    }

    private fun bindLine(box: LinearLayout, row: QuickRow.Line) {
        if (row.compact) {
            // ~46dp pitch: same top padding as other rows (first line stays put), 6dp less at the bottom
            box.minimumHeight = dp(box, 46)
            box.gravity = Gravity.CENTER_VERTICAL
            box.setPadding(dp(box, 4), dp(box, 10), dp(box, 4), dp(box, 4))
        } else {
            box.minimumHeight = dp(box, 52)
            box.gravity = Gravity.CENTER_VERTICAL
            box.setPadding(dp(box, 4), dp(box, 10), dp(box, 4), dp(box, 10))
        }
        val big = row.primary && !row.compact
        box.addView(if (big) text(box, row.text, 22f, box.context.getColor(R.color.fg)).apply { setTypeface(typeface, Typeface.BOLD) }
                    else text(box, row.text, 14f, box.context.getColor(R.color.grey_text)))
        if (row.hint != null) {
            box.addView(text(box, row.hint, if (big) 13f else 11f, box.context.getColor(if (big) R.color.grey_text else R.color.grey_dim)).apply {
                setPadding(0, dp(box, 2), 0, 0)
            })
        }
        pressable(box, row.onClick)
    }

    private fun bindPanel(box: LinearLayout, row: QuickRow.Panel) {
        val ctx = box.context
        val light = Theme.light
        val border = if (light) 0xFFBBBBBB.toInt() else 0xFF444444.toInt()
        val divider = if (light) 0xFFE2E2E2.toInt() else 0xFF222222.toInt()
        val textColor = if (light) 0xFF222222.toInt() else 0xFFDDDDDD.toInt()
        box.setPadding(dp(box, 1), dp(box, 1), dp(box, 1), dp(box, 1))
        box.background = GradientDrawable().apply {
            setColor((Theme.bg and 0x00FFFFFF) or 0xD2000000.toInt())
            setStroke(dp(box, 1), border)
        }
        val gapTop = dp(box, 4)
        (box.layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin = gapTop

        box.addView(text(box, row.title, 13f, if (light) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()).apply {
            setPadding(dp(box, 16), dp(box, 16), dp(box, 16), dp(box, 14))
        })
        if (row.busy) {
            box.addView(ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
                isIndeterminate = true
                indeterminateTintList = android.content.res.ColorStateList.valueOf(textColor)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(box, 4)).apply {
                    setMargins(dp(box, 16), 0, dp(box, 16), dp(box, 18))
                }
            })
        }
        for ((label, action) in row.options) {
            box.addView(View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(box, 1))
                setBackgroundColor(divider)
            })
            box.addView(text(box, label, 13f, textColor).apply {
                minHeight = dp(box, 48)
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(box, 16), dp(box, 10), dp(box, 16), dp(box, 10))
                pressable(this, action)
            })
        }
        if (row.buttons.isNotEmpty()) {
            box.addView(View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(box, 1))
                setBackgroundColor(divider)
            })
            box.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                row.buttons.forEachIndexed { i, (label, action) ->
                    if (i > 0) addView(View(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(box, 1), ViewGroup.LayoutParams.MATCH_PARENT)
                        setBackgroundColor(divider)
                    })
                    addView(text(box, label, 13f, textColor).apply {
                        gravity = Gravity.CENTER
                        setPadding(dp(box, 8), dp(box, 14), dp(box, 8), dp(box, 14))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        pressable(this, action)
                    })
                }
            })
        }
    }

    class VH(val box: LinearLayout) : RecyclerView.ViewHolder(box)
}

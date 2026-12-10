package com.minimal.launcher

import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** Contact rows for a "." search, and recent-call rows for a lone ".". */
class ContactAdapter(
    private val onCall: (ContactInfo) -> Unit,
    private val onSms: (ContactInfo) -> Unit,
    private val onWhatsApp: (ContactInfo) -> Unit
) : RecyclerView.Adapter<ContactAdapter.VH>() {

    private var items: List<ContactInfo> = emptyList()
    private var query = ""
    private var whatsApp = false
    private var typeface: Typeface = Typeface.MONOSPACE
    private var sizeMultiplier = 1f

    fun update(list: List<ContactInfo>, rawQuery: String, whatsAppInstalled: Boolean = whatsApp) {
        items = list
        query = ContactsSearch.fold(rawQuery).trim()
        whatsApp = whatsAppInstalled
        notifyDataSetChanged()
    }

    fun setTypeface(tf: Typeface, mult: Float) {
        if (tf == typeface && mult == sizeMultiplier) return
        typeface = tf; sizeMultiplier = mult
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_contact, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val c = items[position]
        val recent = c.callMarker != null

        // Contacts-search rows: no marker / time column, same as v13/v14.
        holder.marker.visibility = if (recent) View.VISIBLE else View.GONE
        holder.time.visibility = if (recent) View.VISIBLE else View.GONE

        val missed = recent && c.callMarker == "missed"
        val bold = if (missed) Typeface.create(typeface, Typeface.BOLD) else typeface

        holder.name.typeface = bold
        AppAdapter.wallpaperStyle(holder.name)
        holder.name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f * sizeMultiplier)

        // c.folded is as long as c.name, so the match position is valid in the real name
        val idx = if (query.isEmpty()) -1 else c.folded.indexOf(query)
        holder.name.text = if (idx >= 0 && idx + query.length <= c.name.length) {
            SpannableString(c.name).apply {
                setSpan(ForegroundColorSpan(Theme.fg), idx, idx + query.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(StyleSpan(Typeface.BOLD), idx, idx + query.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        } else c.name

        if (recent) {
            holder.time.typeface = bold
            AppAdapter.wallpaperStyle(holder.time)
            holder.time.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f * sizeMultiplier)
            holder.time.text = c.callTimeLabel.orEmpty()

            val icon = when (c.callMarker) {
                "out" -> R.drawable.ic_call_out
                "rejected" -> R.drawable.ic_call_rejected
                else -> R.drawable.ic_call_in // incoming and missed
            }
            holder.marker.setImageResource(icon)
            val markerColor = if (missed) {
                holder.itemView.context.getColor(R.color.soft_red_bright)
            } else {
                holder.name.currentTextColor
            }
            holder.marker.setColorFilter(markerColor)

            if (missed) {
                val red = holder.itemView.context.getColor(R.color.soft_red_bright)
                holder.name.setTextColor(red)
                holder.time.setTextColor(red)
            }
        }

        val hasNumber = c.number.isNotBlank()
        holder.call.visibility = if (hasNumber) View.VISIBLE else View.GONE
        holder.sms.visibility = if (hasNumber) View.VISIBLE else View.GONE
        // Missing WP keeps its slot so the time and the other buttons stay aligned.
        val wpOk = whatsApp && ContactsSearch.whatsappDigits(c.number) != null
        holder.wa.visibility = if (wpOk) View.VISIBLE else View.INVISIBLE
        holder.wa.isEnabled = wpOk
        holder.wa.isClickable = wpOk

        for (b in arrayOf(holder.call, holder.sms, holder.wa)) {
            b.typeface = typeface
            AppAdapter.wallpaperStyle(b)
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f * sizeMultiplier)
        }
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val marker: ImageView = v.findViewById(R.id.contactMarker)
        val name: TextView = v.findViewById(R.id.contactName)
        val time: TextView = v.findViewById(R.id.contactTime)
        val call: TextView = v.findViewById(R.id.contactCall)
        val sms: TextView = v.findViewById(R.id.contactSms)
        val wa: TextView = v.findViewById(R.id.contactWhatsapp)

        init {
            call.setOnClickListener { contactAt()?.let(onCall) }
            sms.setOnClickListener { contactAt()?.let(onSms) }
            wa.setOnClickListener { contactAt()?.let(onWhatsApp) }
        }

        private fun contactAt(): ContactInfo? =
            bindingAdapterPosition.takeIf { it != RecyclerView.NO_POSITION && it < items.size }?.let { items[it] }
    }
}

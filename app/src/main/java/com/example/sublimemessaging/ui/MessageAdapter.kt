package com.example.sublimemessaging.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.sublimemessaging.R
import com.example.sublimemessaging.data.Message
import java.util.Calendar

@Suppress("DEPRECATION")
class MessageAdapter(
    private val items: MutableList<Message>,
    private val onDelete: (Message) -> Unit,
    private val onToggle: (Message, Boolean) -> Unit,
    private val onEdit: (Message) -> Unit
) : RecyclerView.Adapter<MessageAdapter.VH>() {

    private val dayNames = mapOf(
        Calendar.SUNDAY to "Sun", Calendar.MONDAY to "Mon",
        Calendar.TUESDAY to "Tue", Calendar.WEDNESDAY to "Wed",
        Calendar.THURSDAY to "Thu", Calendar.FRIDAY to "Fri",
        Calendar.SATURDAY to "Sat"
    )

    inner class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvText: TextView = view.findViewById(R.id.tv_message)
        val tvInterval: TextView = view.findViewById(R.id.tv_interval)
        val tvDuration: TextView = view.findViewById(R.id.tv_duration)
        val tvTtsBadge: TextView = view.findViewById(R.id.tv_tts_badge)
        val layoutSchedule: LinearLayout = view.findViewById(R.id.layout_schedule_badges)
        val tvTimeBadge: TextView = view.findViewById(R.id.tv_time_badge)
        val tvDaysBadge: TextView = view.findViewById(R.id.tv_days_badge)
        val swEnabled: Switch = view.findViewById(R.id.sw_enabled)
        val btnDelete: ImageButton = view.findViewById(R.id.btn_delete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_message, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val msg = items[position]

        holder.tvText.text = msg.text
        holder.tvInterval.text = "Every ${msg.intervalSeconds}s"
        holder.tvDuration.text = "${msg.durationMs}ms"

        // TTS badge
        holder.tvTtsBadge.visibility = if (msg.readAloud) View.VISIBLE else View.GONE

        // Time window badge
        val hasTime = msg.hasTimeWindow
        if (hasTime) {
            holder.tvTimeBadge.text = "⏰ ${msg.activeStartTime} – ${msg.activeEndTime}"
            holder.tvTimeBadge.visibility = View.VISIBLE
        } else {
            holder.tvTimeBadge.visibility = View.GONE
        }

        // Days badge
        val days = msg.activeDays
        val hasDays = days.isNotEmpty()
        if (hasDays) {
            holder.tvDaysBadge.text = days.sorted().mapNotNull { dayNames[it] }.joinToString(" ")
            holder.tvDaysBadge.visibility = View.VISIBLE
        } else {
            holder.tvDaysBadge.visibility = View.GONE
        }

        // Show schedule row only when something is set
        holder.layoutSchedule.visibility = if (hasTime || hasDays) View.VISIBLE else View.GONE

        // Switch
        holder.swEnabled.setOnCheckedChangeListener(null)
        holder.swEnabled.isChecked = msg.enabled
        holder.swEnabled.setOnCheckedChangeListener { _: CompoundButton, checked: Boolean ->
            onToggle(msg, checked)
        }

        holder.btnDelete.setOnClickListener { onDelete(msg) }
        holder.itemView.setOnClickListener { onEdit(msg) }
    }

    override fun getItemCount(): Int = items.size

    fun refresh(newItems: List<Message>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }
}

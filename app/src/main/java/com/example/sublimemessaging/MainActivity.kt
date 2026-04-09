package com.example.sublimemessaging

import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.sublimemessaging.data.Message
import com.example.sublimemessaging.data.MessageRepository
import com.example.sublimemessaging.service.SubliminalService
import com.example.sublimemessaging.ui.MessageAdapter
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import java.util.Calendar

@Suppress("DEPRECATION")
class MainActivity : AppCompatActivity() {

    private lateinit var repository: MessageRepository
    private lateinit var adapter: MessageAdapter
    private lateinit var servicePrefs: SharedPreferences

    private lateinit var btnPower: MaterialButton
    private lateinit var tvStatusEmoji: TextView
    private lateinit var tvStatusTitle: TextView
    private lateinit var tvStatusSub: TextView
    private lateinit var tvMessageCount: TextView
    private lateinit var recyclerView: RecyclerView
    private lateinit var layoutEmpty: View

    private var isRunning = false

    private val chipDayMap = mapOf(
        R.id.chip_sun to Calendar.SUNDAY,
        R.id.chip_mon to Calendar.MONDAY,
        R.id.chip_tue to Calendar.TUESDAY,
        R.id.chip_wed to Calendar.WEDNESDAY,
        R.id.chip_thu to Calendar.THURSDAY,
        R.id.chip_fri to Calendar.FRIDAY,
        R.id.chip_sat to Calendar.SATURDAY
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        repository = MessageRepository(this)
        servicePrefs = getSharedPreferences("sublime_service_state", MODE_PRIVATE)
        isRunning = servicePrefs.getBoolean("enabled", false)

        setSupportActionBar(findViewById<Toolbar>(R.id.toolbar))
        supportActionBar?.setDisplayShowTitleEnabled(false)

        bindViews()
        setupRecyclerView()
        setupButtons()
        updatePowerUi()
        refreshMessageCount()
    }

    private fun bindViews() {
        btnPower = findViewById(R.id.btn_power)
        tvStatusEmoji = findViewById(R.id.tv_status_emoji)
        tvStatusTitle = findViewById(R.id.tv_status_title)
        tvStatusSub = findViewById(R.id.tv_status_sub)
        tvMessageCount = findViewById(R.id.tv_message_count)
        recyclerView = findViewById(R.id.recycler_messages)
        layoutEmpty = findViewById(R.id.layout_empty)
    }

    private fun setupRecyclerView() {
        adapter = MessageAdapter(
            repository.getMessages().toMutableList(),
            onDelete = { msg ->
                repository.deleteMessage(msg.id)
                adapter.refresh(repository.getMessages())
                refreshMessageCount()
            },
            onToggle = { msg, enabled ->
                repository.updateMessage(msg.copy(enabled = enabled))
            },
            onEdit = { msg -> showDialog(msg) }
        )
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
        updateEmptyState()
    }

    private fun setupButtons() {
        btnPower.setOnClickListener {
            if (isRunning) stopMessaging() else checkOverlayThenStart()
        }
        findViewById<MaterialButton>(R.id.btn_add_message).setOnClickListener {
            showDialog(null)
        }
    }

    // ── Menu ─────────────────────────────────────────────────────────────────

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.menu_about -> { showAboutDialog(); true }
        R.id.menu_donations -> { showDonationsDialog(); true }
        else -> super.onOptionsItemSelected(item)
    }

    private fun showAboutDialog() {
        AlertDialog.Builder(this)
            .setTitle("About MindFlash")
            .setMessage(
                "MindFlash — Subliminal Mind Programming\n\n" +
                "This app helps you reprogram your subconscious mind by flashing positive " +
                "affirmations and messages on your screen at a set schedule, even while " +
                "your phone is locked or you're using other apps.\n\n" +
                "─────────────────────\n\n" +
                "Developer:  Mwangi wa Gikonyo\n" +
                "Phone:  +254797288073\n\n" +
                "Version 1.0"
            )
            .setPositiveButton("Close", null)
            .show()
    }

    private fun showDonationsDialog() {
        AlertDialog.Builder(this)
            .setTitle("Support MindFlash ❤")
            .setMessage(
                "If MindFlash has added value to your life, consider supporting its development.\n\n" +
                "─────────────────────\n\n" +
                "M-PESA\n" +
                "  0797288073\n\n" +
                "PayPal\n" +
                "  timomwa@gmail.com\n\n" +
                "─────────────────────\n\n" +
                "Thank you for your generosity! 🙏\n" +
                "Every contribution helps keep this app free and improving."
            )
            .setPositiveButton("Thank you!", null)
            .show()
    }

    // ── Service control ───────────────────────────────────────────────────────

    private fun checkOverlayThenStart() {
        if (!Settings.canDrawOverlays(this)) {
            startActivityForResult(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
                REQ_OVERLAY
            )
        } else {
            startMessaging()
        }
    }

    private fun startMessaging() {
        servicePrefs.edit().putBoolean("enabled", true).apply()
        startForegroundService(Intent(this, SubliminalService::class.java))
        isRunning = true
        updatePowerUi()
        Toast.makeText(this, "Subliminal messaging started!", Toast.LENGTH_SHORT).show()
    }

    private fun stopMessaging() {
        servicePrefs.edit().putBoolean("enabled", false).apply()
        startService(Intent(this, SubliminalService::class.java).apply {
            action = SubliminalService.ACTION_STOP
        })
        isRunning = false
        updatePowerUi()
        Toast.makeText(this, "Messaging stopped", Toast.LENGTH_SHORT).show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_OVERLAY) {
            if (Settings.canDrawOverlays(this)) startMessaging()
            else Toast.makeText(this, "Draw-over permission is required", Toast.LENGTH_LONG).show()
        }
    }

    // ── UI helpers ────────────────────────────────────────────────────────────

    private fun updatePowerUi() {
        if (isRunning) {
            tvStatusEmoji.text = "✨"
            tvStatusTitle.text = "Messaging is ACTIVE"
            tvStatusSub.text = "Messages are flashing in the background"
            btnPower.text = "STOP MESSAGING"
            btnPower.setBackgroundColor(getColor(R.color.power_stop))
        } else {
            tvStatusEmoji.text = "💤"
            tvStatusTitle.text = "Messaging is OFF"
            tvStatusSub.text = "Tap the button below to start"
            btnPower.text = "START MESSAGING"
            btnPower.setBackgroundColor(getColor(R.color.power_start))
        }
    }

    private fun updateEmptyState() {
        val hasMessages = adapter.itemCount > 0
        recyclerView.visibility = if (hasMessages) View.VISIBLE else View.GONE
        layoutEmpty.visibility = if (hasMessages) View.GONE else View.VISIBLE
    }

    private fun refreshMessageCount() {
        val count = repository.getMessages().size
        tvMessageCount.text = if (count == 1) "1 message" else "$count messages"
        updateEmptyState()
    }

    // ── Add / Edit dialog ─────────────────────────────────────────────────────

    private fun showDialog(existing: Message?) {
        val view = layoutInflater.inflate(R.layout.dialog_add_message, null)

        val etText = view.findViewById<EditText>(R.id.et_message_text)
        val etInterval = view.findViewById<EditText>(R.id.et_interval)
        val etDuration = view.findViewById<EditText>(R.id.et_duration)
        val swReadAloud = view.findViewById<Switch>(R.id.sw_read_aloud)
        val chipGroup = view.findViewById<ChipGroup>(R.id.chip_group_days)
        val btnStartTime = view.findViewById<MaterialButton>(R.id.btn_start_time)
        val btnEndTime = view.findViewById<MaterialButton>(R.id.btn_end_time)
        val tvClearTime = view.findViewById<TextView>(R.id.tv_clear_time)
        val spacerTime = view.findViewById<View>(R.id.spacer_time)

        // Mutable time state
        var startTime = existing?.activeStartTime ?: ""
        var endTime = existing?.activeEndTime ?: ""

        fun refreshTimeButtons() {
            btnStartTime.text = if (startTime.isBlank()) "Any time" else startTime
            btnEndTime.text = if (endTime.isBlank()) "Any time" else endTime
            val hasWindow = startTime.isNotBlank() && endTime.isNotBlank()
            tvClearTime.visibility = if (hasWindow) View.VISIBLE else View.GONE
            spacerTime.visibility = if (hasWindow) View.GONE else View.VISIBLE
        }

        // Pre-fill
        existing?.let {
            etText.setText(it.text)
            etInterval.setText(it.intervalSeconds.toString())
            etDuration.setText(it.durationMs.toString())
            swReadAloud.isChecked = it.readAloud
            chipDayMap.forEach { (chipId, dayValue) ->
                view.findViewById<Chip>(chipId)?.isChecked = it.activeDays.contains(dayValue)
            }
        }
        refreshTimeButtons()

        // Time pickers
        btnStartTime.setOnClickListener {
            val cal = Calendar.getInstance()
            val initH = if (startTime.isBlank()) cal.get(Calendar.HOUR_OF_DAY) else startTime.split(":")[0].toInt()
            val initM = if (startTime.isBlank()) 0 else startTime.split(":")[1].toInt()
            TimePickerDialog(this, { _, h, m ->
                startTime = String.format("%02d:%02d", h, m)
                refreshTimeButtons()
            }, initH, initM, true).show()
        }

        btnEndTime.setOnClickListener {
            val cal = Calendar.getInstance()
            val initH = if (endTime.isBlank()) cal.get(Calendar.HOUR_OF_DAY) else endTime.split(":")[0].toInt()
            val initM = if (endTime.isBlank()) 0 else endTime.split(":")[1].toInt()
            TimePickerDialog(this, { _, h, m ->
                endTime = String.format("%02d:%02d", h, m)
                refreshTimeButtons()
            }, initH, initM, true).show()
        }

        tvClearTime.setOnClickListener {
            startTime = ""; endTime = ""
            refreshTimeButtons()
        }

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Add Message" else "Edit Message")
            .setView(view)
            .setPositiveButton("Save") { _, _ ->
                val text = etText.text.toString().trim()
                if (text.isEmpty()) {
                    Toast.makeText(this, "Message cannot be empty", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val interval = etInterval.text.toString().toLongOrNull()?.coerceAtLeast(1) ?: 30
                val duration = etDuration.text.toString().toLongOrNull()?.coerceIn(16, 30000) ?: 100
                val readAloud = swReadAloud.isChecked
                val activeDaysStr = chipDayMap
                    .filter { (chipId, _) -> view.findViewById<Chip>(chipId)?.isChecked == true }
                    .values.sorted().joinToString(",")

                // Only store time window if both ends are set
                val finalStart = if (startTime.isNotBlank() && endTime.isNotBlank()) startTime else ""
                val finalEnd = if (startTime.isNotBlank() && endTime.isNotBlank()) endTime else ""

                val message = Message(
                    id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                    text = text,
                    intervalSeconds = interval,
                    durationMs = duration,
                    enabled = existing?.enabled ?: true,
                    readAloud = readAloud,
                    activeDaysStr = activeDaysStr,
                    activeStartTime = finalStart,
                    activeEndTime = finalEnd
                )

                if (existing == null) repository.addMessage(message)
                else repository.updateMessage(message)

                adapter.refresh(repository.getMessages())
                refreshMessageCount()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    companion object {
        private const val REQ_OVERLAY = 1001
    }
}

package com.example.sublimemessaging.data

import java.util.UUID

data class Message(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val intervalSeconds: Long = 30,
    val durationMs: Long = 100,
    val enabled: Boolean = true,
    val readAloud: Boolean = false,
    // Comma-separated Calendar.DAY_OF_WEEK values. Empty = every day.
    val activeDaysStr: String = "",
    // "HH:mm" 24-hour format. Both empty = any time of day.
    val activeStartTime: String = "",
    val activeEndTime: String = ""
) {
    val activeDays: List<Int>
        get() = if (activeDaysStr.isBlank()) emptyList()
                else activeDaysStr.split(",").mapNotNull { it.trim().toIntOrNull() }

    /** True when the message has a time window configured. */
    val hasTimeWindow: Boolean
        get() = activeStartTime.isNotBlank() && activeEndTime.isNotBlank()
}

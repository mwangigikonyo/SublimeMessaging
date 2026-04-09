package com.example.sublimemessaging.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.sublimemessaging.service.SubliminalService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = context.getSharedPreferences("sublime_service_state", Context.MODE_PRIVATE)
        if (prefs.getBoolean("enabled", false)) {
            context.startForegroundService(Intent(context, SubliminalService::class.java))
        }
    }
}

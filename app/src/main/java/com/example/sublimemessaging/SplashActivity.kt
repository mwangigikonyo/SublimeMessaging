package com.example.sublimemessaging

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.animation.AlphaAnimation
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import com.example.sublimemessaging.data.MessageRepository
import com.google.android.material.button.MaterialButton

class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ── Decide whether to show the splash ──────────────────────────────
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val firstLaunch = !prefs.getBoolean(KEY_SEEN, false)
        val noMessages  = MessageRepository(this).getMessages().isEmpty()

        if (!firstLaunch && !noMessages) {
            // Skip splash — go straight to the main screen
            launchMain()
            return
        }

        // ── Show splash ────────────────────────────────────────────────────
        setContentView(R.layout.activity_splash)

        val content = findViewById<LinearLayout>(R.id.splash_content)
        content.startAnimation(AlphaAnimation(0f, 1f).apply {
            duration = 900
            fillAfter = true
        })

        findViewById<MaterialButton>(R.id.btn_get_started).setOnClickListener {
            // Mark as seen so it won't show again (unless messages are cleared)
            prefs.edit().putBoolean(KEY_SEEN, true).apply()
            launchMain()
        }
    }

    private fun launchMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    companion object {
        private const val PREFS    = "mindflash_splash"
        private const val KEY_SEEN = "splash_seen"
    }
}

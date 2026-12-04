package com.gusgol.homing

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A recreated activity already handled its launch intent.
        if (savedInstanceState == null) handle(intent)
        setContent { App(AppGraph.dependencies) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        when (intent?.action) {
            // Only plain text is read from shares; nothing else in the intent is trusted or used.
            Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") intent.getStringExtra(Intent.EXTRA_TEXT)?.let(::shareText)
            }

            else -> {
                intent?.dataString?.let(::openUrl)
            }
        }
    }
}

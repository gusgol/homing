package com.gusgol.homing

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.gusgol.homing.platform.MAX_SOURCE_IMAGE_BYTES
import com.gusgol.homing.platform.readAtMost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

    /** Only content:// URIs granted by the sender; file:// could point at this app's private files. */
    private fun sharedImageUri(intent: Intent): Uri? {
        val uri =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
        return uri?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }
    }

    private fun readSharedImage(uri: Uri) {
        lifecycleScope.launch {
            val bytes =
                withContext(Dispatchers.IO) {
                    runCatching {
                        contentResolver.openInputStream(uri)?.use { readAtMost(it, MAX_SOURCE_IMAGE_BYTES) }
                    }.getOrNull()
                }
            bytes?.let(::shareImage)
        }
    }

    private fun handle(intent: Intent?) {
        when (intent?.action) {
            // Only plain text or an image stream is read from shares; nothing else in the intent is trusted.
            Intent.ACTION_SEND -> {
                when {
                    intent.type == "text/plain" -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let(::shareText)
                    intent.type?.startsWith("image/") == true -> sharedImageUri(intent)?.let(::readSharedImage)
                }
            }

            else -> {
                intent?.dataString?.let(::openUrl)
            }
        }
    }
}

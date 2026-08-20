package com.studywithai.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.studywithai.app.ui.nav.StudyNavHost
import com.studywithai.app.ui.theme.StudyTheme

class MainActivity : ComponentActivity() {

    /** A PDF handed to us by "Open with" / "Share to", imported once the UI is up. */
    private var sharedPdf by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        sharedPdf = incomingPdf(intent)

        setContent {
            StudyTheme {
                StudyNavHost(
                    container = (application as StudyApp).container,
                    incomingPdf = sharedPdf,
                    onIncomingPdfHandled = { sharedPdf = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingPdf(intent)?.let { sharedPdf = it }
    }

    private fun incomingPdf(intent: Intent?): Uri? = when (intent?.action) {
        Intent.ACTION_VIEW -> intent.data
        Intent.ACTION_SEND -> intent.getParcelableExtra(Intent.EXTRA_STREAM)
        else -> null
    }
}

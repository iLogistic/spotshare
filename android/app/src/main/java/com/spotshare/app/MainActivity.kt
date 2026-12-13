package com.spotshare.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kotlinx.coroutines.flow.MutableStateFlow
import com.spotshare.app.notifications.EXTRA_POST_ID
import com.spotshare.app.ui.navigation.SpotShareNavHost
import com.spotshare.app.ui.theme.SpotShareTheme

class MainActivity : ComponentActivity() {

    private val openPostId = MutableStateFlow<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readPostId(intent)
        setContent {
            SpotShareTheme {
                SpotShareNavHost(openPostId = openPostId)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readPostId(intent)
    }

    private fun readPostId(intent: Intent?) {
        val id = intent?.getIntExtra(EXTRA_POST_ID, -1) ?: -1
        if (id > 0) openPostId.value = id
    }
}

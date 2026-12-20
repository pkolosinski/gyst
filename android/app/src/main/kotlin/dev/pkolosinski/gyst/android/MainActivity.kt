package dev.pkolosinski.gyst.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import dev.pkolosinski.gyst.android.modules.ping.PingScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val database = (application as GystApplication).database
        setContent {
            MaterialTheme {
                Scaffold { padding ->
                    PingScreen(database, Modifier.padding(padding))
                }
            }
        }
    }
}

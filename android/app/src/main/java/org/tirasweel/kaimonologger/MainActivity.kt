package org.tirasweel.kaimonologger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.tirasweel.kaimonologger.ui.KaimonoApp
import org.tirasweel.kaimonologger.ui.theme.KaimonoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KaimonoTheme {
                KaimonoApp()
            }
        }
    }
}

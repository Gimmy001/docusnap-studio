package com.docusnap.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.docusnap.studio.data.PreferencesManager
import com.docusnap.studio.ui.navigation.AppNavigation
import com.docusnap.studio.ui.theme.DocuSnapStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs = remember { PreferencesManager(applicationContext) }
            val isDarkMode by prefs.isDarkMode.collectAsState(initial = false)
            DocuSnapStudioTheme(darkTheme = isDarkMode) {
                AppNavigation(prefs = prefs, isDarkMode = isDarkMode)
            }
        }
    }
}

package ua.kpi.gymtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import ua.kpi.gymtracker.ui.GymApp
import ua.kpi.gymtracker.ui.LocalAppContainer
import ua.kpi.gymtracker.ui.theme.GymTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as GymApplication).container
        setContent {
            GymTheme {
                CompositionLocalProvider(LocalAppContainer provides container) {
                    GymApp()
                }
            }
        }
    }
}

package eu.edzards.handyapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import eu.edzards.handyapp.core.navigation.AppShell
import eu.edzards.handyapp.core.ui.theme.HandyAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HandyAppTheme {
                AppShell()
            }
        }
    }
}

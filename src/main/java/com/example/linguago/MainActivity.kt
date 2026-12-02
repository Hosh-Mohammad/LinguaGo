package com.example.linguago

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.linguago.ui.navigation.MainScreen
import com.example.linguago.ui.theme.LinguaGoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Asks for ad consent where required, then starts AdMob.
        (application as LinguaGoApp).container.ads.gatherConsentAndInit(this)
        setContent {
            LinguaGoTheme {
                MainScreen()
            }
        }
    }
}

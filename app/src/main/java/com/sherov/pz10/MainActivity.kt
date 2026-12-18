package com.sherov.pz10

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.sherov.pz10.ui.GalleryScreen
import com.sherov.pz10.ui.theme.Pz10Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Pz10Theme {
                GalleryScreen()
            }
        }
    }
}

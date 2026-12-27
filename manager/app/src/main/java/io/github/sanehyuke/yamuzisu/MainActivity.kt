package io.github.sanehyuke.yamuzisu

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.sanehyuke.yamuzisu.ui.YamuziApp
import io.github.sanehyuke.yamuzisu.ui.YamuziTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YamuziTheme {
                YamuziApp()
            }
        }
    }
}

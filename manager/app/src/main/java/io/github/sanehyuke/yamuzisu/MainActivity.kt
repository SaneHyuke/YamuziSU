package io.github.sanehyuke.yamuzisu

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.sanehyuke.yamuzisu.ui.YamuziApp
import io.github.sanehyuke.yamuzisu.ui.YamuziTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("yamuzisu_ui", Context.MODE_PRIVATE)
        setContent {
            val systemDark = isSystemInDarkTheme()
            var darkMode by remember {
                mutableStateOf(
                    if (prefs.contains("dark_mode")) prefs.getBoolean("dark_mode", true)
                    else systemDark
                )
            }

            LaunchedEffect(darkMode) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkMode) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (darkMode) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
            }

            YamuziTheme(darkTheme = darkMode) {
                YamuziApp(
                    darkTheme = darkMode,
                    onToggleTheme = { enabled ->
                        darkMode = enabled
                        prefs.edit().putBoolean("dark_mode", enabled).apply()
                    }
                )
            }
        }
    }
}

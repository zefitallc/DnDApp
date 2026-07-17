package com.zef.dndapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.zef.dndapp.domain.model.AppThemeMode
import com.zef.dndapp.ui.theme.DnDAppTheme
import com.zef.dndapp.ui.theme.LocalThemeState
import com.zef.dndapp.ui.theme.ThemeState
import com.zef.dndapp.ui.theme.navigation.NavGraph

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            var themeMode by remember { mutableStateOf(AppThemeMode.PROGRAMMER) }
            var backgroundImageUri by remember { mutableStateOf<String?>(null) }

            CompositionLocalProvider(
                LocalThemeState provides ThemeState(
                    themeMode = themeMode,
                    setThemeMode = { themeMode = it },
                    backgroundImageUri = backgroundImageUri,
                    setBackgroundImageUri = { backgroundImageUri = it }
                )
            ) {
                DnDAppTheme(themeMode = themeMode) {
                    NavGraph()
                }
            }
        }
    }
}

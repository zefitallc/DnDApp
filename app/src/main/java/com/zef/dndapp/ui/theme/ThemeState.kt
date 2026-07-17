package com.zef.dndapp.ui.theme

import androidx.compose.runtime.compositionLocalOf
import com.zef.dndapp.domain.model.AppThemeMode

data class ThemeState(
    val themeMode: AppThemeMode = AppThemeMode.PROGRAMMER,
    val setThemeMode: (AppThemeMode) -> Unit = {},
    val backgroundImageUri: String? = null,
    val setBackgroundImageUri: (String?) -> Unit = {}
)

val LocalThemeState = compositionLocalOf { ThemeState() }

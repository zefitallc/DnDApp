package com.zef.dndapp.domain.model

enum class AppThemeMode { LIGHT, DARK, PROGRAMMER }

data class AppState(
    val role: UserRole? = null,
    val themeMode: AppThemeMode = AppThemeMode.PROGRAMMER
)
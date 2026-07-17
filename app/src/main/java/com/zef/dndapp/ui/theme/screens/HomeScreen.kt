package com.zef.dndapp.ui.theme.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zef.dndapp.domain.model.AppThemeMode
import com.zef.dndapp.ui.theme.LocalThemeState

@Composable
fun HomeScreen(
    onStartClick: () -> Unit
) {
    val themeState = LocalThemeState.current
    var showThemeMenu by remember { mutableStateOf(false) }

    val themeOptions = listOf(
        AppThemeMode.PROGRAMMER to "💻 Programmer",
        AppThemeMode.DARK to "🌙 Dark",
        AppThemeMode.LIGHT to "☀️ Light"
    )

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { themeState.setBackgroundImageUri(it.toString()) }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        BackgroundImage()
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "DnD App",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Master's Toolkit",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = onStartClick,
                modifier = Modifier.width(200.dp).height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Начать", fontSize = 16.sp)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Box {
                val currentLabel = themeOptions.find { it.first == themeState.themeMode }?.second ?: "Тема"
                FilledTonalButton(
                    onClick = { showThemeMenu = true },
                    modifier = Modifier.width(200.dp)
                ) {
                    Text(currentLabel, fontSize = 13.sp)
                }

                DropdownMenu(
                    expanded = showThemeMenu,
                    onDismissRequest = { showThemeMenu = false }
                ) {
                    themeOptions.forEach { (mode, label) ->
                        val isActive = mode == themeState.themeMode
                        DropdownMenuItem(
                            text = {
                                Text(
                                    label,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                themeState.setThemeMode(mode)
                                showThemeMenu = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                themeOptions.forEach { (mode, label) ->
                    val isActive = mode == themeState.themeMode
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when (mode) {
                                    AppThemeMode.PROGRAMMER -> Color(0xFF7B61FF)
                                    AppThemeMode.DARK -> Color(0xFF4A90D9)
                                    AppThemeMode.LIGHT -> Color(0xFFFFB74D)
                                }
                            )
                            .then(
                                if (isActive) Modifier.padding(2.dp) else Modifier
                            )
                            .clickable {
                                themeState.setThemeMode(mode)
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            FilledTonalButton(
                onClick = { galleryLauncher.launch("image/*") },
                modifier = Modifier.width(200.dp)
            ) {
                Text(
                    if (themeState.backgroundImageUri != null) "🖼 Сменить фон" else "🖼 Выбрать фон",
                    fontSize = 13.sp
                )
            }

            if (themeState.backgroundImageUri != null) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(onClick = { themeState.setBackgroundImageUri(null) }) {
                    Text("Убрать фон", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
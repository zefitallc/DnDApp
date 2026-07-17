package com.zef.dndapp.ui.theme.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ModeSelectScreen(
    onMasterClick: () -> Unit,
    onPlayerClick: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        BackgroundImage()
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Твоя роль:",
                style = MaterialTheme.typography.headlineMedium
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = onMasterClick,
                modifier = Modifier.fillMaxWidth(0.6f)
            ) {
                Text("Мастер")
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onPlayerClick,
                modifier = Modifier.fillMaxWidth(0.6f)
            ) {
                Text("Игрок")
            }
        }
    }
}
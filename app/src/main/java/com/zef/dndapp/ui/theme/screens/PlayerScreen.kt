package com.zef.dndapp.ui.theme.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zef.dndapp.network.client.GameClient
import com.zef.dndapp.network.discovery.DiscoveryClient

@Composable
fun PlayerScreen() {

    var foundHost by remember {
        mutableStateOf("Searching...")
    }

    var status by remember {
        mutableStateOf("Not connected")
    }

    val client = remember {
        GameClient()
    }

    val discoveryClient = remember {
        DiscoveryClient()
    }

    LaunchedEffect(Unit) {

        discoveryClient.startListening {

            foundHost = it
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {

        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Text("Found Host:")

            Spacer(modifier = Modifier.height(8.dp))

            Text(foundHost)

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {

                    client.connect(foundHost) {

                        status = "Connected!"
                    }
                }
            ) {
                Text("Connect")
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(status)
        }
    }
}
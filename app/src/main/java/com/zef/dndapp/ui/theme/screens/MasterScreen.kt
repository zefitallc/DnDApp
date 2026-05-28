package com.zef.dndapp.ui.theme.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.zef.dndapp.network.discovery.DiscoveryServer
import com.zef.dndapp.network.discovery.NetworkUtils
import com.zef.dndapp.network.server.GameServer

@Composable
fun MasterScreen() {

    val ip = remember {
        NetworkUtils.getLocalIpAddress()
    }

    var status by remember {
        mutableStateOf("Starting server...")
    }

    val server = remember {
        GameServer()
    }

    val discoveryServer = remember {
        DiscoveryServer()
    }

    LaunchedEffect(Unit) {

        server.startServer {

            status = "Player connected!"
        }

        discoveryServer.startBroadcast()

        status = "Hosting on $ip:9999"
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {

        Text(status)
    }
}
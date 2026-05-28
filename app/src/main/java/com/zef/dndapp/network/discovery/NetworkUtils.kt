package com.zef.dndapp.network.discovery

import java.net.Inet4Address
import java.net.NetworkInterface

object NetworkUtils {

    fun getLocalIpAddress(): String {

        val interfaces = NetworkInterface.getNetworkInterfaces()

        for (networkInterface in interfaces) {

            val addresses = networkInterface.inetAddresses

            for (address in addresses) {

                if (!address.isLoopbackAddress &&
                    address is Inet4Address
                ) {

                    return address.hostAddress ?: "Unknown"
                }
            }
        }

        return "Unknown"
    }
}
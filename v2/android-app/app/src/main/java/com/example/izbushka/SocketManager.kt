package com.example.izbushka

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

object SocketManager {
    private var socket: Socket? = null
    private var outputStream: OutputStream? = null
    private var connectivityManager: ConnectivityManager? = null
    var currentIp: String = "192.168.4.1"
        private set

    fun isConnected(): Boolean {
        val s = socket
        return s != null && s.isConnected && !s.isClosed
    }

    @Suppress("DEPRECATION")
    private fun findWifiNetwork(cm: ConnectivityManager): Network? {
        for (network in cm.allNetworks) {
            val caps = cm.getNetworkCapabilities(network) ?: continue
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                return network
            }
        }
        return null
    }

    suspend fun connect(context: Context? = null, ip: String, port: Int = 8001): Boolean =
        withContext(Dispatchers.IO) {
            try {
                disconnect()

                val cm = context?.applicationContext
                    ?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                connectivityManager = cm

                val wifiNetwork = cm?.let { findWifiNetwork(it) }
                if (wifiNetwork != null) {
                    cm.bindProcessToNetwork(wifiNetwork)
                }

                val newSocket = wifiNetwork?.socketFactory?.createSocket() ?: Socket()
                newSocket.tcpNoDelay = true
                newSocket.connect(InetSocketAddress(ip, port), 2000)

                socket = newSocket
                outputStream = newSocket.getOutputStream()
                currentIp = ip
                true
            } catch (e: Exception) {
                e.printStackTrace()
                disconnect()
                false
            }
        }

    suspend fun sendCommand(command: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val out = outputStream ?: return@withContext false
            val formattedCommand = "$command\n"
            out.write(formattedCommand.toByteArray(Charsets.UTF_8))
            out.flush()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            disconnect()
            false
        }
    }

    fun disconnect() {
        try {
            outputStream?.close()
        } catch (_: Exception) {
        }
        try {
            socket?.close()
        } catch (_: Exception) {
        }
        try {
            connectivityManager?.bindProcessToNetwork(null)
        } catch (_: Exception) {
        }
        outputStream = null
        socket = null
    }
}

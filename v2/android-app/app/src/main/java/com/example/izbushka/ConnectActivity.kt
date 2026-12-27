package com.example.izbushka

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch

class ConnectActivity : AppCompatActivity() {
    private lateinit var textInputLayout: TextInputLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_connect)

        textInputLayout = findViewById(R.id.textInputLayout)
        textInputLayout.editText?.setText(SocketManager.currentIp)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        findViewById<Button>(R.id.bt_back).setOnClickListener {
            finish()
        }
    }

    private fun isValidIp(ip: String): Boolean {
        val ipRegex = "^((25[0-5]|(2[0-4]|1\\d|[1-9]|)\\d)\\.?\\b){4}$".toRegex()
        return ip.matches(ipRegex)
    }

    fun onConnectClick(view: View) {
        val ipAddress = textInputLayout.editText?.text.toString().trim()

        when {
            ipAddress.isEmpty() -> {
                textInputLayout.error = "Введите IP-адрес"
            }
            !isValidIp(ipAddress) -> {
                textInputLayout.error = "Неверный формат IP"
            }
            else -> {
                textInputLayout.error = null
                lifecycleScope.launch {
                    val connected = SocketManager.connect(applicationContext, ipAddress, 8001)
                    if (connected) {
                        SocketManager.sendCommand("PING")
                        Toast.makeText(
                            this@ConnectActivity,
                            "Подключено к $ipAddress:8001",
                            Toast.LENGTH_SHORT
                        ).show()
                        finish()
                    } else {
                        Toast.makeText(
                            this@ConnectActivity,
                            "Не удалось подключиться к $ipAddress:8001",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }
}

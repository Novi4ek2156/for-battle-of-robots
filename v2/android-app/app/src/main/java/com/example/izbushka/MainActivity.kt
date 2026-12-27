package com.example.izbushka

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvSpeed: TextView
    private lateinit var tvWeapon: TextView
    private lateinit var btnConnect: Button
    private lateinit var btnWeaponToggle: Button
    private lateinit var btnEstop: Button

    private var driveJob: Job? = null
    private var weaponEnabled = false
    private var weaponPower = 200
    private var speedIndex = 3
    private val speedModes = listOf(30, 50, 75, 100)
    private var estopActive = false
    private var isLandscape = false

    private var joyLeft = 0
    private var joyRight = 0

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        if (savedInstanceState != null) {
            weaponEnabled = savedInstanceState.getBoolean("weaponEnabled", false)
            weaponPower = savedInstanceState.getInt("weaponPower", 200)
            speedIndex = savedInstanceState.getInt("speedIndex", 3)
            estopActive = savedInstanceState.getBoolean("estopActive", false)
        }

        tvStatus = findViewById(R.id.tv_status)
        tvSpeed = findViewById(R.id.tv_speed)
        tvWeapon = findViewById(R.id.tv_weapon)
        btnConnect = findViewById(R.id.bt_connect)
        btnWeaponToggle = findViewById(R.id.bt_weapon_toggle)
        btnEstop = findViewById(R.id.bt_estop)

        val joystick = findViewById<JoystickView?>(R.id.joystick)
        isLandscape = joystick != null

        btnConnect.setOnClickListener {
            if (SocketManager.isConnected()) {
                SocketManager.disconnect()
                updateConnectionUi()
            } else {
                startActivity(Intent(this, ConnectActivity::class.java))
            }
        }

        if (joystick != null) {
            joystick.onMoveListener = { x, y ->
                if (x == 0f && y == 0f) {
                    joyLeft = 0
                    joyRight = 0
                    stopDriveLoop()
                } else {
                    val left = ((y + x).coerceIn(-1f, 1f) * 255f).toInt()
                    val right = ((y - x).coerceIn(-1f, 1f) * 255f).toInt()
                    joyLeft = left
                    joyRight = right
                    startJoystickLoop()
                }
            }
        } else {
            findViewById<Button?>(R.id.bt_fwd)?.let { setupHoldDriveButton(it, "FWD") }
            findViewById<Button?>(R.id.bt_back)?.let { setupHoldDriveButton(it, "BACK") }
            findViewById<Button?>(R.id.bt_left)?.let { setupHoldDriveButton(it, "LEFT") }
            findViewById<Button?>(R.id.bt_right)?.let { setupHoldDriveButton(it, "RIGHT") }
        }

        tvSpeed.text = "Скорость: ${speedModes[speedIndex]}%"
        findViewById<Button>(R.id.bt_speed).setOnClickListener {
            speedIndex = (speedIndex + 1) % speedModes.size
            val pct = speedModes[speedIndex]
            tvSpeed.text = "Скорость: $pct%"
            sendCmd("SPEED $pct")
        }

        val sbWeapon = findViewById<SeekBar>(R.id.sb_weapon)
        sbWeapon.progress = weaponPower
        updateWeaponUi()

        sbWeapon.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                weaponPower = progress
                updateWeaponUi()
                if (weaponEnabled && fromUser) {
                    sendCmd("WEAPON $weaponPower")
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        btnWeaponToggle.setOnClickListener {
            weaponEnabled = !weaponEnabled
            updateWeaponUi()
            if (weaponEnabled) {
                sendCmd("WEAPON $weaponPower")
            } else {
                sendCmd("WEAPON_OFF")
            }
        }

        updateEstopUi()
        btnEstop.setOnClickListener {
            estopActive = !estopActive
            if (estopActive) {
                driveJob?.cancel()
                weaponEnabled = false
                updateWeaponUi()
                updateEstopUi()
                sendCmd("ESTOP")
            } else {
                updateEstopUi()
                sendCmd("ESTOP_OFF")
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("weaponEnabled", weaponEnabled)
        outState.putInt("weaponPower", weaponPower)
        outState.putInt("speedIndex", speedIndex)
        outState.putBoolean("estopActive", estopActive)
    }

    override fun onResume() {
        super.onResume()
        updateConnectionUi()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupHoldDriveButton(button: Button, command: String) {
        button.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startDriveLoop(command)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    stopDriveLoop()
                    true
                }
                else -> false
            }
        }
    }

    private fun startDriveLoop(command: String) {
        if (!SocketManager.isConnected()) {
            Toast.makeText(this, "Сначала подключитесь к роботу", Toast.LENGTH_SHORT).show()
            return
        }
        driveJob?.cancel()
        driveJob = lifecycleScope.launch {
            while (isActive) {
                val ok = SocketManager.sendCommand(command)
                if (!ok) {
                    updateConnectionUi()
                    break
                }
                delay(120)
            }
        }
    }

    private fun startJoystickLoop() {
        if (!SocketManager.isConnected()) return
        if (driveJob?.isActive == true) return
        driveJob = lifecycleScope.launch {
            while (isActive) {
                val ok = SocketManager.sendCommand("DRIVE $joyLeft $joyRight")
                if (!ok) {
                    updateConnectionUi()
                    break
                }
                delay(80)
            }
        }
    }

    private fun stopDriveLoop() {
        driveJob?.cancel()
        driveJob = null
        sendCmd("STOP")
    }

    private fun sendCmd(cmd: String) {
        if (!SocketManager.isConnected()) return
        lifecycleScope.launch {
            val ok = SocketManager.sendCommand(cmd)
            if (!ok) updateConnectionUi()
        }
    }

    private fun updateWeaponUi() {
        val pct = weaponPower * 100 / 255
        tvWeapon.text = if (weaponEnabled) "Барабан: ВКЛ ($pct%)" else "Барабан: ВЫКЛ ($pct%)"
        if (isLandscape) {
            btnWeaponToggle.text = if (weaponEnabled) "ОРУЖИЕ\nВКЛ" else "ОРУЖИЕ\nВЫКЛ"
            val tintColor = if (weaponEnabled) R.color.accent else R.color.surface
            btnWeaponToggle.backgroundTintList = ContextCompat.getColorStateList(this, tintColor)
            val textColor = if (weaponEnabled) R.color.black else R.color.white
            btnWeaponToggle.setTextColor(ContextCompat.getColor(this, textColor))
        } else {
            btnWeaponToggle.text = if (weaponEnabled) "Остановить барабан" else "Включить барабан"
        }
    }

    private fun updateEstopUi() {
        if (isLandscape) {
            btnEstop.text = if (estopActive) "СНЯТЬ СТОП" else "СТОП"
        } else {
            btnEstop.text = if (estopActive) "Снять АВАР. СТОП" else "АВАРИЙНЫЙ СТОП"
        }
    }

    private fun updateConnectionUi() {
        if (SocketManager.isConnected()) {
            tvStatus.text = "Статус: подключено (${SocketManager.currentIp}:8001)"
            btnConnect.text = if (isLandscape) "Откл." else "Отключиться"
        } else {
            tvStatus.text = "Статус: не подключено"
            btnConnect.text = if (isLandscape) "Подключиться" else "Подключиться (Wi-Fi)"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        driveJob?.cancel()
        if (isFinishing) {
            SocketManager.disconnect()
        }
    }
}

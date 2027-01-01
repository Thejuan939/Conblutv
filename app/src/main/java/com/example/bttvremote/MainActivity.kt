package com.example.bttvremote

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.MotionEvent
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.bttvremote.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity(), HidController.Listener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var hid: HidController

    private val requestPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it }) {
            startHid()
        } else {
            setStatus("Permisos Bluetooth denegados.")
            Toast.makeText(this, "La app necesita permisos Bluetooth", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        hid = HidController(this, this)

        wireButtons()
        setControlsEnabled(false)
        setStatus("Sin conectar")

        binding.btnConnect.setOnClickListener { ensurePermissionsThenStart() }
        binding.btnDisconnect.setOnClickListener { hid.disconnect() }
        binding.btnPair.setOnClickListener {
            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }
    }

    private fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN)
        }

    private fun hasPermissions(): Boolean = requiredPermissions().all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensurePermissionsThenStart() {
        if (hasPermissions()) startHid() else requestPermissions.launch(requiredPermissions())
    }

    private fun startHid() {
        setStatus("Registrando mando...")
        if (!hid.register()) {
            setStatus("No se pudo iniciar el perfil HID.")
        }
    }

    @SuppressLint("MissingPermission")
    private fun pickDeviceAndConnect() {
        val devices = hid.bondedDevices()
        if (devices.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("Sin dispositivos emparejados")
                .setMessage("Primero empareja tu TV desde los ajustes de Bluetooth del telefono.")
                .setPositiveButton("Abrir ajustes") { _, _ ->
                    startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }
                .setNegativeButton("Cancelar", null)
                .show()
            return
        }

        val names = devices.map { d ->
            val name = try { d.name } catch (e: SecurityException) { null }
            "${name ?: "(sin nombre)"}\n${d.address}"
        }
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, names)

        AlertDialog.Builder(this)
            .setTitle("Elige tu TV")
            .setAdapter(adapter) { _, which ->
                val device = devices[which]
                setStatus("Conectando a ${safeName(device)}...")
                hid.connect(device)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun wireButtons() = with(binding) {
        // D-pad: pulsacion mantenida con auto-repeat.
        holdKeyboard(btnUp, HidConstants.KEY_UP)
        holdKeyboard(btnDown, HidConstants.KEY_DOWN)
        holdKeyboard(btnLeft, HidConstants.KEY_LEFT)
        holdKeyboard(btnRight, HidConstants.KEY_RIGHT)

        // Volumen: tambien conviene mantener pulsado.
        holdConsumer(btnVolUp, HidConstants.CONSUMER_VOLUME_UP)
        holdConsumer(btnVolDown, HidConstants.CONSUMER_VOLUME_DOWN)

        // Pulsacion simple (no tiene sentido repetir estas).
        btnOk.setOnClickListener { hid.sendKeyboard(HidConstants.KEY_ENTER) }
        btnBack.setOnClickListener { hid.sendConsumer(HidConstants.CONSUMER_BACK) }
        btnHome.setOnClickListener { hid.sendConsumer(HidConstants.CONSUMER_HOME) }
        btnMute.setOnClickListener { hid.sendConsumer(HidConstants.CONSUMER_MUTE) }
        btnPlayPause.setOnClickListener { hid.sendConsumer(HidConstants.CONSUMER_PLAY_PAUSE) }
    }

    /**
     * Mantiene pulsada una tecla de teclado mientras el dedo este sobre el boton.
     * Al soltar (o cancelar) suelta la tecla.
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun holdKeyboard(view: android.view.View, keyCode: Byte) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    hid.startRepeatKeyboard(keyCode)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    hid.releaseHeld()
                    v.performClick()
                    true
                }
                else -> false
            }
        }
    }

    /** Igual que holdKeyboard pero para teclas de consumer control. */
    @SuppressLint("ClickableViewAccessibility")
    private fun holdConsumer(view: android.view.View, usage: Int) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    hid.startRepeatConsumer(usage)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    hid.releaseHeld()
                    v.performClick()
                    true
                }
                else -> false
            }
        }
    }

    private fun setControlsEnabled(enabled: Boolean) = with(binding) {
        val all = listOf(
            btnUp, btnDown, btnLeft, btnRight, btnOk, btnBack, btnHome,
            btnVolUp, btnVolDown, btnMute, btnPlayPause
        )
        all.forEach { it.isEnabled = enabled }
        btnDisconnect.isEnabled = enabled
    }

    private fun setStatus(text: String) {
        binding.txtStatus.text = getString(R.string.status_fmt, text)
    }

    private fun safeName(device: BluetoothDevice?): String = try {
        device?.name ?: device?.address ?: "dispositivo"
    } catch (e: SecurityException) {
        device?.address ?: "dispositivo"
    }

    // ---------------- HidController.Listener ----------------

    override fun onRegistered() {
        setStatus("Mando listo. Elige tu TV.")
        pickDeviceAndConnect()
    }

    override fun onUnregistered() {
        setStatus("Mando no registrado")
        setControlsEnabled(false)
    }

    override fun onConnectionStateChanged(device: BluetoothDevice?, connected: Boolean) {
        if (connected) {
            setStatus("Conectado a ${safeName(device)}")
            setControlsEnabled(true)
        } else {
            setStatus("Desconectado")
            setControlsEnabled(false)
        }
    }

    override fun onError(message: String) {
        setStatus(message)
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        hid.unregister()
        super.onDestroy()
    }
}

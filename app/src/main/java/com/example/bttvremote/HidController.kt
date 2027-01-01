package com.example.bttvremote

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.Executors

/**
 * Gestiona el rol "Bluetooth HID Device": registra la app como un mando,
 * mantiene la conexion con la TV y envia pulsaciones de teclas.
 *
 * Ciclo de vida:
 *   register()  -> obtiene el proxy del perfil y se registra como HID device
 *   connect()   -> inicia conexion con un dispositivo ya emparejado (la TV)
 *   sendKey*()  -> envia una pulsacion (press) seguida de una liberacion (release)
 *   unregister()-> libera el perfil
 */
@SuppressLint("MissingPermission") // Los permisos se piden en MainActivity antes de usar esto.
class HidController(
    private val context: Context,
    private val listener: Listener
) {

    interface Listener {
        fun onRegistered()
        fun onUnregistered()
        fun onConnectionStateChanged(device: BluetoothDevice?, connected: Boolean)
        fun onError(message: String)
    }

    private val adapter: BluetoothAdapter? =
        BluetoothAdapter.getDefaultAdapter()

    private var hidDevice: BluetoothHidDevice? = null
    private var connectedDevice: BluetoothDevice? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private var repeatRunnable: Runnable? = null

    val isConnected: Boolean get() = connectedDevice != null

    // -------- Metadatos SDP que la TV ve al emparejar --------
    private val sdpSettings = BluetoothHidDeviceAppSdpSettings(
        "BT TV Remote",                 // nombre
        "Mando de navegacion para Android TV", // descripcion
        "ExampleApps",                  // proveedor
        BluetoothHidDevice.SUBCLASS1_COMBO, // teclado + puntero combo
        HidConstants.REPORT_DESCRIPTOR
    )

    // QoS por defecto; null deja que el sistema decida valores razonables.
    private val qosIn = BluetoothHidDeviceAppQosSettings(
        BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
        800, 9, 0, 11250, BluetoothHidDeviceAppQosSettings.MAX
    )
    private val qosOut = BluetoothHidDeviceAppQosSettings(
        BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
        800, 9, 0, 11250, BluetoothHidDeviceAppQosSettings.MAX
    )

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            hidDevice = proxy as BluetoothHidDevice
            val ok = hidDevice?.registerApp(
                sdpSettings, qosIn, qosOut, executor, hidCallback
            ) ?: false
            if (!ok) post { listener.onError("No se pudo registrar el perfil HID.") }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = null
                connectedDevice = null
                post { listener.onUnregistered() }
            }
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            post {
                if (registered) listener.onRegistered() else listener.onUnregistered()
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedDevice = device
                    post { listener.onConnectionStateChanged(device, true) }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (device == connectedDevice) connectedDevice = null
                    post { listener.onConnectionStateChanged(device, false) }
                }
            }
        }
    }

    /** Obtiene el proxy del perfil HID y arranca el registro. */
    fun register(): Boolean {
        val a = adapter ?: run {
            listener.onError("Este dispositivo no tiene Bluetooth.")
            return false
        }
        if (!a.isEnabled) {
            listener.onError("Bluetooth esta apagado.")
            return false
        }
        return a.getProfileProxy(context, serviceListener, BluetoothProfile.HID_DEVICE)
    }

    fun unregister() {
        try {
            connectedDevice?.let { hidDevice?.disconnect(it) }
            hidDevice?.unregisterApp()
            adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hidDevice)
        } catch (e: Exception) {
            Log.w(TAG, "unregister: ${e.message}")
        } finally {
            hidDevice = null
            connectedDevice = null
        }
    }

    /** Dispositivos ya emparejados con este telefono. */
    fun bondedDevices(): List<BluetoothDevice> =
        adapter?.bondedDevices?.toList() ?: emptyList()

    fun connect(device: BluetoothDevice): Boolean {
        val hid = hidDevice ?: run {
            listener.onError("El perfil HID aun no esta listo.")
            return false
        }
        return hid.connect(device)
    }

    fun disconnect() {
        connectedDevice?.let { hidDevice?.disconnect(it) }
    }

    // ---------------- Envio de teclas (pulsacion simple) ----------------

    /** Envia una tecla de teclado: press + release inmediato. */
    fun sendKeyboard(keyCode: Byte) {
        if (!keyboardDown(keyCode)) return
        mainHandler.postDelayed({ keyboardUp() }, KEY_HOLD_MS)
    }

    /** Envia una tecla de consumer control: press + release inmediato. */
    fun sendConsumer(usage: Int) {
        if (!consumerDown(usage)) return
        mainHandler.postDelayed({ consumerUp() }, KEY_HOLD_MS)
    }

    // ---------------- Pulsacion mantenida (auto-repeat) ----------------

    /**
     * Mantiene pulsada una tecla de teclado con auto-repeat.
     * Llama a releaseHeld() al soltar el boton.
     */
    fun startRepeatKeyboard(keyCode: Byte) {
        if (!keyboardDown(keyCode)) return
        scheduleRepeat { keyboardDown(keyCode) }
    }

    /** Igual que startRepeatKeyboard pero para consumer control. */
    fun startRepeatConsumer(usage: Int) {
        if (!consumerDown(usage)) return
        scheduleRepeat { consumerDown(usage) }
    }

    /** Detiene el auto-repeat y suelta la tecla. */
    fun releaseHeld() {
        repeatRunnable?.let { mainHandler.removeCallbacks(it) }
        repeatRunnable = null
        keyboardUp()
        consumerUp()
    }

    private fun scheduleRepeat(repeatAction: () -> Boolean) {
        repeatRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = object : Runnable {
            override fun run() {
                if (!repeatAction()) {
                    releaseHeld()
                    return
                }
                mainHandler.postDelayed(this, REPEAT_INTERVAL_MS)
            }
        }
        repeatRunnable = runnable
        mainHandler.postDelayed(runnable, REPEAT_DELAY_MS)
    }

    // ---------------- Reportes de bajo nivel ----------------

    private fun keyboardDown(keyCode: Byte): Boolean {
        val hid = hidDevice ?: return false
        val device = connectedDevice ?: run {
            listener.onError("No hay TV conectada.")
            return false
        }
        val press = ByteArray(8).also { it[2] = keyCode }
        return hid.sendReport(device, HidConstants.REPORT_ID_KEYBOARD, press)
    }

    private fun keyboardUp() {
        val hid = hidDevice ?: return
        val device = connectedDevice ?: return
        hid.sendReport(device, HidConstants.REPORT_ID_KEYBOARD, ByteArray(8))
    }

    private fun consumerDown(usage: Int): Boolean {
        val hid = hidDevice ?: return false
        val device = connectedDevice ?: run {
            listener.onError("No hay TV conectada.")
            return false
        }
        val press = byteArrayOf(
            (usage and 0xFF).toByte(),
            ((usage shr 8) and 0xFF).toByte()
        )
        return hid.sendReport(device, HidConstants.REPORT_ID_CONSUMER, press)
    }

    private fun consumerUp() {
        val hid = hidDevice ?: return
        val device = connectedDevice ?: return
        hid.sendReport(device, HidConstants.REPORT_ID_CONSUMER, byteArrayOf(0, 0))
    }

    private fun post(action: () -> Unit) = mainHandler.post(action)

    companion object {
        private const val TAG = "HidController"
        private const val KEY_HOLD_MS = 40L
        private const val REPEAT_DELAY_MS = 400L     // espera antes del primer repeat
        private const val REPEAT_INTERVAL_MS = 120L  // ritmo del auto-repeat
    }
}

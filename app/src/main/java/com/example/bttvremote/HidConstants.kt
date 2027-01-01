package com.example.bttvremote

/**
 * Descriptor HID y codigos de uso para el mando de TV.
 *
 * Declaramos DOS dispositivos logicos dentro del mismo descriptor,
 * distinguidos por Report ID:
 *
 *   Report ID 1 -> Teclado estandar (Keyboard, Usage Page 0x07).
 *                  Lo usamos para D-pad (flechas), OK (Enter), Back (Esc).
 *
 *   Report ID 2 -> Consumer Control (Usage Page 0x0C).
 *                  Lo usamos para Volumen +/-, Mute, Play/Pause, Home.
 *                  Las TV Android reconocen estas teclas "multimedia".
 *
 * Formato de cada report enviado con BluetoothHidDevice.sendReport(device, id, data):
 *
 *   Teclado (id=1), 8 bytes:
 *     [0] modificadores (0 = ninguno)
 *     [1] reservado (0)
 *     [2..7] hasta 6 keycodes simultaneos. Usamos solo [2].
 *
 *   Consumer (id=2), 2 bytes:
 *     [0..1] usage de 16 bits en little-endian (bitmask de una sola tecla).
 */
object HidConstants {

    const val REPORT_ID_KEYBOARD = 1
    const val REPORT_ID_CONSUMER = 2

    // -------- Keycodes de teclado (Usage Page 0x07) --------
    const val KEY_NONE: Byte = 0x00
    const val KEY_ENTER: Byte = 0x28        // OK / Center
    const val KEY_ESCAPE: Byte = 0x29       // Back
    const val KEY_RIGHT: Byte = 0x4F
    const val KEY_LEFT: Byte = 0x50
    const val KEY_DOWN: Byte = 0x51
    const val KEY_UP: Byte = 0x52

    // -------- Usages de Consumer Control (Usage Page 0x0C) --------
    // Valores de 16 bits; se envian en little-endian.
    const val CONSUMER_NONE = 0x0000
    const val CONSUMER_PLAY_PAUSE = 0x00CD
    const val CONSUMER_MUTE = 0x00E2
    const val CONSUMER_VOLUME_UP = 0x00E9
    const val CONSUMER_VOLUME_DOWN = 0x00EA
    const val CONSUMER_HOME = 0x0223        // AC Home
    const val CONSUMER_BACK = 0x0224        // AC Back

    /**
     * Descriptor de reporte HID (raw). Es la "declaracion" que ve la TV
     * para entender que tipo de mando somos y como interpretar los bytes.
     */
    val REPORT_DESCRIPTOR = byteArrayOf(
        // ===== Collection: Keyboard (Report ID 1) =====
        0x05.toByte(), 0x01.toByte(),             // Usage Page (Generic Desktop)
        0x09.toByte(), 0x06.toByte(),             // Usage (Keyboard)
        0xA1.toByte(), 0x01.toByte(),             // Collection (Application)
        0x85.toByte(), REPORT_ID_KEYBOARD.toByte(), //   Report ID (1)
        // Modificadores (8 bits)
        0x05.toByte(), 0x07.toByte(),             //   Usage Page (Key Codes)
        0x19.toByte(), 0xE0.toByte(),             //   Usage Minimum (224)
        0x29.toByte(), 0xE7.toByte(),             //   Usage Maximum (231)
        0x15.toByte(), 0x00.toByte(),             //   Logical Minimum (0)
        0x25.toByte(), 0x01.toByte(),             //   Logical Maximum (1)
        0x75.toByte(), 0x01.toByte(),             //   Report Size (1)
        0x95.toByte(), 0x08.toByte(),             //   Report Count (8)
        0x81.toByte(), 0x02.toByte(),             //   Input (Data, Variable, Absolute)
        // Byte reservado
        0x95.toByte(), 0x01.toByte(),             //   Report Count (1)
        0x75.toByte(), 0x08.toByte(),             //   Report Size (8)
        0x81.toByte(), 0x03.toByte(),             //   Input (Constant) -> reservado
        // 6 keycodes
        0x95.toByte(), 0x06.toByte(),             //   Report Count (6)
        0x75.toByte(), 0x08.toByte(),             //   Report Size (8)
        0x15.toByte(), 0x00.toByte(),             //   Logical Minimum (0)
        0x25.toByte(), 0x65.toByte(),             //   Logical Maximum (101)
        0x05.toByte(), 0x07.toByte(),             //   Usage Page (Key Codes)
        0x19.toByte(), 0x00.toByte(),             //   Usage Minimum (0)
        0x29.toByte(), 0x65.toByte(),             //   Usage Maximum (101)
        0x81.toByte(), 0x00.toByte(),             //   Input (Data, Array)
        0xC0.toByte(),                            // End Collection

        // ===== Collection: Consumer Control (Report ID 2) =====
        0x05.toByte(), 0x0C.toByte(),             // Usage Page (Consumer)
        0x09.toByte(), 0x01.toByte(),             // Usage (Consumer Control)
        0xA1.toByte(), 0x01.toByte(),             // Collection (Application)
        0x85.toByte(), REPORT_ID_CONSUMER.toByte(), //   Report ID (2)
        0x15.toByte(), 0x00.toByte(),             //   Logical Minimum (0)
        0x26.toByte(), 0xFF.toByte(), 0x03.toByte(), // Logical Maximum (0x3FF)
        0x19.toByte(), 0x00.toByte(),             //   Usage Minimum (0)
        0x2A.toByte(), 0xFF.toByte(), 0x03.toByte(), // Usage Maximum (0x3FF)
        0x75.toByte(), 0x10.toByte(),             //   Report Size (16)
        0x95.toByte(), 0x01.toByte(),             //   Report Count (1)
        0x81.toByte(), 0x00.toByte(),             //   Input (Data, Array)
        0xC0.toByte()                             // End Collection
    )
}

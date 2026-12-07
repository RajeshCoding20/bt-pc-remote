package com.btpcremote.hid

/**
 * USB HID Usage Tables (Consumer page, 0x0C) codes for the media transport
 * keys sent via [HidReportDescriptor.ID_CONSUMER]. Mirrors [HidKeyCodes] in
 * shape: a flat set of usage byte constants the UI and [HidBridge] share.
 */
object ConsumerControlCodes {
    const val NONE: Byte = 0x00
    const val PLAY_PAUSE: Byte = 0xCD.toByte()
    const val SCAN_NEXT_TRACK: Byte = 0xB5.toByte()
    const val SCAN_PREVIOUS_TRACK: Byte = 0xB6.toByte()
    const val STOP: Byte = 0xB7.toByte()
    const val MUTE: Byte = 0xE2.toByte()
    const val VOLUME_INCREMENT: Byte = 0xE9.toByte()
    const val VOLUME_DECREMENT: Byte = 0xEA.toByte()
}

/**
 * USB HID Usage Tables (Generic Desktop page, 0x01) System Control codes sent
 * via [HidReportDescriptor.ID_SYSTEM]. These trigger whatever the *host OS*
 * has configured for that control (e.g. Windows' own power-button action) -
 * they are not a guaranteed "force shutdown", so treat them as requests, not
 * commands. Windows-only per the project spec; other platforms may ignore
 * this collection entirely.
 */
object SystemControlCodes {
    const val NONE: Byte = 0x00
    const val POWER_DOWN: Byte = 0x81.toByte()
    const val SLEEP: Byte = 0x82.toByte()
    const val COLD_RESTART: Byte = 0x8E.toByte()
}

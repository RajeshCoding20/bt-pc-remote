package com.btpcremote.hid

/**
 * Combo HID report descriptor: a standard boot keyboard (Report ID 1), a
 * standard relative-pointer mouse with a scroll wheel (Report ID 2), a
 * Consumer Control collection for media transport keys (Report ID 3), and a
 * Generic Desktop System Control collection for power actions (Report ID 4) -
 * all declared under one device the way any generic Bluetooth HID
 * keyboard+mouse+media combo advertises itself. These bytes follow the USB
 * HID Usage Tables specification directly and are not copied from any other
 * project.
 */
object HidReportDescriptor {

    const val ID_KEYBOARD: Byte = 1
    const val ID_MOUSE: Byte = 2
    const val ID_CONSUMER: Byte = 3
    const val ID_SYSTEM: Byte = 4

    /** Size in bytes of the input report body that follows the report-ID byte. */
    const val KEYBOARD_REPORT_SIZE = 8 // modifiers(1) + reserved(1) + 6 key slots
    const val MOUSE_REPORT_SIZE = 4    // buttons(1) + dx(1) + dy(1) + wheel(1)

    // Both Consumer Control and System Control are declared as a single-byte
    // "array selector" field (same pattern as the keyboard's own key array):
    // the byte's value IS the active usage code, and 0x00 means "nothing
    // pressed" - so sending 0x00 after a control code releases it, exactly
    // like releaseAllKeys() does for the keyboard collection.
    const val CONSUMER_REPORT_SIZE = 1
    const val SYSTEM_REPORT_SIZE = 1

    val DESCRIPTOR: ByteArray = byteArrayOf(
        // ---- Keyboard collection (Report ID 1) ----
        0x05, 0x01,             // Usage Page (Generic Desktop)
        0x09, 0x06,             // Usage (Keyboard)
        0xA1.toByte(), 0x01,    // Collection (Application)
        0x85.toByte(), ID_KEYBOARD,  //   Report ID (1)
        0x05, 0x07,             //   Usage Page (Key Codes)
        0x19, 0xE0.toByte(),    //   Usage Minimum (224 = Left Control)
        0x29, 0xE7.toByte(),    //   Usage Maximum (231 = Right GUI)
        0x15, 0x00,             //   Logical Minimum (0)
        0x25, 0x01,             //   Logical Maximum (1)
        0x75, 0x01,             //   Report Size (1)
        0x95.toByte(), 0x08,    //   Report Count (8)
        0x81.toByte(), 0x02,    //   Input (Data, Variable, Absolute) - modifier byte
        0x95.toByte(), 0x01,    //   Report Count (1)
        0x75, 0x08,             //   Report Size (8)
        0x81.toByte(), 0x01,    //   Input (Constant) - reserved byte
        0x95.toByte(), 0x05,    //   Report Count (5)
        0x75, 0x01,             //   Report Size (1)
        0x05, 0x08,             //   Usage Page (LEDs)
        0x19, 0x01,             //   Usage Minimum (Num Lock)
        0x29, 0x05,             //   Usage Maximum (Kana)
        0x91.toByte(), 0x02,    //   Output (Data, Variable, Absolute) - LED report
        0x95.toByte(), 0x01,    //   Report Count (1)
        0x75, 0x03,             //   Report Size (3)
        0x91.toByte(), 0x01,    //   Output (Constant) - LED padding
        0x95.toByte(), 0x06,    //   Report Count (6)
        0x75, 0x08,             //   Report Size (8)
        0x15, 0x00,             //   Logical Minimum (0)
        0x25, 0x65,             //   Logical Maximum (101)
        0x05, 0x07,             //   Usage Page (Key Codes)
        0x19, 0x00,             //   Usage Minimum (0)
        0x29, 0x65,             //   Usage Maximum (101)
        0x81.toByte(), 0x00,    //   Input (Data, Array) - up to 6 simultaneous keys
        0xC0.toByte(),          // End Collection

        // ---- Mouse collection (Report ID 2) ----
        0x05, 0x01,             // Usage Page (Generic Desktop)
        0x09, 0x02,             // Usage (Mouse)
        0xA1.toByte(), 0x01,    // Collection (Application)
        0x09, 0x01,             //   Usage (Pointer)
        0xA1.toByte(), 0x00,    //   Collection (Physical)
        0x85.toByte(), ID_MOUSE,     //     Report ID (2)
        0x05, 0x09,             //     Usage Page (Buttons)
        0x19, 0x01,             //     Usage Minimum (Button 1 / Left)
        0x29, 0x03,             //     Usage Maximum (Button 3 / Middle)
        0x15, 0x00,             //     Logical Minimum (0)
        0x25, 0x01,             //     Logical Maximum (1)
        0x95.toByte(), 0x03,    //     Report Count (3)
        0x75, 0x01,             //     Report Size (1)
        0x81.toByte(), 0x02,    //     Input (Data, Variable, Absolute) - button bits
        0x95.toByte(), 0x01,    //     Report Count (1)
        0x75, 0x05,             //     Report Size (5)
        0x81.toByte(), 0x01,    //     Input (Constant) - padding
        0x05, 0x01,             //     Usage Page (Generic Desktop)
        0x09, 0x30,             //     Usage (X)
        0x09, 0x31,             //     Usage (Y)
        0x09, 0x38,             //     Usage (Wheel)
        0x15, 0x81.toByte(),    //     Logical Minimum (-127)
        0x25, 0x7F,             //     Logical Maximum (127)
        0x75, 0x08,             //     Report Size (8)
        0x95.toByte(), 0x03,    //     Report Count (3)
        0x81.toByte(), 0x06,    //     Input (Data, Variable, Relative) - dx, dy, wheel
        0xC0.toByte(),          //   End Collection
        0xC0.toByte(),          // End Collection

        // ---- Consumer Control collection (Report ID 3) - media transport ----
        0x05, 0x0C,             // Usage Page (Consumer)
        0x09, 0x01,             // Usage (Consumer Control)
        0xA1.toByte(), 0x01,    // Collection (Application)
        0x85.toByte(), ID_CONSUMER,  //   Report ID (3)
        0x19, 0x00,             //   Usage Minimum (0)
        0x29, 0xFF.toByte(),    //   Usage Maximum (255) - covers every Consumer usage we send
        0x15, 0x00,             //   Logical Minimum (0)
        0x26, 0xFF.toByte(), 0x00,  //   Logical Maximum (255) - 2-byte form avoids sign ambiguity
        0x95.toByte(), 0x01,    //   Report Count (1)
        0x75, 0x08,             //   Report Size (8)
        0x81.toByte(), 0x00,    //   Input (Data, Array, Absolute) - active control, 0 = none
        0xC0.toByte(),          // End Collection

        // ---- System Control collection (Report ID 4) - power actions ----
        0x05, 0x01,             // Usage Page (Generic Desktop)
        0x09, 0x80.toByte(),    // Usage (System Control)
        0xA1.toByte(), 0x01,    // Collection (Application)
        0x85.toByte(), ID_SYSTEM,    //   Report ID (4)
        0x19, 0x00,             //   Usage Minimum (0)
        0x29, 0x8F.toByte(),    //   Usage Maximum (0x8F = System Warm Restart)
        0x15, 0x00,             //   Logical Minimum (0)
        0x26, 0x8F.toByte(), 0x00,  //   Logical Maximum (143) - 2-byte form avoids sign ambiguity
        0x95.toByte(), 0x01,    //   Report Count (1)
        0x75, 0x08,             //   Report Size (8)
        0x81.toByte(), 0x00,    //   Input (Data, Array, Absolute) - active control, 0 = none
        0xC0.toByte()           // End Collection
    )
}

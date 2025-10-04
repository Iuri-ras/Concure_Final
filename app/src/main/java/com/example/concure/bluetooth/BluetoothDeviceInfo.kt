package com.example.concure.bluetooth

import android.bluetooth.BluetoothDevice

/**
 * Data class to hold Bluetooth device information
 */
data class BluetoothDeviceInfo(
    val name: String?,
    val address: String,
    val rssi: Int = 0
) {
    companion object {
        fun fromBluetoothDevice(device: BluetoothDevice, rssi: Int = 0): BluetoothDeviceInfo {
            return try {
                BluetoothDeviceInfo(
                    name = device.name ?: "Unknown Device",
                    address = device.address,
                    rssi = rssi
                )
            } catch (e: SecurityException) {
                // Handle case where we don't have permission to access device name
                BluetoothDeviceInfo(
                    name = "Unknown Device",
                    address = device.address,
                    rssi = rssi
                )
            }
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as BluetoothDeviceInfo

        if (address != other.address) return false

        return true
    }

    override fun hashCode(): Int {
        return address.hashCode()
    }

    override fun toString(): String {
        return "${name ?: "Unknown Device"} ($address) - ${rssi}dBm"
    }
}

/**
 * Extension function to convert BluetoothDevice to BluetoothDeviceInfo
 */
fun BluetoothDevice.toDeviceInfo(rssi: Int = 0): BluetoothDeviceInfo {
    return BluetoothDeviceInfo.fromBluetoothDevice(this, rssi)
}

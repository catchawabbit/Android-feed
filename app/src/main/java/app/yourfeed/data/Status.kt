package app.yourfeed.data

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

data class DeviceBattery(val name: String, val level: Int, val kind: Kind) {
    enum class Kind { Earbuds, Watch, Other }
}

data class Status(
    val phoneBattery: Int,
    val charging: Boolean,
    val nextAlarm: ZonedDateTime?,
    val devices: List<DeviceBattery>,
)

object StatusSource {
    fun read(context: Context): Status {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plugged = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val alarm = context.getSystemService(AlarmManager::class.java).nextAlarmClock
        return Status(
            phoneBattery = if (level >= 0) level * 100 / scale else -1,
            charging = plugged,
            nextAlarm = alarm?.let { Instant.ofEpochMilli(it.triggerTime).atZone(ZoneId.systemDefault()) },
            devices = devices(context),
        )
    }

    /**
     * Battery of connected Bluetooth devices that report it (most earbuds do).
     * Android has no public call for this, so it uses the same hidden method the system settings use,
     * and simply shows nothing if a future Android version removes it.
     */
    @SuppressLint("MissingPermission")
    private fun devices(context: Context): List<DeviceBattery> {
        if (!Access.bluetooth(context)) return emptyList()
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return emptyList()
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("getBatteryLevel")
            val connected = BluetoothDevice::class.java.getMethod("isConnected")
            adapter.bondedDevices.orEmpty().mapNotNull { device ->
                if (connected.invoke(device) != true) return@mapNotNull null
                val level = method.invoke(device) as? Int ?: return@mapNotNull null
                if (level !in 0..100) return@mapNotNull null
                val major = device.bluetoothClass?.majorDeviceClass
                val kind = when (major) {
                    android.bluetooth.BluetoothClass.Device.Major.AUDIO_VIDEO -> DeviceBattery.Kind.Earbuds
                    android.bluetooth.BluetoothClass.Device.Major.WEARABLE -> DeviceBattery.Kind.Watch
                    else -> DeviceBattery.Kind.Other
                }
                DeviceBattery(device.alias ?: device.name ?: "Device", level, kind)
            }
        }.getOrDefault(emptyList())
    }
}

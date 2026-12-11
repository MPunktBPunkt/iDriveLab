package lab.idrive.console.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import java.util.UUID

data class BtDevice(
    val name: String,
    val address: String,
    val bonded: Boolean,
)

object LinkPorts {
    /** Documented SPP channel. iDriveSim BT-PARAMETERS. Not re-measured in this repository. */
    const val RFCOMM_CHANNEL = 6
    const val RFCOMM_CHANNEL_ALT = 10

    val RFCOMM_CHANNELS = intArrayOf(RFCOMM_CHANNEL, RFCOMM_CHANNEL_ALT)

    val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
}

object RfcommSockets {
    fun openChannel(device: BluetoothDevice, channel: Int): android.bluetooth.BluetoothSocket {
        val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
        return method.invoke(device, channel) as android.bluetooth.BluetoothSocket
    }

    fun openSppRecord(device: BluetoothDevice): android.bluetooth.BluetoothSocket {
        return device.createRfcommSocketToServiceRecord(LinkPorts.SPP_UUID)
    }
}

class BluetoothCatalog(private val context: Context) {
    fun adapter(): BluetoothAdapter? {
        return context.getSystemService(BluetoothManager::class.java)?.adapter
    }

    @SuppressLint("MissingPermission")
    fun aclConnected(device: BluetoothDevice): Boolean {
        return runCatching {
            val method = BluetoothDevice::class.java.getMethod("isConnected")
            method.invoke(device) as Boolean
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun bonded(): List<BtDevice> {
        val adapter = adapter() ?: return emptyList()
        return adapter.bondedDevices.orEmpty().map { device -> device.toRow(bonded = true) }
    }

    @SuppressLint("MissingPermission")
    fun discoveryReceiver(onDevice: (BtDevice) -> Unit, onFinished: () -> Unit): BroadcastReceiver {
        return object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device = if (Build.VERSION.SDK_INT >= 33) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        if (device != null) {
                            onDevice(device.toRow(bonded = false))
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> onFinished()
                }
            }
        }
    }

    fun register(receiver: BroadcastReceiver) {
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
    }

    fun unregister(receiver: BroadcastReceiver) {
        runCatching { context.unregisterReceiver(receiver) }
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toRow(bonded: Boolean): BtDevice {
        val label = name?.takeIf { it.isNotBlank() } ?: "(ohne Namen)"
        return BtDevice(name = label, address = address, bonded = bonded)
    }
}

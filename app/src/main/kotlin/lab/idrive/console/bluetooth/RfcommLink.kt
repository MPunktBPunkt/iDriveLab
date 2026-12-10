package lab.idrive.console.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import lab.idrive.capture.CapturePipeline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Opens one RFCOMM socket and feeds bytes into [CapturePipeline].
 * The connect path writes the BCL INIT magic. Later writes are menu data and
 * register reads. This class does not sign a challenge.
 */
class RfcommLink(
    private val adapter: BluetoothAdapter,
    private val device: BluetoothDevice,
    private val socket: BluetoothSocket,
    private val channel: Int?,
    private val pipeline: CapturePipeline,
    private val onOpen: () -> Unit,
) {
    fun close() {
        runCatching { socket.close() }
    }

    fun send(bytes: ByteArray): Boolean {
        if (!socket.isConnected) {
            return false
        }
        return try {
            synchronized(socket) {
                socket.outputStream.write(bytes)
                socket.outputStream.flush()
            }
            pipeline.outbound(bytes)
            true
        } catch (error: Exception) {
            pipeline.fault(error.message ?: "Schreiben fehlgeschlagen")
            false
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun run() = withContext(Dispatchers.IO) {
        adapter.cancelDiscovery()
        var failure: String? = null
        try {
            val killer = launch {
                delay(20_000)
                if (!socket.isConnected) {
                    close()
                }
            }
            try {
                socket.connect()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failure = error.message ?: error.javaClass.simpleName
                pipeline.fault(failure)
            } finally {
                killer.cancel()
            }
            if (failure == null) {
                onOpen()
                pipeline.rfcommOpen(channel)
                val init = pipeline.initMagic()
                socket.outputStream.write(init)
                socket.outputStream.flush()
                pipeline.outbound(init)
                val buffer = ByteArray(2048)
                val input = socket.inputStream
                while (isActive) {
                    val count = input.read(buffer)
                    if (count < 0) {
                        break
                    }
                    if (count > 0) {
                        pipeline.inbound(buffer.copyOf(count))
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            failure = error.message ?: error.javaClass.simpleName
            pipeline.fault(failure)
        } finally {
            close()
            pipeline.close(failure ?: "socket closed")
        }
    }
}

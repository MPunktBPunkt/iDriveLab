package lab.idrive.console.tunnel

import lab.idrive.capture.CapturePipeline
import lab.idrive.console.link.ResearchLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Raw Etch over TCP to myBMW's localhost car proxy (no BCL INIT).
 */
class TcpTunnelLink(
    private val host: String,
    private val port: Int,
    private val brandHint: String?,
    private val pipeline: CapturePipeline,
    private val onOpen: () -> Unit,
) : ResearchLink {
    override val capture: CapturePipeline get() = pipeline
    private val socket = Socket()
    @Volatile
    private var open = false

    override fun close() {
        runCatching { socket.close() }
        open = false
    }

    override fun send(bytes: ByteArray): Boolean {
        if (!socket.isConnected) {
            return false
        }
        return try {
            synchronized(socket) {
                socket.getOutputStream().write(bytes)
                socket.getOutputStream().flush()
            }
            pipeline.outbound(bytes)
            true
        } catch (error: Exception) {
            pipeline.fault(error.message ?: "Schreiben fehlgeschlagen")
            false
        }
    }

    suspend fun run(connectTimeoutMs: Int = 4_000) = withContext(Dispatchers.IO) {
        coroutineScope {
        var failure: String? = null
        try {
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress(host, port), connectTimeoutMs)
            open = true
            onOpen()
            pipeline.tcpTunnelOpen(host, port, brandHint)
            var sawHeadUnitBytes = false
            val quiet = launch {
                delay(30_000)
                if (!sawHeadUnitBytes) {
                    pipeline.fault(
                        "30 s keine Bytes vom Tunnel (auch nach Etch-Ping). myBMW muss am Fahrzeug " +
                            "verbunden sein (Car Accessory / Connected).",
                    )
                    close()
                }
            }
            val buffer = ByteArray(8192)
            val input = socket.getInputStream()
            try {
                while (isActive && socket.isConnected) {
                    val count = input.read(buffer)
                    if (count < 0) {
                        break
                    }
                    if (count > 0) {
                        sawHeadUnitBytes = true
                        quiet.cancel()
                        pipeline.inbound(buffer.copyOf(count))
                    }
                }
            } finally {
                quiet.cancel()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            failure = error.message ?: error.javaClass.simpleName
            pipeline.fault(failure)
        } finally {
            close()
            pipeline.close(failure ?: "tunnel closed")
        }
        }
    }
}
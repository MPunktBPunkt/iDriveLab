package lab.idrive.runtime

import lab.idrive.domain.BasicCdsValues
import lab.idrive.domain.CdsSubscribeCadence
import lab.idrive.protocol.etch.KnownRegisters
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.MenuCalls
import lab.idrive.protocol.stream.ResearchStreamDecoder
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.protocol.stream.StreamMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.Socket

/**
 * Minimal CDS subscribe for Basic gauges — only after SAS on the myBMW tunnel socket.
 */
internal suspend fun runBasicCdsTelemetry(
    socket: Socket,
    telemetry: MutableStateFlow<CarTelemetry>,
) = coroutineScope {
    telemetry.value = CarTelemetry()
    val decoder = ResearchStreamDecoder(StreamMode.TCP_ETCH)
    val items = kotlinx.coroutines.channels.Channel<StreamItem>(kotlinx.coroutines.channels.Channel.BUFFERED)
    val reader = launch(Dispatchers.IO) {
        val buffer = ByteArray(8192)
        try {
            val input = socket.getInputStream()
            while (isActive) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count <= 0) continue
                for (item in decoder.feed(buffer.copyOf(count))) {
                    items.send(item)
                }
            }
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
        } finally {
            items.close()
        }
    }

    try {
        withContext(Dispatchers.IO) {
            var nextId = 1L
            val encoding = LinkEncoding.TCP_ETCH
            fun send(frame: ByteArray): Boolean = try {
                synchronized(socket) {
                    socket.getOutputStream().write(frame)
                    socket.getOutputStream().flush()
                }
                true
            } catch (_: Exception) {
                false
            }

            if (!send(MenuCalls.cdsCreate(nextId++, encoding))) return@withContext

            var handle: Int? = null
            val deadline = System.currentTimeMillis() + 8_000
            while (handle == null && System.currentTimeMillis() < deadline && isActive) {
                val item = items.receive()
                if (item.name == "_result_cds_create") {
                    handle = item.semantic["result"]?.toIntOrNull()
                }
            }
            val cdsHandle = handle ?: return@withContext

            val properties = listOf(
                "engine.RPMSpeed",
                "driving.speedActual",
                "sensors.fuel",
                "driving.averageConsumption",
                "navigation.GPSPosition",
            )
            val slowMs = 1_000
            val fastMs = 300
            for (name in properties) {
                ensureActive()
                val ident = KnownRegisters.identFor(name)
                if (CdsSubscribeCadence.subscribe(name)) {
                    val interval = CdsSubscribeCadence.intervalLimitMs(name, slowMs, fastMs)
                    send(
                        MenuCalls.cdsAddPropertyChangedEventHandler(
                            nextId++,
                            cdsHandle,
                            name,
                            ident = ident,
                            intervalLimitMs = interval,
                            encoding = encoding,
                        ),
                    )
                }
                send(MenuCalls.cdsGet(nextId++, cdsHandle, name, ident = ident, encoding = encoding))
                Thread.sleep(60)
            }

            for (item in items) {
                ensureActive()
                if (item.name != "cds_onPropertyChangedEvent") continue
                if (item.semantic["ident"] == "0") continue
                val name = item.semantic["propertyName"] ?: continue
                val raw = item.semantic["propertyValue"].orEmpty()
                updateTelemetry(telemetry, name, raw)
            }
        }
    } finally {
        reader.cancel()
    }
}

private fun updateTelemetry(
    flow: MutableStateFlow<CarTelemetry>,
    propertyName: String,
    raw: String,
) {
    val prev = flow.value
    val next = when (propertyName) {
        "engine.RPMSpeed" -> prev.copy(rpm = BasicCdsValues.rpm(raw))
        "driving.speedActual" -> prev.copy(speedKmh = BasicCdsValues.speedKmh(raw))
        "sensors.fuel" -> {
            val fuel = BasicCdsValues.fuel(raw)
            prev.copy(
                tankPercent = fuel?.tankPercent,
                rangeKm = fuel?.rangeKm,
            )
        }
        "driving.averageConsumption" -> {
            val avg = BasicCdsValues.averageConsumption(raw)
            prev.copy(
                consumption1L100 = avg?.litersPer100Km,
                consumption2L100 = avg?.alternateLitersPer100Km,
            )
        }
        "navigation.GPSPosition" -> {
            val pos = BasicCdsValues.gpsPosition(raw)
            prev.copy(
                gpsLatitude = pos?.latitude,
                gpsLongitude = pos?.longitude,
            )
        }
        else -> prev
    }
    if (next != prev) {
        flow.value = next
    }
}
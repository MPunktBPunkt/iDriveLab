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
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Socket

/** Post-SAS pause before the first CDS write (F20 tunnel is sensitive right after login). */
private const val CDS_SETTLE_MS = 400L

/**
 * Minimal CDS subscribe for Basic gauges — only after SAS on the myBMW tunnel socket.
 */
internal suspend fun runBasicCdsTelemetry(
    socket: Socket,
    telemetry: MutableStateFlow<CarTelemetry>,
) = coroutineScope {
    telemetry.value = CarTelemetry()
    ConnectionDiagLog.event("cds", "start")
    delay(CDS_SETTLE_MS)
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

            if (!send(MenuCalls.cdsCreate(nextId++, encoding))) {
                ConnectionDiagLog.event("cds", "create_send_failed")
                return@withContext
            }
            ConnectionDiagLog.event("cds", "create_sent")

            var handle: Int? = null
            var waitEvents = 0
            val deadline = System.currentTimeMillis() + 8_000
            while (handle == null && System.currentTimeMillis() < deadline && isActive) {
                val item = items.receive()
                if (item.name == "_result_cds_create") {
                    handle = item.semantic["result"]?.toIntOrNull()
                    val exception = item.semantic["exceptionText"].orEmpty()
                    if (handle != null) {
                        ConnectionDiagLog.event("cds", "handle", mapOf("id" to handle.toString()))
                    } else if (exception.isNotBlank()) {
                        ConnectionDiagLog.event("cds", "create_error", mapOf("text" to exception.take(120)))
                    }
                } else if (waitEvents < 5) {
                    ConnectionDiagLog.event("cds", "while_waiting", mapOf("wire" to item.name))
                    waitEvents++
                }
            }
            val cdsHandle = handle ?: run {
                ConnectionDiagLog.event("cds", "handle_timeout")
                return@withContext
            }

            val properties = listOf(
                "engine.RPMSpeed",
                "driving.speedActual",
                "driving.odometer",
                "engine.torque",
                "driving.acceleration",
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
                    if (
                        !send(
                            MenuCalls.cdsAddPropertyChangedEventHandler(
                                nextId++,
                                cdsHandle,
                                name,
                                ident = ident,
                                intervalLimitMs = interval,
                                encoding = encoding,
                            ),
                        )
                    ) {
                        ConnectionDiagLog.event("cds", "subscribe_send_failed", mapOf("property" to name))
                    }
                }
                if (!send(MenuCalls.cdsGet(nextId++, cdsHandle, name, ident = ident, encoding = encoding))) {
                    ConnectionDiagLog.event("cds", "get_send_failed", mapOf("property" to name))
                }
                Thread.sleep(60)
            }
            ConnectionDiagLog.event("cds", "subscribed", mapOf("count" to properties.size.toString()))

            var loggedFirst = false
            for (item in items) {
                ensureActive()
                if (item.name != "cds_onPropertyChangedEvent") continue
                val name = item.semantic["propertyName"] ?: continue
                val raw = item.semantic["propertyValue"].orEmpty()
                val had = telemetry.value.hasAny
                updateTelemetry(telemetry, name, raw)
                if (!loggedFirst && telemetry.value.hasAny && !had) {
                    ConnectionDiagLog.event("cds", "first_event", mapOf("property" to name))
                    loggedFirst = true
                }
            }
            if (!loggedFirst) {
                ConnectionDiagLog.event("cds", "ended_without_events")
            }
        }
    } finally {
        reader.cancel()
        withTimeoutOrNull(500) { reader.join() }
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
        "driving.odometer" -> prev.copy(odometerKm = BasicCdsValues.odometerKm(raw))
        "engine.torque" -> prev.copy(torqueNm = BasicCdsValues.torqueNm(raw))
        "driving.acceleration" -> {
            val (lateral, longitudinal) = BasicCdsValues.accelerationComponents(raw)
            var next = prev
            if (lateral != null) next = next.copy(accelLateralMps2 = lateral)
            if (longitudinal != null) next = next.copy(accelLongitudinalMps2 = longitudinal)
            next
        }
        "sensors.fuel" -> {
            val fuel = BasicCdsValues.fuel(raw)
            prev.copy(
                tankLiters = fuel?.tankLiters,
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
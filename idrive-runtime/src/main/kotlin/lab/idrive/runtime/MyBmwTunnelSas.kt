package lab.idrive.runtime

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.SasCalls
import lab.idrive.protocol.stream.ResearchStreamDecoder
import lab.idrive.protocol.stream.StreamItem
import lab.idrive.protocol.stream.StreamMode
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import lab.idrive.security.CertStrategy
import lab.idrive.security.OemSecurityBridge
import lab.idrive.security.SasAuthEvent
import lab.idrive.security.SasAuthListener
import lab.idrive.security.SasAuthPhase
import java.net.Socket

/**
 * SAS over raw Etch on an open myBMW localhost tunnel socket — same wire as iDriveLab TCP mode.
 */
class MyBmwTunnelSas(
    context: Context,
    private val authListener: SasAuthListener? = null,
) {
    private val app = context.applicationContext
    private val security = OemSecurityBridge(app)
    private val events = MutableSharedFlow<SasAuthEvent>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Login steps without secret material; same timeline as `ConnectionDiagLog` tag `sas`. */
    val authEvents: SharedFlow<SasAuthEvent> = events.asSharedFlow()

    /** Must never suspend — SAS runs under [TunnelLoop] login timeout. */
    private fun publish(phase: SasAuthPhase, fields: Map<String, String> = emptyMap()) {
        val event = SasAuthEvent(phase, fields)
        events.tryEmit(event)
        authListener?.onEvent(event)
    }

    suspend fun authenticate(socket: Socket): Boolean = withContext(Dispatchers.IO) {
        coroutineScope {
            ConnectionDiagLog.event("sas", "start")
            publish(SasAuthPhase.START)
            security.ensureBundledSasAppIfMissing()
            val strategies = security.buildVehicleCertStrategies(
                fieldSingleContext = !security.hasExternalAppBundle(),
            ).getOrElse { reason ->
                val detail = reason.message ?: reason::class.java.simpleName
                ConnectionDiagLog.event("sas", "strategies_failed", mapOf("reason" to detail))
                publish(SasAuthPhase.FAILED, mapOf("step" to "strategies", "reason" to detail))
                return@coroutineScope false
            }
            val strategy: CertStrategy = strategies.firstOrNull { it.strategyId == "kit_merge_external_app_p7b" }
                ?: strategies.firstOrNull()
                ?: run {
                    ConnectionDiagLog.event("sas", "no_strategy")
                    publish(SasAuthPhase.FAILED, mapOf("step" to "strategy"))
                    return@coroutineScope false
                }
            ConnectionDiagLog.event("sas", "strategy", mapOf("id" to strategy.strategyId))
            publish(SasAuthPhase.STRATEGY, mapOf("id" to strategy.strategyId))
            val cert = strategy.certBytes
            security.activateStrategy(strategy)

            var nextId = 1L
            val decoder = ResearchStreamDecoder(StreamMode.TCP_ETCH)
            val items = kotlinx.coroutines.channels.Channel<StreamItem>(
                kotlinx.coroutines.channels.Channel.BUFFERED,
            )
            val reader = launch(Dispatchers.IO) {
                val buffer = ByteArray(8192)
                try {
                    socket.soTimeout = 400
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
                fun send(frame: ByteArray): Boolean = try {
                    synchronized(socket) {
                        socket.getOutputStream().write(frame)
                        socket.getOutputStream().flush()
                    }
                    true
                } catch (_: Exception) {
                    false
                }

                suspend fun waitChallenge(): String? = withTimeoutOrNull(20_000) {
                    for (item in items) {
                        if (item.name != "_result_sas_certificate") continue
                        val outcome = item.semantic["authOutcome"].orEmpty()
                        if (outcome == "challenge") {
                            ConnectionDiagLog.event("sas", "challenge")
                            publish(SasAuthPhase.CHALLENGE)
                            return@withTimeoutOrNull item.semantic["challengeHex"]
                        }
                        ConnectionDiagLog.event("sas", "cert_result", mapOf("outcome" to outcome))
                    }
                    null
                }

                suspend fun waitLogin(): String? = withTimeoutOrNull(20_000) {
                    for (item in items) {
                        if (item.name != "_result_sas_login") continue
                        val outcome = item.semantic["authOutcome"].orEmpty()
                        ConnectionDiagLog.event("sas", "login_result", mapOf("outcome" to outcome))
                        publish(SasAuthPhase.LOGIN_RESULT, mapOf("outcome" to outcome))
                        return@withTimeoutOrNull outcome
                    }
                    null
                }

                if (!send(SasCalls.sasCertificate(nextId++, cert, LinkEncoding.TCP_ETCH))) {
                    ConnectionDiagLog.event("sas", "cert_send_failed")
                    publish(SasAuthPhase.FAILED, mapOf("step" to "cert_send"))
                    return@coroutineScope false
                }
                publish(SasAuthPhase.CERT_SENT)

                val challengeHex = waitChallenge() ?: run {
                    ConnectionDiagLog.event("sas", "challenge_timeout")
                    publish(SasAuthPhase.FAILED, mapOf("step" to "challenge_timeout"))
                    return@coroutineScope false
                }
                val challengeBytes = challengeHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
                publish(SasAuthPhase.SIGNING)
                val signature = security.signChallenge(challengeBytes).getOrElse { failure ->
                    val detail = failure.message ?: failure::class.java.simpleName
                    ConnectionDiagLog.event("sas", "sign_failed", mapOf("reason" to detail))
                    publish(SasAuthPhase.FAILED, mapOf("step" to "sign", "reason" to detail))
                    return@coroutineScope false
                }
                if (!send(SasCalls.sasLogin(nextId++, signature, LinkEncoding.TCP_ETCH))) {
                    ConnectionDiagLog.event("sas", "login_send_failed")
                    publish(SasAuthPhase.FAILED, mapOf("step" to "login_send"))
                    return@coroutineScope false
                }
                publish(SasAuthPhase.LOGIN_SENT)

                val loginOutcome = waitLogin()
                if (loginOutcome == null) {
                    ConnectionDiagLog.event("sas", "login_response_timeout")
                }
                val ok = loginOutcome == "accepted" || loginOutcome == "authenticated"
                val trace = security.lastDiagnostics?.traceLine().orEmpty()
                if (trace.isNotBlank()) {
                    ConnectionDiagLog.event("sas", "oem_trace", mapOf("line" to trace))
                }
                ConnectionDiagLog.event("sas", "done", mapOf("ok" to ok.toString()))
                publish(SasAuthPhase.COMPLETE, mapOf("ok" to ok.toString()))
                ok
            } finally {
                reader.cancel()
                // join must not block authenticate(): TunnelLoop uses a 15s login timeout.
                withTimeoutOrNull(500) { reader.join() }
                runCatching { socket.soTimeout = 0 }
                ConnectionDiagLog.event("sas", "reader_stopped")
            }
        }
    }
}
package lab.idrive.runtime

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.SasCalls
import lab.idrive.protocol.stream.ResearchStreamDecoder
import lab.idrive.protocol.stream.StreamMode
import lab.idrive.security.CertStrategy
import lab.idrive.security.OemSecurityBridge
import java.net.Socket
import java.util.concurrent.atomic.AtomicReference

/**
 * SAS over raw Etch on an open myBMW localhost tunnel socket — same wire as iDriveLab TCP mode.
 */
class MyBmwTunnelSas(context: Context) {
    private val app = context.applicationContext
    private val security = OemSecurityBridge(app)

    suspend fun authenticate(socket: Socket): Boolean = withContext(Dispatchers.IO) {
        ConnectionDiagLog.event("sas", "start")
        security.ensureBundledSasAppIfMissing()
        val strategies = security.buildVehicleCertStrategies(
            fieldSingleContext = !security.hasExternalAppBundle(),
        ).getOrElse { reason ->
            ConnectionDiagLog.event(
                "sas",
                "strategies_failed",
                mapOf("reason" to (reason.message ?: reason::class.java.simpleName)),
            )
            return@withContext false
        }
        val strategy: CertStrategy = strategies.firstOrNull { it.strategyId == "kit_merge_external_app_p7b" }
            ?: strategies.firstOrNull()
            ?: run {
                ConnectionDiagLog.event("sas", "no_strategy")
                return@withContext false
            }
        ConnectionDiagLog.event("sas", "strategy", mapOf("id" to strategy.strategyId))
        val cert = strategy.certBytes
        security.activateStrategy(strategy)

        var nextId = 1L
        val decoder = ResearchStreamDecoder(StreamMode.TCP_ETCH)
        val challenge = AtomicReference<String?>(null)
        val loginOk = AtomicReference<Boolean?>(null)
        val reader = Thread {
            val buffer = ByteArray(8192)
            try {
                val input = socket.getInputStream()
                while (!Thread.currentThread().isInterrupted) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (count <= 0) continue
                    for (item in decoder.feed(buffer.copyOf(count))) {
                        when (item.name) {
                            "_result_sas_certificate" -> {
                                val outcome = item.semantic["authOutcome"].orEmpty()
                                if (outcome == "challenge") {
                                    challenge.set(item.semantic["challengeHex"])
                                    ConnectionDiagLog.event("sas", "challenge")
                                } else {
                                    ConnectionDiagLog.event("sas", "cert_result", mapOf("outcome" to outcome))
                                }
                            }
                            "_result_sas_login" -> {
                                val outcome = item.semantic["authOutcome"].orEmpty()
                                ConnectionDiagLog.event("sas", "login_result", mapOf("outcome" to outcome))
                                loginOk.set(outcome == "accepted" || outcome == "authenticated")
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }.apply { start() }

        fun send(frame: ByteArray): Boolean = try {
            synchronized(socket) {
                socket.getOutputStream().write(frame)
                socket.getOutputStream().flush()
            }
            true
        } catch (_: Exception) {
            false
        }

        if (!send(SasCalls.sasCertificate(nextId++, cert, LinkEncoding.TCP_ETCH))) {
            ConnectionDiagLog.event("sas", "cert_send_failed")
            reader.interrupt()
            return@withContext false
        }

        val deadline = System.currentTimeMillis() + 20_000
        while (challenge.get() == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(30)
        }
        val challengeHex = challenge.get() ?: run {
            ConnectionDiagLog.event("sas", "challenge_timeout")
            reader.interrupt()
            return@withContext false
        }
        val challengeBytes = challengeHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val signature = security.signChallenge(challengeBytes).getOrElse { failure ->
            ConnectionDiagLog.event(
                "sas",
                "sign_failed",
                mapOf("reason" to (failure.message ?: failure::class.java.simpleName)),
            )
            reader.interrupt()
            return@withContext false
        }
        if (!send(SasCalls.sasLogin(nextId++, signature, LinkEncoding.TCP_ETCH))) {
            ConnectionDiagLog.event("sas", "login_send_failed")
            reader.interrupt()
            return@withContext false
        }
        while (loginOk.get() == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(30)
        }
        if (loginOk.get() == null) {
            ConnectionDiagLog.event("sas", "login_response_timeout")
        }
        reader.interrupt()
        val ok = loginOk.get() == true
        val trace = security.lastDiagnostics?.traceLine().orEmpty()
        if (trace.isNotBlank()) {
            ConnectionDiagLog.event("sas", "oem_trace", mapOf("line" to trace))
        }
        ConnectionDiagLog.event("sas", "done", mapOf("ok" to ok.toString()))
        ok
    }
}
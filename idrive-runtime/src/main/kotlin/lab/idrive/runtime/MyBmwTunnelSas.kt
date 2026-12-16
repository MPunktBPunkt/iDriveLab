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
        security.ensureBundledSasAppIfMissing()
        val strategies = security.buildVehicleCertStrategies(
            fieldSingleContext = !security.hasExternalAppBundle(),
        ).getOrElse { return@withContext false }
        val strategy: CertStrategy = strategies.firstOrNull { it.strategyId == "kit_merge_external_app_p7b" }
            ?: strategies.firstOrNull()
            ?: return@withContext false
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
                                if (item.semantic["authOutcome"] == "challenge") {
                                    challenge.set(item.semantic["challengeHex"])
                                }
                            }
                            "_result_sas_login" -> {
                                val outcome = item.semantic["authOutcome"]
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
            reader.interrupt()
            return@withContext false
        }

        val deadline = System.currentTimeMillis() + 20_000
        while (challenge.get() == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(30)
        }
        val challengeHex = challenge.get() ?: run {
            reader.interrupt()
            return@withContext false
        }
        val challengeBytes = challengeHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val signature = security.signChallenge(challengeBytes).getOrElse {
            reader.interrupt()
            return@withContext false
        }
        if (!send(SasCalls.sasLogin(nextId++, signature, LinkEncoding.TCP_ETCH))) {
            reader.interrupt()
            return@withContext false
        }
        while (loginOk.get() == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(30)
        }
        reader.interrupt()
        loginOk.get() == true
    }
}
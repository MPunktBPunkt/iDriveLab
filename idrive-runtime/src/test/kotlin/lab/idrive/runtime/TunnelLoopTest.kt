package lab.idrive.runtime

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.InputStream
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import java.net.SocketException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class TunnelLoopTest {
    @Test
    fun `no myBMW means no socket`() {
        val checked = CompletableDeferred<Unit>()
        val loop = TunnelLoop(
            myBmwAvailable = { checked.complete(Unit); false },
            login = null,
            newSocket = { throw AssertionError("Unexpected connection") },
            session = null,
        )
        loop.exercise {
            checked.await()
            assertEquals(ConnectionState.WAITING_MYBMW, loop.state.value)
        }
    }

    @Test
    fun `only the five local ports are tried and failed sockets are closed`() {
        val sockets = mutableListOf<FakeSocket>()
        val loop = TunnelLoop(
            { true },
            null,
            newSocket = { FakeSocket(refuse = true).also(sockets::add) },
        )
        loop.exercise {
            loop.state.first { it == ConnectionState.WAITING_CAR }
            assertEquals((4004..4008).toList(), sockets.map { it.endpoint.port })
            assertTrue(sockets.all { it.endpoint.address.hostAddress == "127.0.0.1" && it.isClosed })
        }
    }

    @Test
    fun `simulator mode never falls back to vehicle ports or accessory announcements`() {
        val sockets = mutableListOf<FakeSocket>()
        val loop = TunnelLoop(
            { true },
            null,
            simulatorOnly = true,
            tunnelAnnouncement = { error("Unexpected vehicle lookup") },
            newSocket = { FakeSocket(refuse = true).also(sockets::add) },
        )
        loop.exercise {
            loop.state.first { it == ConnectionState.WAITING_CAR }
            assertEquals(InetSocketAddress("127.0.0.1", 43804), sockets.single().endpoint)
            assertTrue(sockets.single().isClosed)
        }
    }

    @Test
    fun `missing client closes without reading or writing`() {
        val socket = FakeSocket()
        val loop = TunnelLoop({ true }, null, newSocket = { socket })
        loop.exercise { job ->
            loop.state.first { it == ConnectionState.ERROR }
            assertTrue(socket.isClosed)
            assertTrue(!socket.readStarted.isCompleted)
            assertTrue(job.isActive)
        }
    }

    @Test
    fun `denial ends the attempt and does not try other ports`() {
        val socket = FakeSocket()
        var calls = 0
        val loop = TunnelLoop({ true }, MyBmwLogin { calls++; false }, newSocket = { socket })
        loop.exercise {
            loop.state.first { it == ConnectionState.ERROR }
            assertEquals(1, calls)
            assertTrue(socket.isClosed)
        }
    }

    @Test
    fun `login timeout interrupts blocking reads and fails closed`() {
        val socket = FakeSocket()
        val loop = TunnelLoop(
            { true },
            MyBmwLogin { it.getInputStream().read(); true },
            newSocket = { socket },
            loginTimeoutMs = 200,
        )
        loop.exercise {
            loop.state.first { it == ConnectionState.ERROR }
            assertTrue(socket.isClosed)
        }
    }

    @Test
    fun `interrupted login closes the socket and requires explicit retry`() {
        val socket = FakeSocket()
        val loop = TunnelLoop({ true }, MyBmwLogin { throw SocketException() }, newSocket = { socket })
        loop.exercise {
            loop.state.first { it == ConnectionState.ERROR }
            assertTrue(socket.isClosed)
        }
    }

    @Test
    fun `EOF resets state and each new connection gets exactly one login`() {
        val first = FakeSocket()
        val second = FakeSocket()
        val sockets = ArrayDeque(listOf(first, second))
        val calls = mutableListOf<Socket>()
        val nextLogin = CompletableDeferred<Unit>()
        val confirm = CompletableDeferred<Unit>()
        val client = MyBmwLogin { socket ->
            if (socket === second) {
                nextLogin.complete(Unit)
                confirm.await()
            }
            calls.add(socket)
        }
        val loop = TunnelLoop({ true }, client, newSocket = { sockets.removeFirst() }, retryMs = 1)
        loop.exercise {
            first.readStarted.await()
            assertEquals(ConnectionState.AUTHENTICATED, loop.state.value)
            first.eof()
            nextLogin.await()
            assertEquals(ConnectionState.CONNECTED, loop.state.value)
            confirm.complete(Unit)
            second.readStarted.await()
            assertTrue(first.isClosed)
            assertEquals(ConnectionState.AUTHENTICATED, loop.state.value)
            assertEquals(listOf(first, second), calls)
        }
        assertTrue(second.isClosed)
    }

    @Test
    fun `manual profile change joins the blocked reader before a fresh login`() = runBlocking {
        withTimeout(5_000) {
            val first = FakeSocket()
            val second = FakeSocket()
            val sockets = ArrayDeque(listOf(first, second))
            val attempts = MutableStateFlow(0)
            val sessions = mutableListOf<EtchSession>()
            val loop = TunnelLoop(
                { true },
                MyBmwLogin { socket ->
                    if (socket === second) assertTrue(first.isClosed)
                    true
                },
                session = { sessions.add(it); it.awaitClosed() },
                newSocket = { sockets.removeFirst() },
            )
            val owner = launch { attempts.collectLatest { loop.run() } }
            try {
                first.readStarted.await()
                attempts.value++
                second.readStarted.await()
                assertEquals(ConnectionState.AUTHENTICATED, loop.state.value)
            } finally {
                owner.cancelAndJoin()
            }
            assertEquals(2, sessions.distinct().size)
            sessions.forEach {
                it.awaitClosed()
                assertEquals("LOCAL_CLOSE", it.closeInfo?.reason)
            }
            assertTrue(second.isClosed)
        }
    }

    @Test
    fun `session runs only after login and ends with the link`() {
        val socket = FakeSocket()
        val started = CompletableDeferred<Pair<ConnectionState, EtchSession>>()
        lateinit var loop: TunnelLoop
        loop = TunnelLoop(
            { true },
            MyBmwLogin { true },
            session = { started.complete(loop.state.value to it) },
            newSocket = { socket },
            retryMs = 60_000,
        )
        loop.exercise {
            val (state, session) = started.await()
            assertEquals(ConnectionState.AUTHENTICATED, state)
            socket.readStarted.await()
            val before = System.currentTimeMillis()
            socket.eof()
            session.awaitClosed()
            val info = checkNotNull(session.closeInfo)
            assertEquals("EOF", info.reason)
            assertTrue(info.atMs in before..System.currentTimeMillis())
            loop.state.first { it == ConnectionState.WAITING_CAR }
        }
    }

    private fun TunnelLoop.exercise(checks: suspend (Job) -> Unit) = runBlocking {
        withTimeout(5_000) {
            val job = launch { run() }
            try {
                checks(job)
            } finally {
                job.cancelAndJoin()
            }
            assertEquals(ConnectionState.WAITING_MYBMW, state.value)
        }
    }

    // No real socket is connected. A blocked read only ends on simulated EOF or close.
    private class FakeSocket(private val refuse: Boolean = false) : Socket() {
        lateinit var endpoint: InetSocketAddress
        val readStarted = CompletableDeferred<Unit>()
        private val finished = CountDownLatch(1)

        override fun connect(endpoint: SocketAddress, timeout: Int) {
            this.endpoint = endpoint as InetSocketAddress
            if (refuse) throw ConnectException()
        }

        override fun getOutputStream(): Nothing = throw AssertionError("Unexpected write")

        override fun getInputStream() = object : InputStream() {
            override fun read(): Int {
                readStarted.complete(Unit)
                check(finished.await(4, TimeUnit.SECONDS)) { "Socket was not closed on cancellation" }
                if (isClosed) throw SocketException()
                return -1
            }
        }

        fun eof() = finished.countDown()

        override fun close() {
            super.close()
            finished.countDown()
        }
    }
}

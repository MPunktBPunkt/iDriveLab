package lab.idrive.session

import lab.idrive.domain.CapabilitiesDocument
import lab.idrive.domain.BluetoothEndpoint
import lab.idrive.domain.DomainJson
import lab.idrive.domain.HeadUnitInfo
import lab.idrive.domain.PhoneInfo
import lab.idrive.domain.Schemas
import lab.idrive.domain.SensitiveText
import lab.idrive.domain.SessionEventRecord
import kotlinx.serialization.Serializable
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.name

@Serializable
data class SessionManifest(
    val schema: String = Schemas.SESSION,
    val schemaVersion: Int = Schemas.VERSION,
    val sessionId: String,
    val state: String,
    val startedAt: String,
    val endedAt: String? = null,
    val app: String = "iDriveLab",
    val appVersion: String,
    val artifacts: List<String> = ARTIFACTS,
) {
    companion object {
        val ARTIFACTS = listOf(
            "manifest.json",
            "metadata.json",
            "events.jsonl",
            "packets.bin",
            "packets.jsonl",
            "capabilities.json",
            "cds.jsonl",
            "rhmi/resources.json",
            "rhmi/events.jsonl",
        )
    }
}

@Serializable
data class SessionMetadata(
    val schema: String = Schemas.SESSION_METADATA,
    val schemaVersion: Int = Schemas.VERSION,
    val sessionId: String,
    val phone: PhoneInfo,
    val headUnit: HeadUnitInfo = HeadUnitInfo(),
    /** `idrivesim`, `vehicle-bmw`, or `unknown` — where the link peer is classified. */
    val linkProfile: String = LinkProfiles.UNKNOWN,
    val bluetooth: BluetoothEndpoint,
    val appVersion: String,
    val firmware: String? = null,
)

data class NewSession(
    val phone: PhoneInfo,
    val bluetooth: BluetoothEndpoint,
    val appVersion: String,
    val startedAt: Instant = Instant.now(),
)

data class SessionEventDraft(
    val timestamp: Instant,
    val direction: String,
    val name: String,
    val unknown: Boolean,
    val evidence: String,
    val protocol: Map<String, String> = emptyMap(),
    val semantic: Map<String, String> = emptyMap(),
    val rawHex: String? = null,
    val packetSeq: Long? = null,
)

data class StoredSession(
    val manifest: SessionManifest,
    val metadata: SessionMetadata,
    val summary: SessionSummary,
    val events: List<SessionEventRecord>,
    val capabilities: CapabilitiesDocument? = null,
)

/**
 * App-private session directory. This is the persistence for captured evidence.
 * Room is intentionally not used: the bundle on disk is the record that later
 * parser changes must not rewrite.
 */
class SessionStore(private val root: Path) {
    init {
        Files.createDirectories(root)
        recoverDangling()
    }

    fun create(request: NewSession): RecordingSession {
        val sessionId = uniqueId(request.startedAt)
        val directory = directory(sessionId)
        Files.createDirectories(directory.resolve("rhmi"))
        val started = ISO.format(request.startedAt)
        val peer = LinkPeerProfile.classify(request.bluetooth)
        val metadata = SessionMetadata(
            sessionId = sessionId,
            phone = request.phone,
            headUnit = peer.headUnit,
            linkProfile = peer.linkProfile,
            bluetooth = request.bluetooth,
            appVersion = request.appVersion,
        )
        writeAtomic(directory.resolve("metadata.json"), DomainJson.pretty.encodeToString(metadata))
        writeAtomic(
            directory.resolve("capabilities.json"),
            """
            {
              "schema": "${Schemas.CAPABILITIES}",
              "schemaVersion": ${Schemas.VERSION},
              "evidence": "UNKNOWN",
              "note": "Awaiting _result_rhmi_getCapabilities.",
              "items": []
            }
            """.trimIndent() + "\n",
        )
        writeAtomic(
            directory.resolve("rhmi/resources.json"),
            """
            {
              "schema": "${Schemas.RHMI_RESOURCES}",
              "schemaVersion": ${Schemas.VERSION},
              "evidence": "UNKNOWN",
              "note": "RHMI descriptions are not decoded in this version. A later renderer must say how this console reads the description, not how the car displays it.",
              "resources": []
            }
            """.trimIndent() + "\n",
        )
        writeUtf8(directory.resolve("events.jsonl"), "")
        writeUtf8(directory.resolve("packets.jsonl"), "")
        writeUtf8(directory.resolve("cds.jsonl"), "")
        writeUtf8(directory.resolve("rhmi/events.jsonl"), "")
        Files.write(directory.resolve("packets.bin"), ByteArray(0))
        val manifest = SessionManifest(
            sessionId = sessionId,
            state = "recording",
            startedAt = started,
            appVersion = request.appVersion,
        )
        writeAtomic(directory.resolve("manifest.json"), DomainJson.pretty.encodeToString(manifest))
        return RecordingSession(sessionId, directory)
    }

    fun list(): List<SessionSummary> {
        if (!root.exists()) {
            return emptyList()
        }
        return Files.list(root).use { stream ->
            stream.filter { it.isDirectory() && it.name.startsWith("session-") }
                .map { summaryOf(it) }
                .sorted(compareByDescending { it.startedAt })
                .toList()
        }
    }

    fun read(sessionId: String): StoredSession {
        val directory = directory(sessionId)
        val manifest = readManifest(directory)
        val metadata = DomainJson.json.decodeFromString<SessionMetadata>(
            readUtf8(directory.resolve("metadata.json")),
        )
        val events = readEvents(directory.resolve("events.jsonl"))
        val capabilities = readCapabilities(directory)
        val summary = SessionReports.summarize(manifest, events)
            .copy(capabilityEntries = capabilityEntryCount(capabilities))
        return StoredSession(manifest, metadata, summary, events, capabilities)
    }

    fun location(sessionId: String): Path = directory(sessionId)

    /** Marks an open recording complete before SFTP upload (link may still be up). */
    fun finalizeForUpload(sessionId: String, endedAt: Instant) {
        val dir = directory(sessionId)
        if (!dir.isDirectory()) {
            throw IOException("session not found: $sessionId")
        }
        val manifest = readManifest(dir)
        if (manifest.state == "recording") {
            writeAtomic(
                dir.resolve("manifest.json"),
                DomainJson.pretty.encodeToString(
                    manifest.copy(
                        state = "complete",
                        endedAt = DateTimeFormatter.ISO_INSTANT.format(endedAt),
                    ),
                ),
            )
        }
    }

    fun relativeFiles(sessionId: String): List<Path> {
        val source = directory(sessionId)
        if (!source.isDirectory()) {
            throw IOException("session not found: $sessionId")
        }
        val files = ArrayList<Path>()
        Files.walk(source).use { stream ->
            for (path in stream) {
                if (Files.isSymbolicLink(path)) {
                    throw IOException("refusing to copy a symlink")
                }
                if (Files.isRegularFile(path)) {
                    files.add(source.relativize(path))
                }
            }
        }
        return files.sortedBy { it.toString() }
    }

    fun exportTo(sessionId: String, destination: Path) {
        val source = directory(sessionId)
        if (!source.isDirectory()) {
            throw IOException("session not found: $sessionId")
        }
        if (destination.exists()) {
            throw IOException("export destination already exists")
        }
        copyTree(source, destination)
    }

    fun importFrom(source: Path): String {
        val manifest = readManifest(source)
        require(manifest.schema == Schemas.SESSION) { "unexpected session schema" }
        require(manifest.schemaVersion == Schemas.VERSION) { "unsupported session version" }
        val destination = directory(manifest.sessionId)
        if (destination.exists()) {
            throw IOException("session already exists: ${manifest.sessionId}")
        }
        copyTree(source, destination)
        return manifest.sessionId
    }

    private fun recoverDangling() {
        if (!root.exists()) {
            return
        }
        Files.list(root).use { stream ->
            stream.filter { it.isDirectory() && it.name.startsWith("session-") }.forEach { directory ->
                val manifestFile = directory.resolve("manifest.json")
                if (!Files.isRegularFile(manifestFile)) {
                    return@forEach
                }
                val manifest = runCatching {
                    DomainJson.json.decodeFromString<SessionManifest>(readUtf8(manifestFile))
                }.getOrNull() ?: return@forEach
                if (manifest.state == "recording") {
                    writeAtomic(
                        manifestFile,
                        DomainJson.pretty.encodeToString(manifest.copy(state = "partial")),
                    )
                }
            }
        }
    }

    private fun summaryOf(directory: Path): SessionSummary {
        val manifest = runCatching { readManifest(directory) }.getOrNull()
        if (manifest == null) {
            val id = directory.name.removePrefix("session-")
            return SessionSummary(
                sessionId = id,
                startedAt = "",
                endedAt = null,
                state = "unreadable",
                bluetooth = LayerState.NOT_SEEN,
                rfcomm = LayerState.NOT_SEEN,
                bcl = LayerState.NOT_SEEN,
                etch = LayerState.NOT_SEEN,
                eventCount = 0,
                unknownCount = 0,
            )
        }
        val events = runCatching { readEvents(directory.resolve("events.jsonl")) }.getOrDefault(emptyList())
        val capabilities = readCapabilities(directory)
        return SessionReports.summarize(manifest, events)
            .copy(capabilityEntries = capabilityEntryCount(capabilities))
    }

    private fun readCapabilities(directory: Path): CapabilitiesDocument? {
        val file = directory.resolve("capabilities.json")
        if (!Files.isRegularFile(file)) {
            return null
        }
        return runCatching {
            DomainJson.json.decodeFromString<CapabilitiesDocument>(readUtf8(file))
        }.getOrNull()
    }

    private fun capabilityEntryCount(document: CapabilitiesDocument?): Int? {
        if (document == null || document.evidence == "UNKNOWN" || document.items.isEmpty()) {
            return null
        }
        return document.entryCount.takeIf { it > 0 } ?: document.items.size
    }

    private fun uniqueId(startedAt: Instant): String {
        val base = ID_FORMAT.format(startedAt)
        var candidate = base
        var suffix = 2
        while (directory(candidate).exists()) {
            candidate = "$base-$suffix"
            suffix += 1
        }
        require(SESSION_ID.matches(candidate))
        return candidate
    }

    private fun directory(sessionId: String): Path {
        require(SESSION_ID.matches(sessionId)) { "invalid session id" }
        return root.resolve("session-$sessionId")
    }

    companion object {
        private val ISO: DateTimeFormatter = DateTimeFormatter.ISO_INSTANT
        private val ID_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
            .withZone(ZoneOffset.UTC)
        private val SESSION_ID = Regex("[0-9]{8}-[0-9]{6}(-[0-9]+)?")

        internal fun readManifest(directory: Path): SessionManifest {
            return DomainJson.json.decodeFromString(readUtf8(directory.resolve("manifest.json")))
        }

        internal fun readEvents(file: Path): List<SessionEventRecord> {
            if (!Files.isRegularFile(file)) {
                return emptyList()
            }
            val lines = Files.readAllLines(file)
            val events = ArrayList<SessionEventRecord>(lines.size)
            lines.forEachIndexed { index, line ->
                if (line.isBlank()) {
                    return@forEachIndexed
                }
                val decoded = runCatching {
                    DomainJson.json.decodeFromString<SessionEventRecord>(line)
                }
                if (decoded.isSuccess) {
                    events += decoded.getOrThrow()
                } else if (index != lines.lastIndex) {
                    events += SessionEventRecord(
                        seq = events.size + 1L,
                        timestamp = "",
                        direction = "LOCAL",
                        name = "TORN_RECORD",
                        unknown = true,
                        evidence = "OBSERVED",
                        semantic = mapOf("line" to line.take(180)),
                    )
                }
            }
            return events
        }
    }
}

class RecordingSession internal constructor(
    val sessionId: String,
    val directory: Path,
) {
    private val lock = Any()
    private val secrets = LinkedHashSet<String>()
    private var nextEvent = 1L
    private var nextPacket = 1L
    private var rawLength = 0L
    private var closed = false

    fun protect(values: Collection<String>) {
        synchronized(lock) {
            secrets += values.filter { it.length >= 8 }
        }
    }

    fun updateChannel(channel: Int) {
        synchronized(lock) {
            check(!closed)
            val metadata = DomainJson.json.decodeFromString<SessionMetadata>(
                readUtf8(directory.resolve("metadata.json")),
            )
            val updated = metadata.copy(bluetooth = metadata.bluetooth.copy(channel = channel))
            writeAtomic(directory.resolve("metadata.json"), DomainJson.pretty.encodeToString(updated))
        }
    }

    fun appendRaw(direction: String, timestamp: Instant, bytes: ByteArray): Long {
        synchronized(lock) {
            check(!closed)
            val seq = nextPacket
            nextPacket += 1
            appendBytes(directory.resolve("packets.bin"), bytes)
            val record = lab.idrive.domain.PacketIndexRecord(
                seq = seq,
                offset = rawLength,
                length = bytes.size,
                direction = direction,
                timestamp = DateTimeFormatter.ISO_INSTANT.format(timestamp),
            )
            rawLength += bytes.size
            appendLine(directory.resolve("packets.jsonl"), DomainJson.json.encodeToString(record))
            return seq
        }
    }

    fun append(draft: SessionEventDraft): SessionEventRecord {
        synchronized(lock) {
            check(!closed)
            val record = SessionEventRecord(
                seq = nextEvent,
                timestamp = DateTimeFormatter.ISO_INSTANT.format(draft.timestamp),
                direction = draft.direction,
                name = SensitiveText.redact(draft.name, secrets),
                unknown = draft.unknown,
                evidence = draft.evidence,
                protocol = SensitiveText.redactFields(draft.protocol, secrets),
                semantic = SensitiveText.redactFields(draft.semantic, secrets),
                rawHex = draft.rawHex,
                packetSeq = draft.packetSeq,
            )
            nextEvent += 1
            val line = DomainJson.json.encodeToString(record)
            appendLine(directory.resolve("events.jsonl"), line)
            if (record.name.contains("rhmi_")) {
                appendLine(directory.resolve("rhmi/events.jsonl"), line)
            }
            if (record.name.startsWith("cds_")) {
                appendLine(directory.resolve("cds.jsonl"), line)
            }
            return record
        }
    }

    fun readMetadata(): SessionMetadata {
        synchronized(lock) {
            return DomainJson.json.decodeFromString(
                readUtf8(directory.resolve("metadata.json")),
            )
        }
    }

    fun updateCapabilities(document: CapabilitiesDocument) {
        synchronized(lock) {
            check(!closed)
            writeAtomic(
                directory.resolve("capabilities.json"),
                DomainJson.pretty.encodeToString(document) + "\n",
            )
        }
    }

    fun close(endedAt: Instant) {
        synchronized(lock) {
            if (closed) {
                return
            }
            closed = true
            val manifest = SessionStore.readManifest(directory)
            writeAtomic(
                directory.resolve("manifest.json"),
                DomainJson.pretty.encodeToString(
                    manifest.copy(
                        state = "complete",
                        endedAt = DateTimeFormatter.ISO_INSTANT.format(endedAt),
                    ),
                ),
            )
        }
    }
}

private fun appendLine(file: Path, line: String) {
    appendBytes(file, (line + "\n").encodeToByteArray())
}

private fun appendBytes(file: Path, bytes: ByteArray) {
    FileChannel.open(
        file,
        StandardOpenOption.CREATE,
        StandardOpenOption.WRITE,
        StandardOpenOption.APPEND,
    ).use { channel ->
        channel.write(ByteBuffer.wrap(bytes))
        channel.force(true)
    }
}

private fun readUtf8(path: Path): String = String(Files.readAllBytes(path), Charsets.UTF_8)

private fun writeUtf8(path: Path, text: String) {
    Files.write(path, text.encodeToByteArray())
}

private fun writeAtomic(path: Path, text: String) {
    val temporary = path.resolveSibling(".${path.fileName}.tmp")
    writeUtf8(temporary, text)
    try {
        Files.move(
            temporary,
            path,
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING)
    }
}

private fun copyTree(source: Path, destination: Path) {
    Files.walk(source).use { stream ->
        for (path in stream) {
            if (Files.isSymbolicLink(path)) {
                throw IOException("refusing to copy a symlink")
            }
            val target = destination.resolve(source.relativize(path).toString())
            if (Files.isDirectory(path)) {
                Files.createDirectories(target)
            } else {
                Files.createDirectories(target.parent)
                Files.copy(path, target)
            }
        }
    }
}

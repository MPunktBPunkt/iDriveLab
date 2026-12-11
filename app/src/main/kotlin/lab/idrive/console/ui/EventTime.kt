package lab.idrive.console.ui

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

object EventTime {
    private val liveClock = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    private val sessionClock = DateTimeFormatter.ofPattern("dd.MM.yyyy  HH:mm:ss")
    private val sessionIdUtc = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")

    private fun zone(): ZoneId = ZoneId.systemDefault()

    fun formatLive(iso: String): String {
        return runCatching {
            parseInstant(iso).atZone(zone()).format(liveClock)
        }.getOrElse {
            iso.substringAfter('T').removeSuffix("Z").take(12)
        }
    }

    /** Primary session label: phone local time from manifest `startedAt`. */
    fun formatSessionStarted(iso: String): String {
        if (iso.isBlank()) return "—"
        return runCatching {
            parseInstant(iso).atZone(zone()).format(sessionClock)
        }.getOrElse { iso }
    }

    /** Session folder ids are UTC (`yyyyMMdd-HHmmss`); show that fact beside the id. */
    fun formatSessionStorageId(sessionId: String): String {
        val local = formatSessionIdAsLocal(sessionId)
        return if (local != null) {
            "Ordner-ID  $sessionId  (UTC, entspricht $local lokal)"
        } else {
            "Ordner-ID  $sessionId"
        }
    }

    private fun formatSessionIdAsLocal(sessionId: String): String? {
        val base = sessionId.substringBefore('-')
        val time = sessionId.substringAfter('-').substringBefore('-')
        if (base.length != 8 || time.length != 6) return null
        return runCatching {
            val utc = LocalDateTime.parse(base + time, sessionIdUtc).atZone(ZoneOffset.UTC)
            utc.withZoneSameInstant(zone()).format(sessionClock)
        }.getOrNull()
    }

    private fun parseInstant(iso: String): Instant {
        return runCatching { Instant.parse(iso) }.getOrElse {
            Instant.parse("${iso}Z")
        }
    }
}
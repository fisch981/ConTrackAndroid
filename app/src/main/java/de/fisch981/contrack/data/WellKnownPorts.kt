package de.fisch981.contrack.data

import java.time.Instant
import java.time.OffsetDateTime

object WellKnownPorts {
    private val portNames = mapOf(
        22 to "SSH",
        25 to "SMTP",
        53 to "DNS",
        80 to "HTTP",
        110 to "POP3",
        123 to "NTP",
        143 to "IMAP",
        443 to "HTTPS",
        465 to "SMTPS",
        587 to "SMTP",
        853 to "DoT",
        993 to "IMAPS",
        1883 to "MQTT",
        2283 to "Immich",
        3000 to "HTTP/App",
        3306 to "MySQL",
        4443 to "WebDAV",
        5000 to "HTTP/API",
        5353 to "mDNS",
        5432 to "PostgreSQL",
        5672 to "AMQP",
        5678 to "n8n",
        6379 to "Redis",
        8000 to "HTTP-Alt",
        8080 to "HTTP-Alt",
        8443 to "HTTPS-Alt",
        9000 to "Portainer",
        9090 to "Prometheus",
        25565 to "Minecraft",
        27017 to "MongoDB",
        51820 to "WireGuard",
    )

    fun getServiceName(protocol: String, port: Int): String? {
        if (protocol.equals("udp", ignoreCase = true) && port == 443) {
            return "QUIC"
        }
        return portNames[port]
    }

    fun parseIsoMillis(iso: String): Long? {
        if (iso.isBlank()) return null
        return runCatching { OffsetDateTime.parse(iso).toInstant().toEpochMilli() }
            .recoverCatching { Instant.parse(iso).toEpochMilli() }
            .getOrNull()
    }

    fun formatRelativeAge(iso: String, nowMs: Long = System.currentTimeMillis()): String {
        val ts = parseIsoMillis(iso) ?: return ""
        val diffSec = ((nowMs - ts) / 1000L).coerceAtLeast(1L)
        if (diffSec < 60L) return "${diffSec}s"
        val diffMin = diffSec / 60L
        if (diffMin < 60L) return "${diffMin}m"
        val diffHr = diffMin / 60L
        return "${diffHr}h"
    }
}

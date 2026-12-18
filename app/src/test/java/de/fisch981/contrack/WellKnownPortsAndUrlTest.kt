package de.fisch981.contrack

import de.fisch981.contrack.data.TopologyWebSocketClient
import de.fisch981.contrack.data.WellKnownPorts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WellKnownPortsAndUrlTest {

    @Test
    fun parseIsoMillis_supportsUtcZAndNumericOffset() {
        val msZ = WellKnownPorts.parseIsoMillis("2026-12-17T20:00:00Z")
        val msOffset = WellKnownPorts.parseIsoMillis("2026-12-17T20:00:00+00:00")
        val msMicrosOffset = WellKnownPorts.parseIsoMillis("2026-12-17T20:00:00.123456+00:00")

        assertNotNull(msZ)
        assertEquals(msZ, msOffset)
        assertEquals(msZ!! + 123L, msMicrosOffset)
    }

    @Test
    fun parseIsoMillis_returnsNullOnBlankOrInvalid() {
        assertNull(WellKnownPorts.parseIsoMillis(""))
        assertNull(WellKnownPorts.parseIsoMillis("not-a-timestamp"))
    }

    @Test
    fun urlValidation_acceptsValidAndRejectsInvalidUrls() {
        assertTrue(TopologyWebSocketClient.isValidServerUrl("https://contrack.example.com"))
        assertTrue(TopologyWebSocketClient.isValidServerUrl("http://192.168.1.10:8000/"))
        assertTrue(TopologyWebSocketClient.isValidServerUrl("contrack.example.com"))

        assertFalse(TopologyWebSocketClient.isValidServerUrl(""))
        assertFalse(TopologyWebSocketClient.isValidServerUrl("   "))
        assertFalse(TopologyWebSocketClient.isValidServerUrl("https://bad host"))
        assertFalse(TopologyWebSocketClient.isValidServerUrl("ftp://contrack.example.com"))
    }

    @Test
    fun urlBuilders_formatWsAndHealthEndpoints() {
        assertEquals(
            "wss://contrack.example.com/ws/topology",
            TopologyWebSocketClient.toWebSocketUrl("https://contrack.example.com/"),
        )
        assertEquals(
            "https://contrack.example.com/api/health",
            TopologyWebSocketClient.toHealthUrl("wss://contrack.example.com"),
        )
    }
}

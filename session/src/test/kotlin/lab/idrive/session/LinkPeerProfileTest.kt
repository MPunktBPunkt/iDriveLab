package lab.idrive.session

import lab.idrive.domain.BluetoothEndpoint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LinkPeerProfileTest {
    @Test
    fun `mac detector accepts bt address rejects tunnel`() {
        assertEquals(true, LinkPeerProfile.isBluetoothMacAddress("D4:36:39:CF:E1:B5"))
        assertEquals(false, LinkPeerProfile.isBluetoothMacAddress("127.0.0.1:4007"))
    }

    @Test
    fun `lab sim address is idrivesim`() {
        val result = LinkPeerProfile.classify(
            BluetoothEndpoint(name = "BMW 38304", address = "00:1A:7D:DA:71:02"),
        )
        assertEquals(LinkProfiles.IDRIVESIM, result.linkProfile)
        assertEquals("SIMULATOR", result.headUnit.evidence)
    }

    @Test
    fun `other bmw name is vehicle profile`() {
        val result = LinkPeerProfile.classify(
            BluetoothEndpoint(name = "BMW 12345", address = "AA:BB:CC:DD:EE:FF"),
        )
        assertEquals(LinkProfiles.VEHICLE_BMW, result.linkProfile)
        assertEquals("OBSERVED", result.headUnit.evidence)
    }

    @Test
    fun `f20 lab name without sim mac is vehicle not simulator`() {
        val result = LinkPeerProfile.classify(
            BluetoothEndpoint(name = "BMW 38304", address = "D4:36:39:CF:E1:B5"),
        )
        assertEquals(LinkProfiles.VEHICLE_BMW, result.linkProfile)
        assertEquals("BMW 38304", result.headUnit.model)
    }
}
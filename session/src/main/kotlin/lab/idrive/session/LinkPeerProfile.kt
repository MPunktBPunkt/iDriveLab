package lab.idrive.session

import lab.idrive.domain.BluetoothEndpoint
import lab.idrive.domain.HeadUnitInfo

object LinkProfiles {
    const val IDRIVESIM = "idrivesim"
    const val VEHICLE_BMW = "vehicle-bmw"
    const val UNKNOWN = "unknown"
}

/**
 * Heuristic peer label for session bundles. Lab iDriveSim uses BMW 38304 and the CSR8510
 * address documented in iDriveSim BT-PARAMETERS. Everything else named like a BMW HU is
 * treated as an observed vehicle peer until metadata is edited manually.
 */
object LinkPeerProfile {
    data class Result(
        val headUnit: HeadUnitInfo,
        val linkProfile: String,
    )

    private val bluetoothMac = Regex("""^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$""")

    fun isBluetoothMacAddress(address: String): Boolean =
        bluetoothMac.matches(address.trim())

    private val labSimAddress = "00:1A:7D:DA:71:02"

    fun classify(bluetooth: BluetoothEndpoint): Result {
        val address = bluetooth.address.uppercase()
        val name = bluetooth.name.trim()
        // Lab sim: fixed CSR8510 address (name may also say BMW 38304 on a real HU).
        if (address == labSimAddress) {
            return Result(
                headUnit = HeadUnitInfo(
                    model = "iDriveSim (BMW 38304)",
                    evidence = "SIMULATOR",
                ),
                linkProfile = LinkProfiles.IDRIVESIM,
            )
        }
        if (name.contains("BMW", ignoreCase = true)) {
            return Result(
                headUnit = HeadUnitInfo(
                    model = name,
                    evidence = "OBSERVED",
                ),
                linkProfile = LinkProfiles.VEHICLE_BMW,
            )
        }
        return Result(
            headUnit = HeadUnitInfo(model = name.ifBlank { "UNKNOWN" }, evidence = "UNKNOWN"),
            linkProfile = LinkProfiles.UNKNOWN,
        )
    }
}
package lab.idrive.domain

/**
 * Seat/belt visuals on the vehicle hero. Codes stay raw in [VehicleState]; this type
 * only decides whether to draw an occupant icon and which variant (raw codes remain in UI state).
 *
 * **Provisional F20 (Dec 2026)** until the field messplan in DEVELOPER-BASIC maps codes:
 * - seat `0` = empty (resting), `4` = occupied (measured)
 * - belt `1` = fastened, `0` = not fastened (when the seatbelt key is present)
 */
object VehicleOccupancy {
    const val SEAT_EMPTY_CODE = 0
    const val SEAT_OCCUPIED_CODE = 4
    const val BELT_FASTENED_CODE = 1
    const val IGNORE_SEAT_CODE = 255

    enum class SeatOccupantVisual {
        None,
        BeltOpen,
        BeltFastened,
    }

    fun seatShowsOccupant(seatCode: Int?): Boolean = when (seatCode) {
        null, SEAT_EMPTY_CODE, IGNORE_SEAT_CODE -> false
        else -> true
    }

    fun beltIsFastened(beltCode: Int?): Boolean = beltCode == BELT_FASTENED_CODE

    fun occupantVisual(seatCode: Int?, beltCode: Int?): SeatOccupantVisual = when {
        !seatShowsOccupant(seatCode) -> SeatOccupantVisual.None
        beltIsFastened(beltCode) -> SeatOccupantVisual.BeltFastened
        else -> SeatOccupantVisual.BeltOpen
    }

    /** Center rear has no `seatOccupied*` CDS; only `seatbelt.centerRear` is measured. */
    fun centerRearVisual(beltCode: Int?): SeatOccupantVisual = when (beltCode) {
        null -> SeatOccupantVisual.None
        BELT_FASTENED_CODE -> SeatOccupantVisual.BeltFastened
        else -> SeatOccupantVisual.BeltOpen
    }
}
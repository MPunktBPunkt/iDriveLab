package lab.idrive.feature.cds.vehicle

/**
 * Evidence class for a CDS datapoint shown in Fahrerprofil.
 * See `docs/basic/FAHRERPROFIL.md`.
 */
enum class VehicleDataEvidence {
    /** Parsed and subscribed in this app (FACT). */
    FACT,
    /** Observed on real F20 in a documented field session or raw capture. */
    MEASURED,
    HUMAN_OBSERVED,
    SOURCE_DOCUMENTATION,
    INFERENCE,
    UNKNOWN,
    NOT_CAPTURED,
    REJECTED,
}
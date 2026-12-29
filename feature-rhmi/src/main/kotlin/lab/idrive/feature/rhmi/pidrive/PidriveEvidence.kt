package lab.idrive.feature.rhmi.pidrive

/** Matches docs/basic/RHMI-PROTOCOL-REFERENCES.md — not F20 claims. */
enum class PidriveEvidenceTier {
    MEASURED,
    DESCRIPTION_FACT,
    SOURCE_DOCUMENTATION_FACT,
    SOURCE_CODE_FACT,
    STRUCTURAL_ONLY,
    UNKNOWN,
    REJECTED_SCOPED,
}
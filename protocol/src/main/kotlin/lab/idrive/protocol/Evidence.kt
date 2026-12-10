package lab.idrive.protocol

/**
 * Vocabulary for claims. A label describes where a statement comes from.
 * It is not a judgement that a head unit can or cannot do something.
 */
object Evidence {
    /** Bytes or an action this process actually performed or received. */
    const val OBSERVED = "OBSERVED"

    /** Shape taken from iDriveSim or its docs. Not re-measured in this repository. */
    const val SIMULATOR = "SIMULATOR"

    /** Named in a source, but not confirmed on the F20 by a session stored here. */
    const val UNVERIFIED = "UNVERIFIED"

    /** The field is present because we do not know the value. */
    const val UNKNOWN = "UNKNOWN"

    /** A catalogue expectation. False from the head unit is not the same thing. */
    const val EXPECTED = "EXPECTED"
}

package lab.idrive.console.security

/**
 * Field reference constants from [docs/examples/b3-gateb-sas-wire-reference.json].
 * Desk SAS test: PKCS#7 is independent of the challenge; signChallenge uses these bytes offline.
 */
object SasWireReference {
    const val B3_EXAMPLE_CHALLENGE_HEX = "0d92ddbdf2dca3b3bdfd1ba935c91af62"
    const val B3_CHALLENGE_SOURCE = "b3_gateb_reference"
}
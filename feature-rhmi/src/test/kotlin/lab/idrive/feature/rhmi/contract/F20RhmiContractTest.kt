package lab.idrive.feature.rhmi.contract

import lab.idrive.feature.rhmi.hu.HuActionMap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

class F20RhmiContractTest {
    private val contract = F20RhmiContract.loadClasspath()
    private val xml = requireNotNull(javaClass.getResourceAsStream("/id5/ui_description.xml"))
        .readBytes()
        .toString(StandardCharsets.UTF_8)
    private val actionMap = HuActionMap.fromDescriptionXml(xml)

    @Test
    fun contract_has178_actions_and_expected_sha() {
        assertEquals(178, contract.actionCases.size)
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = requireNotNull(javaClass.getResourceAsStream("/f20-rhmi-contract.json")).readBytes()
        val sha = digest.digest(bytes).joinToString("") { "%02x".format(it) }
        assertEquals(F20RhmiContract.EXPECTED_SHA256, sha)
    }

    @Test
    fun every_contract_actionId_known_in_hu_action_map() {
        contract.distinctActionIds.forEach { id ->
            assertTrue(actionMap.isKnown(id), "actionId $id from F20 contract must parse from ui_description.xml")
        }
    }

    @Test
  fun `r1f ack steps retain confirmId success and property metadata`() {
        val ackStep = contract.actionCases
            .flatMap { it.steps }
            .firstOrNull { it.method == "rhmi_ackActionEvent" && it.confirmId != null }
        requireNotNull(ackStep) { "fixture must contain an ack step with confirmId" }
        assertEquals(1, ackStep.confirmId)
        assertEquals(true, ackStep.success)
        val tableStep = contract.actionCases
            .flatMap { it.steps }
            .firstOrNull { it.totalRows != null && it.numColumns != null }
        requireNotNull(tableStep) { "fixture must contain virtual table step headers" }
        assertTrue(tableStep.totalRows!! > 0)
        assertTrue(tableStep.numColumns!! > 0)
    }
}
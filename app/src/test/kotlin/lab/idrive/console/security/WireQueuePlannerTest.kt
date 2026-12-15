package lab.idrive.console.security

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WireQueuePlannerTest {
    private fun strategy(id: String, app: String = "lab.idrive.console") =
        CertStrategy(id, app, 1, byteArrayOf(0x30, id.length.toByte()))

    @Test
    fun mandatory_withKit_selectsOnlyKit() {
        val kit = strategy(WireQueuePlanner.REQUIRED_KIT_STRATEGY)
        val other = strategy("oem_merge_split_get_cert")
        val plan = WireQueuePlanner.plan(
            listOf(other, kit),
            vehicleBmwWire = false,
            carProberWire = true,
            fieldKitMandatory = true,
            oneShot = true,
        )
        assertEquals("REQUIRED_MATCH", plan.selectionStatus)
        assertEquals(WireQueuePlanner.REQUIRED_KIT_STRATEGY, plan.selectedStrategy)
        assertEquals(listOf(kit), plan.strategies)
        assertTrue(plan.wireAttempt)
    }

    @Test
    fun mandatory_missingKit_noWire() {
        val plan = WireQueuePlanner.plan(
            listOf(strategy("oem_merge_split_get_cert")),
            vehicleBmwWire = false,
            carProberWire = true,
            fieldKitMandatory = true,
            oneShot = true,
        )
        assertEquals("REQUIRED_MISSING", plan.selectionStatus)
        assertEquals(null, plan.selectedStrategy)
        assertTrue(plan.strategies.isEmpty())
        assertFalse(plan.wireAttempt)
    }

    @Test
    fun mandatory_withKit_oneShotOff_stillOnlyKit() {
        val kit = strategy(WireQueuePlanner.REQUIRED_KIT_STRATEGY)
        val plan = WireQueuePlanner.plan(
            listOf(kit, strategy("oem_getCertificates")),
            vehicleBmwWire = false,
            carProberWire = true,
            fieldKitMandatory = true,
            oneShot = false,
        )
        assertEquals("REQUIRED_MATCH", plan.selectionStatus)
        assertEquals(listOf(kit), plan.strategies)
    }

    @Test
    fun optional_multiSweep_returnsSortedFullList() {
        val strategies = listOf(
            strategy("oem_getCertificates"),
            strategy(WireQueuePlanner.REQUIRED_KIT_STRATEGY),
        )
        val plan = WireQueuePlanner.plan(
            strategies,
            vehicleBmwWire = false,
            carProberWire = false,
            fieldKitMandatory = false,
            oneShot = false,
        )
        assertEquals("FULL_SWEEP", plan.selectionStatus)
        assertEquals(2, plan.strategies.size)
        assertEquals(WireQueuePlanner.REQUIRED_KIT_STRATEGY, plan.strategies.first().strategyId)
    }

    @Test
    fun optional_oneShot_prefersOemMergeWhenNoKit() {
        val merge = strategy("oem_merge_split_get_cert")
        val plan = WireQueuePlanner.plan(
            listOf(strategy("oem_getCertificates"), merge),
            vehicleBmwWire = false,
            carProberWire = true,
            fieldKitMandatory = false,
            oneShot = true,
        )
        assertEquals("ONE_SHOT_PRIORITY", plan.selectionStatus)
        assertEquals(merge.strategyId, plan.selectedStrategy)
    }
}
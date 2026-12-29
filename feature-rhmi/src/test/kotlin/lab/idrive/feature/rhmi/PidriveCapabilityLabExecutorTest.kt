package lab.idrive.feature.rhmi

import lab.idrive.feature.rhmi.pidrive.ActionResearchMode
import lab.idrive.feature.rhmi.pidrive.PidriveCapabilityLabExecutor
import lab.idrive.feature.rhmi.pidrive.PidriveExecutionContext
import lab.idrive.feature.rhmi.pidrive.PidriveResearchJournal
import lab.idrive.feature.rhmi.pidrive.PidriveResearchOperations
import lab.idrive.feature.rhmi.pidrive.PidriveWirePhase
import lab.idrive.feature.rhmi.pidrive.ResearchTechnique
import lab.idrive.protocol.etch.RhmiTriggerArg
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class PidriveCapabilityLabExecutorTest {
    @BeforeEach
    fun resetJournal() {
        PidriveResearchJournal.clear()
    }

    @Test
    fun executeVisiblePlanSendsTriggerWithParam23() = runBlocking {
        val session = RhmiPidriveLab.SessionState(activeScreen = RhmiPidriveLab.Screen.ACTIONS)
        val plan = PidriveResearchOperations.planForAction(ActionResearchMode.VISIBLE, "")!!
        val ops = mutableListOf<RhmiDebugOp>()
        val result = PidriveCapabilityLabExecutor.execute(
            session,
            plan,
            PidriveExecutionContext(handle = 21),
        ) { op ->
            ops += op
            RhmiDebugOpResult(ok = true)
        }
        assertTrue(result.ok)
        val trigger = ops.filterIsInstance<RhmiDebugOp.TriggerEvent>().single()
        assertEquals(11, trigger.eventId)
        assertEquals(RhmiTriggerArg.BoolValue(true), trigger.args?.get(23))
        assertEquals(PidriveWirePhase.WIRE_SENT, session.observation.lastWirePhase)
    }

    @Test
    fun ackSkippedWhenActionMismatch() = runBlocking {
        val session = RhmiPidriveLab.SessionState()
        val plan = PidriveResearchOperations.planForAction(ActionResearchMode.ACK_TARGET_STATE, "")!!
        val ops = mutableListOf<RhmiDebugOp>()
        PidriveCapabilityLabExecutor.execute(
            session,
            plan,
            PidriveExecutionContext(handle = 21, huActionId = 999),
        ) { op ->
            ops += op
            RhmiDebugOpResult(ok = true)
        }
        assertTrue(ops.none { it is RhmiDebugOp.AckActionEvent })
        assertTrue(ops.any { it is RhmiDebugOp.SetDataString })
    }

    @Test
    fun diagnosticVisiblePlanHasMission() {
        val entry = lab.idrive.feature.rhmi.pidrive.PidriveResearchConfig.diagnosticEntries
            .first { it.id == "diag_visible" }
        val plan = PidriveCapabilityLabExecutor.enrichDiagnosticPlan(entry)
        assertEquals(ResearchTechnique.VISIBLE, plan.technique)
        assertEquals("E22-VISIBLE-001", plan.missionId)
        assertEquals(1, plan.triggerEvents.size)
    }
}
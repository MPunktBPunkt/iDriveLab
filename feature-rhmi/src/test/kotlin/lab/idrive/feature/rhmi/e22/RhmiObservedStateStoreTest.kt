package lab.idrive.feature.rhmi.e22

import lab.idrive.feature.rhmi.HuMenuEvent
import lab.idrive.feature.rhmi.RhmiExperimentPhase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RhmiObservedStateStoreTest {
    private val store = RhmiObservedStateStore()

    @Test
    fun readyDoesNotSetObservedHuState() {
        store.reset("id5-spotify-basic-rhmi", 1L)
        store.ingestMenuEvent(HuMenuEvent.RhmiReady(2L))
        assertNull(store.snapshot().observedHuState.stateId)
        assertEquals(RhmiConnectionObservation.READY, store.snapshot().connectionState)
    }

    @Test
    fun descriptionState570IsNotObservedHuState() {
        val hint = store.descriptionStateHintForListModel(570)
        assertEquals(570 to 18, hint)
        assertNull(store.snapshot().observedHuState.stateId)
    }

    @Test
    fun focusEvent1SetsObservedState() {
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=1 componentId=24 focused=true",
            10L,
            mapOf("eventId" to "1", "componentId" to "24", "focused" to "true"),
        )
        assertEquals(24, store.snapshot().observedHuState.stateId)
        val t = store.snapshot().transitions.last()
        assertEquals("FOCUS_GAINED", t.kind)
    }

    @Test
    fun focusEvent1ConfirmsArmedVisibleWait() {
        store.beginFocusVisibleWait(12)
        assertNull(store.snapshot().focusVisibleConfirmedStateId)
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=1 componentId=12 focused=true",
            11L,
            mapOf("eventId" to "1", "componentId" to "12", "focused" to "true"),
        )
        assertEquals(12, store.snapshot().focusVisibleConfirmedStateId)
    }

    @Test
    fun visibleEventSetsVisibilityNotReady() {
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=11  visible=true",
            5L,
            mapOf("eventId" to "11", "visible" to "true"),
        )
        assertEquals(RhmiVisibilityObservation.VISIBLE, store.snapshot().visibility)
    }

    @Test
    fun reconnectClearsHuState() {
        store.ingestWireItem("rhmi_onHmiEvent", "state=24", 1L, mapOf("state" to "24", "eventId" to "6"))
        store.onDisconnected(2L)
        assertNull(store.snapshot().observedHuState.stateId)
        assertEquals(RhmiVisibilityObservation.UNKNOWN, store.snapshot().visibility)
    }

    @Test
    fun actionLifecycleSetsReceived() {
        store.ingestWireItem(
            "rhmi_onActionEvent",
            "actionId=238",
            3L,
            mapOf("actionId" to "238"),
        )
        assertEquals(238, store.snapshot().lastAction?.actionId)
        assertEquals(RhmiInteractionObservation.ACTION_RECEIVED, store.snapshot().interaction)
    }

    @Test
    fun ackSentIsNotAckAccepted() {
        store.noteAckLifecycle(238, 447, 24, targetDataSet = true, ackSent = true, timestampMs = 4L)
        val ack = store.snapshot().lastAck!!
        assertTrue(ack.ackSent)
        assertTrue(ack.targetDataSet)
        assertEquals(RhmiObservationConfidence.APP_SENT, ack.confidence)
    }

    @Test
    fun listIndexParsing() {
        store.ingestWireItem(
            "rhmi_onActionEvent",
            "actionId=334  listIndex=2",
            5L,
            mapOf("actionId" to "334", "listIndex" to "2", "modelId" to "570"),
        )
        assertEquals(2, store.snapshot().lastListIndex)
        assertEquals(570, store.snapshot().lastListModelId)
    }

    @Test
    fun event7ClassifiedMultimediaInfo() {
        store.ingestWireItem("rhmi_onHmiEvent", "eventId=7", 1L, mapOf("eventId" to "7"))
        val ev = store.snapshot().lastEvent!!
        assertEquals("MULTIMEDIA_INFO", ev.eventType)
        assertEquals(636, Id5DescriptionCatalog.MultimediaInfo.TITLE)
    }

    @Test
    fun event8ClassifiedStatusbar() {
        store.ingestWireItem("rhmi_onHmiEvent", "eventId=8", 1L, mapOf("eventId" to "8"))
        assertEquals("STATUSBAR_EVENT", store.snapshot().lastEvent!!.eventType)
    }

    @Test
    fun event11ClassifiedVisible() {
        store.ingestWireItem("rhmi_onHmiEvent", "eventId=11", 1L, mapOf("eventId" to "11"))
        assertEquals("VISIBLE", store.snapshot().lastEvent!!.eventType)
    }

    @Test
    fun popupEvent5JournalWithoutAssumingState13() {
        store.ingestWireItem("rhmi_onHmiEvent", "eventId=5", 1L, mapOf("eventId" to "5"))
        val t = store.snapshot().transitions.last()
        assertEquals("POPUP_EVENT", t.kind)
        assertNull(t.stateAfter)
    }

    @Test
    fun icPathsSeparated() {
        store.noteIcPathA(1L)
        store.noteIcPathB(2L)
        val ic = store.snapshot().instrumentCluster
        assertEquals(540, ic.pathA?.titleModel)
        assertEquals(636, ic.pathB?.titleModel)
        assertNotEquals(ic.pathA?.titleModel, ic.pathB?.titleModel)
    }

    @Test
    fun modelsNotAliased() {
        assertTrue(Id5DescriptionCatalog.modelsAreDistinct(636, 539))
        assertTrue(Id5DescriptionCatalog.modelsAreDistinct(638, 461))
        assertTrue(Id5DescriptionCatalog.modelsAreDistinct(535, 458))
    }

    @Test
    fun linkActionStructuralOnly() {
        store.ingestWireItem("rhmi_onHmiEvent", "eventId=2", 1L, mapOf("eventId" to "2"))
        assertTrue(store.snapshot().transitions.any { it.detail == "STRUCTURAL_ONLY" })
    }

    @Test
    fun debugSetStateRequestDoesNotSetObservedState() {
        store.noteDebugSetStateRequest(18, 1L)
        assertEquals(18, store.snapshot().requestedHuState?.stateId)
        assertNull(store.snapshot().observedHuState.stateId)
    }

    @Test
    fun humanObservationSeparateConfidence() {
        store.recordHumanObservation("Audio", "Welche Ansicht?", "M1")
        val t = store.snapshot().transitions.last()
        assertEquals(RhmiObservationConfidence.HUMAN_OBSERVATION, t.confidence)
    }

    @Test
    fun connectionFromMenuMapsReady() {
        assertEquals(
            RhmiConnectionObservation.READY,
            RhmiObservedStateStore.connectionFromMenu(RhmiExperimentPhase.READY, lab.idrive.feature.rhmi.MenuPhase.REGISTERED),
        )
    }

    @Test
    fun t8_openPlaybackState24() {
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=11 componentId=24 visible=true",
            1L,
            mapOf("eventId" to "11", "componentId" to "24", "visible" to "true"),
        )
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=6 componentId=24",
            2L,
            mapOf("eventId" to "6", "componentId" to "24"),
        )
        store.ingestWireItem(
            "rhmi_onActionEvent",
            "actionId=238",
            3L,
            mapOf("actionId" to "238"),
        )
        assertEquals(24, store.snapshot().observedHuState.stateId)
    }

    @Test
    fun t8_queueToolbar204() {
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=11 componentId=24 visible=true",
            1L,
            mapOf("eventId" to "11", "componentId" to "24", "visible" to "true"),
        )
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=6 componentId=24 visible=false",
            2L,
            mapOf("eventId" to "6", "componentId" to "24", "visible" to "false"),
        )
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=11 componentId=12 visible=true",
            3L,
            mapOf("eventId" to "11", "componentId" to "12", "visible" to "true"),
        )
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=6 componentId=12",
            4L,
            mapOf("eventId" to "6", "componentId" to "12"),
        )
        store.ingestWireItem(
            "rhmi_onActionEvent",
            "actionId=278 listIndex=0",
            5L,
            mapOf("actionId" to "278", "listIndex" to "0"),
        )
        assertEquals(12, store.snapshot().observedHuState.stateId)
    }

    @Test
    fun t8_delayedVisibleState11After24Hidden() {
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=11 componentId=11 visible=true",
            1L,
            mapOf("eventId" to "11", "componentId" to "11", "visible" to "true"),
        )
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=11 componentId=24 visible=false",
            2L,
            mapOf("eventId" to "11", "componentId" to "24", "visible" to "false"),
        )
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=11 componentId=11 visible=true",
            3L,
            mapOf("eventId" to "11", "componentId" to "11", "visible" to "true"),
        )
        store.ingestWireItem(
            "rhmi_onHmiEvent",
            "eventId=6 componentId=11",
            4L,
            mapOf("eventId" to "6", "componentId" to "11"),
        )
        assertEquals(11, store.snapshot().observedHuState.stateId)
        assertEquals(RhmiVisibilityObservation.VISIBLE, store.snapshot().visibility)
    }
}
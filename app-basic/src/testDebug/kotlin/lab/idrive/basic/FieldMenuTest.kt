package lab.idrive.basic

import lab.idrive.feature.rhmi.HuMenuEvent
import lab.idrive.feature.rhmi.HuMenuState
import lab.idrive.feature.rhmi.MenuPhase
import lab.idrive.feature.rhmi.RhmiExperimentPhase
import lab.idrive.feature.rhmi.withEvent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class FieldMenuTest {
    @Test
    fun confirmationIsInvalidAfterConsumptionOrReconnect() {
        val ticket = Any()
        val confirmation = FieldConfirmation("basic-vehicle", ticket)
        assertTrue(confirmation.matches(ticket))
        assertFalse(confirmation.matches(null))
        assertFalse(confirmation.matches(Any()))
    }

    @Test
    fun phoneSwitchIsOnlyForIdleDebugSessionsOutsideAdbLaunches() {
        for (launch in MenuLaunch.entries) {
            assertEquals(launch == MenuLaunch.NORMAL, canSwitchPhoneMode(launch, true, true, 0f))
            assertFalse(canSwitchPhoneMode(launch, false, true, 0f))
            assertFalse(canSwitchPhoneMode(launch, true, false, 0f))
            assertFalse(canSwitchPhoneMode(launch, true, true, 5f))
        }
        assertTrue(canSwitchPhoneMode(MenuLaunch.NORMAL, true, true, null))
    }

    @Test
    fun onlyOneDebugProcessConsumesTheFieldMarker(
        @TempDir dir: File,
    ) {
        dir.resolve("DESCRIPTION").writeText("cached")
        assertEquals(MenuLaunch.NORMAL, consumeMenuLaunch(dir, debug = true))
        dir.resolve("launch-f20").createNewFile()
        assertEquals(MenuLaunch.NORMAL, consumeMenuLaunch(dir, debug = false))
        assertEquals(MenuLaunch.F20, consumeMenuLaunch(dir, debug = true))
        assertEquals(MenuLaunch.NORMAL, consumeMenuLaunch(dir, debug = true))
        dir.resolve("launch").createNewFile()
        dir.resolve("launch-f20").createNewFile()
        assertEquals(MenuLaunch.SIMULATOR, consumeMenuLaunch(dir, debug = true))
        assertEquals(MenuLaunch.NORMAL, consumeMenuLaunch(dir, debug = true))
    }

    @Test
    fun requiresMatchingConfirmationAndFreshSessionForEveryProfile() {
        val idle = HuMenuState()
        for (id in BasicRhmiCatalog.FIELD_RUN_PROFILE_IDS) {
            assertFalse(idle.canStartFieldRun(id, null, 0f))
            assertFalse(idle.canStartFieldRun(id, "other", 0f))
            assertFalse(idle.canStartFieldRun(id, id, 1f))
            assertTrue(idle.canStartFieldRun(id, id, 0f))
            assertTrue(idle.canStartFieldRun(id, id, null))
            for (phase in listOf(MenuPhase.REGISTERING, MenuPhase.REGISTERED, MenuPhase.FAILED)) {
                val used = HuMenuState(phase = phase, menuProfileId = id)
                assertFalse(used.canStartFieldRun(id, id, 0f))
                assertEquals(phase != MenuPhase.REGISTERING, used.canEndFieldRun())
                assertTrue(used.withEvent(HuMenuEvent.Closed(1)).canStartFieldRun(id, id, 0f))
                assertTrue("launch=F20\nprofile=$id" in menuLogText(used, MenuLaunch.F20))
            }
        }
        assertFalse(idle.canStartFieldRun("remote", "remote", 0f))
        assertFalse(HuMenuState(phase = MenuPhase.REGISTERED, rhmiPhase = RhmiExperimentPhase.BOOTSTRAPPING).canEndFieldRun())
    }
}

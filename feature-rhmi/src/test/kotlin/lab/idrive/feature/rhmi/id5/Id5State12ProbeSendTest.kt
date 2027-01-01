package lab.idrive.feature.rhmi.id5

import kotlinx.coroutines.runBlocking
import lab.idrive.feature.rhmi.RhmiDebugOp
import lab.idrive.feature.rhmi.RhmiDebugOpResult
import lab.idrive.protocol.etch.RhmiPropertyId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class Id5State12ProbeSendTest {
    @Test
    fun requiresFocusBeforeWireOps() = runBlocking {
        val ops = mutableListOf<RhmiDebugOp>()
        val result = Id5State12ProbeSend.send(
            handle = 3,
            stage = Id5State12ProbeStage.STAGE_1,
            chromeVariant = Id5State12ChromeVariant.HIDE_TOOLBAR_LIST,
            jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()),
            execute = {
                ops += it
                RhmiDebugOpResult(true)
            },
            waitStateFocus = { _, _ -> false },
            unsafeWithoutFocus = false,
        )
        assertFalse(result.ok)
        assertEquals(Id5State12ProbeSend.Step.FOCUS_WAIT, result.failedStep)
        assertTrue(ops.isEmpty())
    }

    @Test
    fun orderFocusPropertiesThenImage() = runBlocking {
        val ops = mutableListOf<RhmiDebugOp>()
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
        val result = Id5State12ProbeSend.send(
            handle = 3,
            stage = Id5State12ProbeStage.STAGE_2,
            chromeVariant = Id5State12ChromeVariant.HIDE_TOOLBAR_LIST,
            jpeg = jpeg,
            execute = {
                ops += it
                RhmiDebugOpResult(true, wireRequestId = ops.size.toLong())
            },
            waitStateFocus = { _, _ -> true },
            unsafeWithoutFocus = false,
        )
        assertTrue(result.ok)
        assertTrue(ops.first() is RhmiDebugOp.SetProperty)
        assertTrue(ops.any { it is RhmiDebugOp.SetDataString && it.modelId == 524 })
        val imageProps = ops.filterIsInstance<RhmiDebugOp.SetProperty>()
            .filter { it.componentId == 71 }
        assertEquals(400, imageProps.first { it.propertyId == RhmiPropertyId.WIDTH }.value.toInt())
        assertEquals(240, imageProps.first { it.propertyId == RhmiPropertyId.HEIGHT }.value.toInt())
        assertTrue(ops.last() is RhmiDebugOp.SetDataImage)
        assertEquals(528, (ops.last() as RhmiDebugOp.SetDataImage).modelId)
    }

    @Test
    fun variantBPushesListInsteadOfHiding() = runBlocking {
        val ops = mutableListOf<RhmiDebugOp>()
        Id5State12ProbeSend.send(
            handle = 3,
            stage = Id5State12ProbeStage.STAGE_1,
            chromeVariant = Id5State12ChromeVariant.PUSH_TOOLBAR_LIST_OFFSCREEN,
            jpeg = byteArrayOf(1, 2, 3),
            execute = {
                ops += it
                RhmiDebugOpResult(true)
            },
            waitStateFocus = { _, _ -> true },
            unsafeWithoutFocus = false,
        )
        val listOps = ops.filterIsInstance<RhmiDebugOp.SetProperty>().filter { it.componentId == 70 }
        assertEquals(1, listOps.size)
        assertEquals(RhmiPropertyId.POSITION_X, listOps.single().propertyId)
        assertEquals(Id5State12ProbeSend.OFFSCREEN_X.toString(), listOps.single().value)
    }
}
package pk.qist.customer.ui.state

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class RequestSlotTest {
    @Test fun duplicateAndSuccess() = runTest {
        val slot = RequestSlot(this)
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        slot.start(onFailure = { throw it }) { calls++; gate.await() }
        slot.start(onFailure = { throw it }) { calls++ }
        runCurrent()
        assertEquals(1, calls)
        assertEquals(RequestStatus.Running, slot.status.value)
        gate.complete(Unit)
        runCurrent()
        assertEquals(RequestStatus.Done, slot.status.value)
    }

    @Test fun failureAndReplacementDoNotClearNewRequest() = runTest {
        val slot = RequestSlot(this)
        val gate = CompletableDeferred<Unit>()
        var oldFinished = false
        var failure: Exception? = null
        slot.start(onFailure = { throw it }, onFinish = { oldFinished = true }) { gate.await() }
        runCurrent()
        slot.start(replace = true, onFailure = { failure = it }) { throw java.io.IOException("offline") }
        runCurrent()
        assertFalse(oldFinished)
        assertTrue(failure is java.io.IOException)
        assertEquals(RequestStatus.Failed, slot.status.value)
    }

    @Test fun cancellationClearsWithoutReportingFailure() = runTest {
        val slot = RequestSlot(this)
        val gate = CompletableDeferred<Unit>()
        slot.start(onFailure = { throw it }) { gate.await() }
        runCurrent()
        slot.cancel()
        runCurrent()
        assertEquals(RequestStatus.Idle, slot.status.value)
    }
}

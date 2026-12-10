package pk.qist.customer.ui.state

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal enum class RequestStatus { Idle, Running, Done, Failed }

/** Main-thread confined operation owner. Reads may replace reads; writes must not be replaced. */
internal class RequestSlot(private val scope: CoroutineScope) {
    private var job: Job? = null
    private var generation = 0L
    private val mutableStatus = MutableStateFlow(RequestStatus.Idle)
    val status = mutableStatus.asStateFlow()
    val running get() = mutableStatus.value == RequestStatus.Running

    fun start(
        replace: Boolean = false,
        onStart: () -> Unit = {},
        onFailure: suspend (Exception) -> Unit,
        onFinish: () -> Unit = {},
        block: suspend () -> Unit,
    ) {
        if (running && !replace) return
        val version = ++generation
        job?.cancel()
        mutableStatus.value = RequestStatus.Running
        onStart()
        val next = scope.launch(start = CoroutineStart.LAZY) {
            var outcome = RequestStatus.Idle
            try {
                block()
                outcome = RequestStatus.Done
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                outcome = RequestStatus.Failed
                if (version == generation) onFailure(error)
            } finally {
                if (version == generation) {
                    job = null
                    mutableStatus.value = outcome
                    onFinish()
                }
            }
        }
        job = next
        next.start()
    }

    fun cancel() {
        ++generation
        job?.cancel()
        job = null
        mutableStatus.value = RequestStatus.Idle
    }
}

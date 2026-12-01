package github.com.hukuta94.delivery.frontend

import kotlin.coroutines.cancellation.CancellationException

/** Runs the [block]; on failure logs it with the [message] and returns null. Cancellation passes through. */
@Suppress("TooGenericExceptionCaught")
internal inline fun <T> logFailure(
    message: String,
    block: () -> T,
): T? = try {
    block()
} catch (error: CancellationException) {
    throw error
} catch (error: Throwable) {
    console.error(message, error)
    null
}

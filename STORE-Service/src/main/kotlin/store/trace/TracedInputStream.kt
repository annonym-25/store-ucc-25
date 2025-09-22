package store.trace

import io.opentelemetry.api.trace.Span
import io.opentelemetry.api.trace.StatusCode
import java.io.FilterInputStream
import java.io.InputStream

/**
 * This is necessary for more accurate tracing of requests that return streams.
 * The stream is open as long as the request is active meaning the request ends when the stream is closed.
 */
class TracedInputStream(
    delegate: InputStream,
    private val span: Span
) : FilterInputStream(delegate) {

    override fun close() {
        try {
            super.close()
            span.setStatus(StatusCode.OK)
        } catch (e: Exception) {
            span.recordException(e)
            span.setStatus(StatusCode.ERROR)
            throw e
        } finally {
            span.end()
        }
    }
}
package store.trace

import io.opentelemetry.api.trace.StatusCode
import io.opentelemetry.api.trace.Tracer
import store.StoreResource.Companion.log
import java.io.InputStream

inline fun <T> trace(
    tracer: Tracer,
    name: String,
    attrs: Map<String, String> = emptyMap(),
    block: () -> T
): T {
    val span = tracer.spanBuilder(name).startSpan()
    return span.makeCurrent().use {
        try {
            attrs.forEach { (k, v) -> span.setAttribute(k, v) }
            val result = block()
            span.setStatus(StatusCode.OK)
            result
        } catch (e: Exception) {
            span.recordException(e)
            span.setStatus(StatusCode.ERROR)
            throw e
        } finally {
            span.end()
        }
    }
}

inline fun traceStream(
    tracer: Tracer,
    name: String,
    attrs: Map<String, String> = emptyMap(),
    block: () -> InputStream
): InputStream {
    val span = tracer.spanBuilder(name).startSpan()
    val scope = span.makeCurrent()

    return try {
        attrs.forEach { (k, v) -> span.setAttribute(k, v) }
        val realStream = block()
        TracedInputStream(realStream, span)
    } catch (e: Exception) {
        span.recordException(e)
        span.setStatus(StatusCode.ERROR)
        span.end()
        scope.close()
        throw e
    } finally {
        scope.close()
    }
}

fun checkVersionHeader(version: Long?) {
    if (version == null) {
        log.warn("Storing without version header disables concurrency control for this request! This is a hail-mary write!")
    }
}
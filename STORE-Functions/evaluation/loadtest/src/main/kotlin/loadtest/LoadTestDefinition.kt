package loadtest

import io.vertx.core.buffer.Buffer
import io.vertx.core.http.HttpMethod

data class LoadTestDefinition(
  val name: String,
  val url: String,
  val method: HttpMethod = HttpMethod.GET,
  val headers: Map<String, String> = emptyMap(),
  val totalRequests: Int,
  val ratePerSecond: RateSchedule = RateSchedule.unlimited(),
  val bodySupplier: suspend (Int) -> Buffer?
)

inline fun wrap(crossinline supplier: (Int) -> String): (Int) -> Buffer {
  return { index -> Buffer.buffer(supplier(index)) }
}

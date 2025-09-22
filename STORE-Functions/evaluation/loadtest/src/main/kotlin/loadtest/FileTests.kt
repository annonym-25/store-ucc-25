package loadtest

import io.vertx.core.buffer.Buffer
import io.vertx.core.http.HttpMethod
import java.util.*

fun getStoreFileTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Store Function Test",
  url = "http://store-function.default.<<ip>>.nip.io/store",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 1000,
  bodySupplier = wrap { index ->
    "\"Hello from request $index\""
  }
)


fun getStoreWithNameTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Store With Filename",
  url = "http://store-function.default.<<ip>>.nip.io/storeWithName",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 29400,
  ratePerSecond = RateSchedule().apply {
    ramp(1, 0.16, 600)
  },
  bodySupplier = wrap { index ->
    val indexMod = index % 1000
    val filename = "file_$indexMod.txt"
    val content = "This is request $index"
    """{"name": "$filename", "content": "$content"}"""
  }
)

fun getStoreWithNewNameTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Store With New Filename",
  url = "http://store-function.default.<<ip>>.nip.io/storeWithName",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 1000,
  bodySupplier = wrap { index ->
    val filename = "file_${UUID.randomUUID()}.txt"
    val content = "This is file $index"
    """{"name": "$filename", "content": "$content"}"""
  }
)


fun getRetrieveFileTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Retrieve Function Test",
  url = "http://retrieve-function.default.<<ip>>.nip.io/retrieve",
  method = HttpMethod.GET,
  headers = emptyMap(),
  totalRequests = 150000,
  ratePerSecond = RateSchedule().apply {
    ramp(1, 0.83, 600)
  },
  bodySupplier = { null }
)

/**
 * This is a test that gradually increases the load so memory and CPU usage can be analyzed.
 */
fun getRetrieveFileLongTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Retrieve Function Test",
  url = "http://retrieve-function.default.<<ip>>.nip.io/retrieve",
  method = HttpMethod.GET,
  headers = emptyMap(),
  totalRequests = 4000000,
  ratePerSecond = RateSchedule().apply {
    ramp(1, 0.3, 3600)
  },
  bodySupplier = { null }
)

/**
 * This only works after [getStoreWithNameTest] ran at least once.
 */
fun getRetrieveMultipleFileTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Retrieve Multiple Function Test",
  url = "http://retrieve-function.default.<<ip>>.nip.io/retrieve",
  method = HttpMethod.POST,
  headers = emptyMap(),
  totalRequests = 1000,
  bodySupplier = wrap { index -> "\"file_$index.txt\"" }
)

fun getStoreFileIncreasingSizeTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Store Function Test",
  url = "http://store-function.default.<<ip>>.nip.io/storeWithName",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 100,
  ratePerSecond = RateSchedule.sequential(),
  bodySupplier = wrap { index ->
    val filename = "file_size_${index}"
    val content = createBuffer(1024 * index * 1024)
    """{"name": "$filename", "content": $content}"""
  }
)


/**
 * This only works after [getStoreFileIncreasingSizeTest] ran at least once.
 */
fun getRetrieveFileIncreasingSizeTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Retrieve Multiple Function Test",
  url = "http://retrieve-function.default.<<ip>>.nip.io/retrieve",
  method = HttpMethod.POST,
  headers = emptyMap(),
  totalRequests = 600,
  ratePerSecond = RateSchedule.sequential(),
  bodySupplier = wrap { index -> "\"file_size_${index / 6}\"" }
)

private fun createBuffer(sizeInBytes: Int): Buffer {
  val prefix = "\"Size $sizeInBytes".toByteArray()
  val filler = 'A'.code.toByte()
  val payload = ByteArray((sizeInBytes - prefix.size).coerceAtLeast(0)) { filler }

  return Buffer.buffer()
    .appendBytes(prefix)
    .appendBytes(payload)
    .appendByte('"'.code.toByte())
}


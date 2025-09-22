package loadtest

import io.vertx.core.buffer.Buffer
import io.vertx.core.http.HttpMethod
import java.util.*

fun getStoreRowTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Store Row",
  url = "http://store-row-function.default.<<ip>>.nip.io/store",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 1000,
  bodySupplier = wrap { index ->
    "\"testKey_$index\""
  }
)

fun getStoreSimpleRowTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Store Simple Row",
  url = "http://store-row-function.default.<<ip>>.nip.io/storeSimple",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 1000,
  bodySupplier = wrap { index ->
    "\"testSimple\""
  }
)

fun getStoreRowNewKeyTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Store Row New Key",
  url = "http://store-row-function.default.<<ip>>.nip.io/store",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 1000,
  bodySupplier = wrap { index ->
    "\"testKey_${UUID.randomUUID()}\""
  }
)

/**
 * This test has to be run at least once, since the tables should already exist
 */
fun getStoreDifferentTables(): LoadTestDefinition = LoadTestDefinition(
  name = "Store With Data Different Tables",
  url = "http://store-row-function.default.<<ip>>.nip.io/storeWithData",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 150000,
  ratePerSecond = RateSchedule().apply {
    ramp(1, 0.83, 600)
  },
  bodySupplier = wrap { index ->
    val indexMod = index % 50
    val table = "table_$indexMod"
    val key = "key_$index"
    """
      {
        "table": "$table",
        "key": "$key",
        "columns": {
          "col1": "val1_$index",
          "col2": "val2_$index",
          "col3": "val3"
        }
      }
      """.trimIndent()
  }
)

fun getStoreDifferentNewTables(): LoadTestDefinition = LoadTestDefinition(
  name = "Store With Data New Tables",
  url = "http://store-row-function.default.<<ip>>.nip.io/storeWithData",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 50,
  bodySupplier = wrap { index ->
    val table = "table_${UUID.randomUUID().toString().replace("-", "_")}_$index"
    val key = "key_$index"
    """
        {
          "table": "$table",
          "key": "$key",
          "columns": {
            "col1": "val1_$index",
            "col2": "val2_$index",
            "col3": "val3"
          }
        }
        """.trimIndent()
  }
)


fun getStoreDifferentCols(): LoadTestDefinition = LoadTestDefinition(
  name = "Store With Data Cols",
  url = "http://store-row-function.default.<<ip>>.nip.io/storeWithData",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 50,
  bodySupplier = wrap { index ->
    val table = "table_StoreDifferentCols"
    val key = "key"
    """
        {
          "table": "$table",
          "key": "$key",
          "columns": {
            "col_$index": "val1_$index"
          }
        }
        """.trimIndent()
  }
)

fun getStoreDifferentNewCols(): LoadTestDefinition = LoadTestDefinition(
  name = "Store With Data New Cols",
  url = "http://store-row-function.default.<<ip>>.nip.io/storeWithData",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 50,
  bodySupplier = wrap { index ->
    val table = "table_StoreDifferentNewCols"
    val key = "key"
    """
        {
          "table": "$table",
          "key": "$key",
          "columns": {
            "col_${UUID.randomUUID().toString().replace("-", "_")}": "val1_$index"
          }
        }
        """.trimIndent()
  }
)

fun getRetrieveRowTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Retrieve Row",
  url = "http://retrieve-row-function.default.<<ip>>.nip.io/retrieve",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 1000,
  bodySupplier = wrap { index ->
    "\"testKey_$index\""
  }
)

fun getRetrieveSimpleRowTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Retrieve Simple Row",
  url = "http://retrieve-row-function.default.<<ip>>.nip.io/retrieveSimple",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 180300,
  ratePerSecond = RateSchedule().apply {
    ramp(1, 1, 600)
  },
  bodySupplier = wrap { index ->
    "\"testSimple\""
  }
)

/**
 * Only 50 tables are created by [getStoreDifferentTables] change this if the spec changes
 */
fun getRetrieveWithDataDifferentTablesTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Retrieve With Data Different Tables",
  url = "http://retrieve-row-function.default.<<ip>>.nip.io/retrieveWithData",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 1000,
  bodySupplier = wrap { index ->
    val modIndex = index % 50
    val table = "table_$modIndex"
    val key = "key_$modIndex"
    val columns = listOf("col1", "col2", "col3")

    """
        {
          "table": "$table",
          "key": "$key",
          "columns": ["${columns.joinToString("\", \"")}"]
        }
        """.trimIndent()
  }
)


/**
 * Only 50 cols are created by [getStoreDifferentCols] change this if the spec changes
 */
fun getRetrieveWithDataDifferentColsTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Retrieve With Data Different Columns",
  url = "http://retrieve-row-function.default.<<ip>>.nip.io/retrieveWithData",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 1000,
  bodySupplier = wrap { index ->
    val table = "table_StoreDifferentCols"
    val key = "key"
    val columns = listOf("col_${index % 50}")

    """
        {
          "table": "$table",
          "key": "$key",
          "columns": ["${columns.joinToString("\", \"")}"]
        }
        """.trimIndent()
  }
)

/**
 * We try to keep individual column values below 10MB
 * Test is designed to run for at least 5 minutes for good resource measurements
 */
fun getStoreRowIncreasingSizeTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Store Row Function Increasing Size Test",
  url = "http://store-row-function.default.<<ip>>.nip.io/storeWithData",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 600,
  ratePerSecond = RateSchedule.sequential(),
  bodySupplier = wrap { index ->
    val indexMod = (index / 6) % 100
    val table = "table_increasingSize"
    val key = "key_$indexMod"
    val buffer = createBuffer((index / 6) * 100 * 1024 / 3).toString()
    """
      {
        "table": "$table",
        "key": "$key",
        "columns": {
          "col1": "$buffer",
          "col2": "$buffer",
          "col3": "$buffer"
        }
      }
      """.trimIndent()
  }
)

/**
 * For this to work [getStoreRowIncreasingSizeTest] has to run at least once
 * Test is designed to run for at least 5 minutes for good resource measurements
 */
fun getRetrieveRowIncreasingSizeTest(): LoadTestDefinition = LoadTestDefinition(
  name = "Retrieve With Data Increasing Size Test",
  url = "http://retrieve-row-function.default.<<ip>>.nip.io/retrieveWithData",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 600,
  ratePerSecond = RateSchedule.sequential(),
  bodySupplier = wrap { index ->
    val indexMod = (index / 6) % 100
    val table = "table_increasingSize"
    val key = "key_$indexMod"
    val columns = listOf("col1", "col2", "col3")

    """
        {
          "table": "$table",
          "key": "$key",
          "columns": ["${columns.joinToString("\", \"")}"]
        }
        """.trimIndent()
  }
)

private fun createBuffer(sizeInBytes: Int): Buffer {
  val prefix = "Size $sizeInBytes".toByteArray()
  val filler = 'A'.code.toByte()
  val payload = ByteArray((sizeInBytes - prefix.size).coerceAtLeast(0)) { filler }

  return Buffer.buffer()
    .appendBytes(prefix)
    .appendBytes(payload)
}

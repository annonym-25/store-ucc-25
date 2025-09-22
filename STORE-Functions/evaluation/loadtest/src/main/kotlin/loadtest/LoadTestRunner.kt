package loadtest

import io.vertx.core.http.PoolOptions
import io.vertx.core.internal.logging.Logger
import io.vertx.core.internal.logging.LoggerFactory
import io.vertx.ext.web.client.WebClient
import io.vertx.ext.web.client.WebClientOptions
import io.vertx.kotlin.coroutines.CoroutineVerticle
import io.vertx.kotlin.coroutines.coAwait
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import java.io.File
import kotlin.system.measureTimeMillis

class LoadTestRunner(
  private val test: LoadTestDefinition
) : CoroutineVerticle() {

  companion object {
    val log: Logger = LoggerFactory.getLogger(this::class.java.name)
  }

  override suspend fun start() {

    val client = WebClient.create(vertx, WebClientOptions(), PoolOptions().apply {
      maxWaitQueueSize = -1
      http1MaxSize = 1000000
    })
    log.info("Prewarming '${test.name}' with 1 request...")
    try {
      val response = async {
        val request = client.requestAbs(test.method, test.url)
        test.headers.forEach { (k, v) -> request.putHeader(k, v) }
        val body = test.bodySupplier(0)
        if (body != null) {
          request.sendBuffer(body).coAwait()
        } else {
          request.send().coAwait()
        }
      }.await()

      log.info("Prewarm request completed with status ${response.statusCode()}")
    } catch (e: Exception) {
      log.warn("Prewarm request failed: ${e.message}")
    }

    log.info("Waiting 5 seconds after prewarm...")
    delay(5000)

    log.info("Running '${test.name}' with ${test.totalRequests} requests and profile ${test.ratePerSecond}")

    val futures = mutableListOf<Deferred<LoadTestResult>>()
    var cum = 0L
    val time = measureTimeMillis {
      (0 until test.totalRequests).forEach { i ->
        val rps = test.ratePerSecond.at(cum / 1000_000L)
        val reqDelay = 1000_000.0 / rps
        cum += reqDelay.toInt()
        val delayMs = (cum / 1000)
        val deferred = async {
          if (!test.ratePerSecond.isSequential()) {
            delay(delayMs)
          }
          if (i % 1000 == 0) {
            log.info("Current request: $i at $rps rps")
          }
          val timestamp = System.currentTimeMillis()
          val start = System.nanoTime()
          try {
            val body = test.bodySupplier(i)
            val request = client.requestAbs(test.method, test.url)
            test.headers.forEach { (k, v) -> request.putHeader(k, v) }

            val response = if (body != null) {
              request.sendBuffer(body).coAwait()
            } else {
              request.send().coAwait()
            }

            val latency = (System.nanoTime() - start) / 1_000_000
            LoadTestResult(
              index = i,
              timestamp = timestamp,
              latencyMs = latency,
              statusCode = response.statusCode(),
              success = response.statusCode() in 200..299
            )
          } catch (e: Exception) {
            val latency = (System.nanoTime() - start) / 1_000_000
            LoadTestResult(
              index = i,
              timestamp = timestamp,
              latencyMs = latency,
              statusCode = null,
              success = false,
              errorMessage = e.message
            )
          }
        }

        futures.add(deferred)
        if (test.ratePerSecond.isSequential()) {
          deferred.await()
        }
      }
    }
    log.info("Completed scheduling ${test.totalRequests} requests in $time ms")
    val results = futures.awaitAll()

    val path = "results/${test.name.replace(" ", "_")}.csv"

    writeResultsToCsv(results, path)
    log.info("Results exported as csv $path")
  }

  fun writeResultsToCsv(results: List<LoadTestResult>, path: String) {
    val file = File(path)
    file.parentFile.mkdirs()
    file.printWriter().use { out ->
      out.println("index,timestamp,latency_ms,status_code,success,error_message")
      results.sortedBy { it.index }.forEach { r ->
        val line = listOf(
          r.index,
          r.timestamp,
          r.latencyMs,
          r.statusCode ?: "",
          r.success,
          r.errorMessage?.replace(",", ";") ?: ""
        ).joinToString(",")
        out.println(line)
      }
    }
  }
}

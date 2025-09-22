package loadtest

import io.vertx.core.Vertx
import io.vertx.core.http.HttpMethod
import io.vertx.core.internal.logging.Logger
import io.vertx.core.internal.logging.LoggerFactory
import kotlinx.coroutines.runBlocking


object AllTestsRunner {
  @JvmStatic
  fun main(args: Array<String>) {
    runAll()
  }
}

object LocalTestsRunner {
  @JvmStatic
  fun main(args: Array<String>) {
    runLocal()
  }
}


object RepeatedTestsRunner {
  @JvmStatic
  fun main(args: Array<String>) = runBlocking {
    val log: Logger = LoggerFactory.getLogger(this::class.java.name)

    val vertx = Vertx.vertx()

    //val test = fileTests[3]
    //val test = rowTests[8]
    val test = fileTests[1]
    //val test = rowTests[3]
    //val test = workflowTests[5]
    //val test = fileTests[5]
    //val test = fileTests[6]
    //val test = rowTests[11]
    //val test = rowTests[12]
    try {
      repeat(5) {
        log.info("Running test: ${test.name} iteration ${it + 1}")
        vertx.deployVerticle(LoadTestRunner(test)).await()
        log.info("Finished test: ${test.name} iteration ${it + 1}")

        print("Press ENTER to continue to the next test execution... ")
        readLine()
      }
    } finally {
      vertx.close()
    }
  }
}


fun main() {
  val vertx = Vertx.vertx()

  //val test = getRetrieveFileLongTest()
  //val test = fileTests[3]
  //val test = getRetrieveRowSimpleLongTest()
  //val test = rowTests[8]
  val test = workflowTests[5]
  //val test = fileTests[1]
  //val test = rowTests[3]
  //val test = fileTests[5]
  //val test = rowTests[11]
  //val test = fileTests[6]
  //val test = rowTests[12]
  try {
    vertx.deployVerticle(LoadTestRunner(test)).await()
  } finally {
    vertx.close()
  }
}

fun runAll() = runBlocking {

  val log: Logger = LoggerFactory.getLogger(this::class.java.name)

  val vertx = Vertx.vertx()

  val allTests = fileTests + rowTests + workflowTests

  try {
    for (test in allTests) {
      log.info("Running test: ${test.name}")
      vertx.deployVerticle(LoadTestRunner(test)).await()
      log.info("Finished test: ${test.name}")
    }
  } finally {
    vertx.close()
  }
}

fun runLocal() = runBlocking {
  val vertx = Vertx.vertx()

  val test = LoadTestDefinition(
    name = "Retrieve Local Function Test",
    url = "http://localhost:8080/retrieve/test?filename=Test123",
    method = HttpMethod.GET,
    headers = emptyMap(),
    totalRequests = 500000,
    ratePerSecond = RateSchedule().apply {
      ramp(800, 20, 100)
    },
    bodySupplier = { null }
  )
  try {
    vertx.deployVerticle(LoadTestRunner(test)).await()
  } finally {
    vertx.close()
  }
}

val fileTests = arrayOf(
  getStoreFileTest(),
  getStoreWithNameTest(),
  getStoreWithNewNameTest(),
  getRetrieveFileTest(),
  getRetrieveMultipleFileTest(),
  getStoreFileIncreasingSizeTest(),
  getRetrieveFileIncreasingSizeTest()
)

val rowTests = arrayOf(
  getStoreRowTest(),
  getStoreSimpleRowTest(),
  getStoreRowNewKeyTest(),
  getStoreDifferentTables(),
  getStoreDifferentNewTables(),
  getStoreDifferentCols(),
  getStoreDifferentNewCols(),
  getRetrieveRowTest(),
  getRetrieveSimpleRowTest(),
  getRetrieveWithDataDifferentTablesTest(),
  getRetrieveWithDataDifferentColsTest(),
  getStoreRowIncreasingSizeTest(),
  getRetrieveRowIncreasingSizeTest()
)

val workflowTests = arrayOf(
  getSimpleSequentialFixed(),
  getSimpleSequentialDynamic(),
  getCounterQuotaFixed(),
  getCounterQuotaDynamic(),
  getShoppingCartFixed(),
  getShoppingCartDynamic()
)

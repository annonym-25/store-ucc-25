package loadtest

import io.vertx.core.http.HttpMethod

fun getSimpleSequentialFixed(): LoadTestDefinition = LoadTestDefinition(
  name = "Simple Sequential Workflow Fixed",
  url = "http://trigger-workflow.default.<<ip>>.nip.io/triggerWorkflow",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 100,
  bodySupplier = wrap { "\"test\"" }
)

fun getSimpleSequentialDynamic(): LoadTestDefinition = LoadTestDefinition(
  name = "Simple Sequential Workflow Dynamic",
  url = "http://trigger-workflow.default.<<ip>>.nip.io/triggerWorkflow",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 100,
  bodySupplier = wrap { index -> "\"test_$index\"" }
)

fun getCounterQuotaFixed(): LoadTestDefinition = LoadTestDefinition(
  name = "Counter Quota Workflow Fixed",
  url = "http://trigger-counter-workflow.default.<<ip>>.nip.io/triggerWorkflow",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 100,
  bodySupplier = wrap { "\"test\"" }
)

fun getCounterQuotaDynamic(): LoadTestDefinition = LoadTestDefinition(
  name = "Counter Quota Workflow Dynamic",
  url = "http://trigger-counter-workflow.default.<<ip>>.nip.io/triggerWorkflow",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 100,
  bodySupplier = wrap { index -> "\"test_$index\"" }
)

fun getShoppingCartFixed(): LoadTestDefinition = LoadTestDefinition(
  name = "Shopping Cart Workflow Fixed",
  url = "http://trigger-shoppingcart-workflow.default.<<ip>>.nip.io/triggerWorkflow",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 100,
  bodySupplier = wrap {
    """{"userId": "2", "itemName": "banana2", "quantity": 3}"""
  }
)

fun getShoppingCartDynamic(): LoadTestDefinition = LoadTestDefinition(
  name = "Shopping Cart Workflow Dynamic",
  url = "http://trigger-shoppingcart-workflow.default.<<ip>>.nip.io/triggerWorkflow",
  method = HttpMethod.POST,
  headers = mapOf("Content-Type" to "application/json"),
  totalRequests = 29400,
  ratePerSecond = RateSchedule().apply {
    ramp(1, 0.16, 600)
  },
  bodySupplier = wrap { index ->
    val userId = (index % 10) + 1
    val item = "item_$index"
    val quantity = (1..5).random()
    """{"userId": "$userId", "itemName": "$item", "quantity": $quantity}"""
  }
)

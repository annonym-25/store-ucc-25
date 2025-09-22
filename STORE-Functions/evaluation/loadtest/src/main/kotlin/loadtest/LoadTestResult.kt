package loadtest

data class LoadTestResult(
  val index: Int,
  val timestamp: Long,
  val latencyMs: Long,
  val statusCode: Int?,
  val success: Boolean,
  val errorMessage: String? = null
)

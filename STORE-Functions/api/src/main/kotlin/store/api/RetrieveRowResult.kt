package store.api


data class RetrieveRowResult(
    val success: Boolean,
    val data: Map<String, Any?>? = null,
    val errorMessage: String? = null,
    val version: Long? = null
)
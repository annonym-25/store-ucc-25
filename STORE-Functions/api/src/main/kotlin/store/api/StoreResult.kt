package store.api

data class StoreResult(
    val success: Boolean,
    val key: String? = null,
    val provider: String? = null,
    val errorMessage: String? = null,
    val version: Long? = null
)
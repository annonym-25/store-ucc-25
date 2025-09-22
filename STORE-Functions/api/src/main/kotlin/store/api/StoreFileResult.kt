package store.api

data class StoreFileResult(
    val success: Boolean,
    val location: String? = null,
    val errorMessage: String? = null,
    val version: Long? = null
)
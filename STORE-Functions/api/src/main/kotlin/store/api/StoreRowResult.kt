package store.api

data class StoreRowResult(
    val success: Boolean,
    val rowKey: String? = null,
    val tableName: String? = null,
    val errorMessage: String? = null,
    val version: Long? = null,
)
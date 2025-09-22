package store.api

data class RetrieveRowRequest(
    val tableName: String,
    val rowKey: String,
    val columns: List<String>? = null,
    val meta: Boolean = false
)
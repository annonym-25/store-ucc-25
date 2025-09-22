package store.api

data class StoreRowRequest(
    val tableName: String? = null,
    val rowKey: String? = null,
    val columns: Map<String, ColumnValue<Any>>,
    val ttl: Int? = null,
    val timestamp: Long? = null,
    val securityLevel: SecurityLevel? = null,
    val customIdentities: List<Identity>? = null,
    val version: Long? = null
)


data class ColumnValue<T>(
    val value: T,
    val type: ValueType?,
)

enum class ValueType(val typeName: String) {
    TEXT("TEXT"),
    INT("INT"),
    BIGINT("BIGINT"),
    FLOAT("FLOAT"),
    DOUBLE("DOUBLE"),
    BOOLEAN("BOOLEAN"),
    UUID("UUID"),
    TIMESTAMP("TIMESTAMP"),
    BLOB("BLOB");

    companion object {
        fun fromString(type: String): ValueType? {
            return entries.find { it.typeName.equals(type, ignoreCase = true) }
        }
    }
}
package store.api

@DslMarker
annotation class StoreDsl


@StoreDsl
class StoreRequestBuilder {
    lateinit var key: String
    lateinit var data: ByteArray
    var version: Long? = null

    var securityLevel: SecurityLevel? = null
    var customIdentities: List<Identity>? = null

    fun build() = StoreRequest(
        key = key,
        data = data,
        securityLevel = securityLevel,
        customIdentities = customIdentities,
        version = version
    )
}


@StoreDsl
class StoreFileRequestBuilder {
    lateinit var name: String
    lateinit var content: ByteArray
    var metadata: Map<String, String> = emptyMap()
    var ttlSeconds: Int? = null
    var tags: List<String> = emptyList()
    var version: Long? = null

    var securityLevel: SecurityLevel? = null
    var customIdentities: List<Identity>? = null

    fun build() = StoreFileRequest(
        name = name,
        content = content,
        metadata = metadata,
        ttlSeconds = ttlSeconds,
        tags = tags,
        securityLevel = securityLevel,
        customIdentities = customIdentities,
        version = version
    )
}

@StoreDsl
class StoreRowRequestBuilder {
    lateinit var tableName: String
    lateinit var rowKey: String

    private val _columns = mutableMapOf<String, ColumnValue<Any>>()
    var ttl: Int? = null
    var timestamp: Long? = null

    var securityLevel: SecurityLevel? = null
    var customIdentities: List<Identity>? = null

    var version: Long? = null

    /** Add or replace one column. */
    fun column(name: String, value: Any, type: ValueType? = null) {
        _columns[name] = ColumnValue(value, type)
    }

    /** Convenience for several columns at once. */
    fun columns(vararg pairs: Pair<String, Any>) {
        pairs.forEach { (n, v) -> column(n, v) }
    }

    /** Convenience for several columns at once. */
    fun columns(map: Map<String, Any>) {
        map.forEach { (n, v) -> column(n, v) }
    }

    fun build() = StoreRowRequest(
        tableName = tableName,
        rowKey = rowKey,
        columns = _columns,
        ttl = ttl,
        timestamp = timestamp,
        securityLevel = securityLevel,
        customIdentities = customIdentities,
        version = version
    )
}

/**
 * Syntactic sugar to make client more versatile
 */
fun StoreClient.store(config: StoreRequestBuilder.() -> Unit): StoreResult {
    val builder = StoreRequestBuilder().apply(config)
    return store(builder.build())
}

/**
 * Syntactic sugar to make client more versatile
 */
fun StoreClient.storeFile(config: StoreFileRequestBuilder.() -> Unit): StoreFileResult {
    val builder = StoreFileRequestBuilder().apply(config)
    return store(builder.build())
}

/**
 * Syntactic sugar to make client more versatile
 */
fun StoreClient.storeRow(
    config: StoreRowRequestBuilder.() -> Unit
): StoreRowResult {
    val builder = StoreRowRequestBuilder().apply(config)
    return store(builder.build())
}



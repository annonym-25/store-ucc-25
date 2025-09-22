package store.api

@DslMarker
annotation class RetrieveDsl

@RetrieveDsl
class RetrieveRequestBuilder {
    lateinit var key: String
    fun build() = RetrieveRequest(key)
}

@RetrieveDsl
class RetrieveFileRequestBuilder {
    lateinit var name: String
    fun build() = RetrieveFileRequest(name)
}

@StoreDsl
class RetrieveRowRequestBuilder {
    lateinit var tableName: String
    lateinit var rowKey: String

    private val _columns = mutableListOf<String>()
    var includeMeta: Boolean = false     // same semantics as “meta” flag

    fun column(name: String) {
        _columns += name
    }

    fun columns(vararg names: String) {
        _columns += names
    }

    fun columns(names: List<String>) {
        _columns += names
    }

    fun build() = RetrieveRowRequest(
        tableName = tableName,
        rowKey = rowKey,
        columns = _columns.takeIf { it.isNotEmpty() },
        meta = includeMeta
    )
}

/**
 * Syntactic sugar to make client more versatile
 */
fun StoreClient.retrieve(config: RetrieveRequestBuilder.() -> Unit): RetrieveResult {
    val builder = RetrieveRequestBuilder().apply(config)
    return retrieve(builder.build())
}


/**
 * Syntactic sugar to make client more versatile
 */
fun StoreClient.retrieveFile(config: RetrieveFileRequestBuilder.() -> Unit): RetrieveFileResult {
    val builder = RetrieveFileRequestBuilder().apply(config)
    return retrieve(builder.build())
}

/**
 * Syntactic sugar to make client more versatile
 */
fun StoreClient.retrieveRow(
    config: RetrieveRowRequestBuilder.() -> Unit
): RetrieveRowResult {
    val builder = RetrieveRowRequestBuilder().apply(config)
    return retrieve(builder.build())
}
package store.core

import store.api.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Dummy implementation of a storage backend that works locally
 * This can be used for testing.
 * In a serverless environment this does not make much sense due to context loss.
 */
class InMemoryStorageBackend : StorageBackend {

    private val storage = ConcurrentHashMap<String, ByteArray>()
    private val rowStorage =
        ConcurrentHashMap<String, ConcurrentHashMap<String, RowEntry>>()

    override fun storeFile(request: StoreFileRequest): StoreFileResult {
        return try {
            storage[request.name] = request.content
            StoreFileResult(
                success = true,
                location = "inmemory://${request.name}"
            )
        } catch (e: Exception) {
            StoreFileResult(
                success = false,
                errorMessage = "Failed to store: ${e.message}"
            )
        }
    }

    override fun retrieveFile(request: RetrieveFileRequest): RetrieveFileResult =
        RetrieveFileResult(success = true, content = storage[request.name], name = request.name)


    private data class RowEntry(
        val columns: MutableMap<String, ColumnValue<Any>>,
        val expireAtMillis: Long?,
        val timestampMicros: Long
    )

    override fun storeRow(request: StoreRowRequest): StoreRowResult {
        val table = request.tableName
        val key = request.rowKey

        if (table.isNullOrBlank() || key.isNullOrBlank()) {
            return StoreRowResult(
                success = false,
                errorMessage = "'tableName' and 'rowKey' must be provided."
            )
        }

        return try {
            val tableMap = rowStorage.computeIfAbsent(table) {
                ConcurrentHashMap()
            }
            val expireAt = request.ttl
                ?.takeIf { it > 0 }
                ?.let { System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(it.toLong()) }

            val tsMicros = request.timestamp ?: (System.currentTimeMillis() * 1_000)

            tableMap[key] = RowEntry(
                columns = request.columns.toMutableMap(),
                expireAtMillis = expireAt,
                timestampMicros = tsMicros
            )

            StoreRowResult(success = true)
        } catch (e: Exception) {
            StoreRowResult(success = false, errorMessage = "Failed to store row: ${e.message}")
        }
    }

    override fun retrieveRow(request: RetrieveRowRequest): RetrieveRowResult {
        val table = request.tableName
        val key = request.rowKey
        if (table.isBlank() || key.isBlank()) {
            return RetrieveRowResult(
                success = false,
                errorMessage = "'tableName' and 'rowKey' must be provided."
            )
        }

        val rowEntry = rowStorage[table]?.get(key) ?: return RetrieveRowResult(
            success = false,
            errorMessage = "Row not found."
        )

        rowEntry.expireAtMillis?.let { exp ->
            if (exp <= System.currentTimeMillis()) {
                rowStorage[table]?.remove(key)
                return RetrieveRowResult(
                    success = false,
                    errorMessage = "Row expired."
                )
            }
        }

        // Pick requested columns (or all when null/empty)
        val colsToReturn: Map<String, ColumnValue<Any>> = when {
            request.columns.isNullOrEmpty() -> rowEntry.columns
            else -> rowEntry.columns.filterKeys { it in request.columns!! }
        }

        val resultData = mutableMapOf<String, Any?>()
        colsToReturn.forEach { (k, v) -> resultData[k] = v.value }

        if (request.meta) {
            val remainingTtl = rowEntry.expireAtMillis?.let { exp ->
                ((exp - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
            }?.toInt()

            colsToReturn.keys.forEach { name ->
                resultData["${name}_ttl"] = remainingTtl
                resultData["${name}_ts"] = rowEntry.timestampMicros
            }
        }

        return RetrieveRowResult(
            success = true,
            data = resultData
        )
    }

    override fun store(request: StoreRequest): StoreResult {
        val res = storeFile(
            StoreFileRequest(
                request.key,
                content = request.data,
                securityLevel = request.securityLevel,
                customIdentities = request.customIdentities,
                version = request.version
            )
        )
        return StoreResult(res.success, res.location, "inmemory", res.errorMessage, res.version)
    }

    override fun retrieve(request: RetrieveRequest): RetrieveResult {
        val res = retrieveFile(RetrieveFileRequest(request.key))
        return RetrieveResult(res.name, res.content, "inmemory", res.success, res.errorMessage, res.version)
    }

    fun clear() {
        storage.clear()
        rowStorage.clear()
    }

    fun allFileKeys(): Set<String> = storage.keys
    fun allRowKeys(table: String): Set<String> =
        rowStorage[table]?.keys ?: emptySet()
}
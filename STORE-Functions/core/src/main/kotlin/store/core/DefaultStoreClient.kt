package store.core

import store.api.*


class DefaultStoreClient(
    private val backend: StorageBackend,
) : StoreClient {

    override fun storeFile(name: String, content: ByteArray, public: Boolean): StoreFileResult {
        return store(StoreFileRequest(name, content, securityLevel = if (public) SecurityLevel.PUBLIC else null))
    }

    override fun storeRow(
        table: String,
        id: String,
        columns: Map<String, Any>,
        public: Boolean
    ): StoreRowResult {
        return store(
            StoreRowRequest(
                tableName = table, rowKey = id, columns = columns.mapValues { (_, value) ->
                    ColumnValue(
                        value = value,
                        type = null
                    )
                },
                securityLevel = if (public) SecurityLevel.PUBLIC else null
            )
        )
    }

    override fun store(
        key: String,
        data: ByteArray,
        public: Boolean
    ): StoreResult {
        return store(StoreRequest(key, data, securityLevel = if (public) SecurityLevel.PUBLIC else null))
    }

    override fun store(request: StoreFileRequest): StoreFileResult {
        validateSecurityConfig(request.securityLevel, request.customIdentities)
        return backend.storeFile(request)
    }

    override fun store(request: StoreRowRequest): StoreRowResult {
        validateSecurityConfig(request.securityLevel, request.customIdentities)
        return backend.storeRow(request)
    }

    override fun store(request: StoreRequest): StoreResult {
        validateSecurityConfig(request.securityLevel, request.customIdentities)
        return backend.store(request)
    }

    override fun retrieveFile(name: String): RetrieveFileResult {
        return retrieve(RetrieveFileRequest(name = name))
    }

    override fun retrieveRow(
        table: String,
        id: String,
        vararg columns: String
    ): RetrieveRowResult {
        return retrieve(RetrieveRowRequest(tableName = table, rowKey = id, columns = columns.toList()))
    }

    override fun retrieve(key: String): RetrieveResult {
        return retrieve(RetrieveRequest(key = key))
    }

    override fun retrieve(request: RetrieveFileRequest): RetrieveFileResult {
        return backend.retrieveFile(request)
    }

    override fun retrieve(request: RetrieveRowRequest): RetrieveRowResult {
        return backend.retrieveRow(request)
    }

    override fun retrieve(request: RetrieveRequest): RetrieveResult {
        return backend.retrieve(request)
    }

    private fun validateSecurityConfig(
        securityLevel: SecurityLevel?,
        customIdentities: List<Identity>?
    ) {
        if (securityLevel == SecurityLevel.CUSTOM) {
            require(!customIdentities.isNullOrEmpty()) {
                "SecurityLevel CUSTOM requires at least one identity."
            }
        } else {
            require(customIdentities.isNullOrEmpty()) {
                "Custom identities must only be set when SecurityLevel is CUSTOM."
            }
        }
    }
}
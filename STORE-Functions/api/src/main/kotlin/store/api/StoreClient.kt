package store.api

interface StoreClient {
    fun storeFile(name: String, content: ByteArray, public: Boolean = false): StoreFileResult
    fun storeRow(table: String, id: String, columns: Map<String, Any>, public: Boolean = false): StoreRowResult
    fun store(key: String, data: ByteArray, public: Boolean = false): StoreResult
    fun store(request: StoreFileRequest): StoreFileResult
    fun store(request: StoreRowRequest): StoreRowResult
    fun store(request: StoreRequest): StoreResult

    fun retrieveFile(name: String): RetrieveFileResult
    fun retrieveRow(table: String, id: String, vararg columns: String): RetrieveRowResult
    fun retrieve(key: String): RetrieveResult
    fun retrieve(request: RetrieveFileRequest): RetrieveFileResult
    fun retrieve(request: RetrieveRowRequest): RetrieveRowResult
    fun retrieve(request: RetrieveRequest): RetrieveResult
}
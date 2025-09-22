package store.core

import store.api.*

interface StorageBackend {
    fun storeFile(request: StoreFileRequest): StoreFileResult

    fun retrieveFile(request: RetrieveFileRequest): RetrieveFileResult

    fun storeRow(request: StoreRowRequest): StoreRowResult

    fun retrieveRow(request: RetrieveRowRequest): RetrieveRowResult

    fun store(request: StoreRequest): StoreResult

    fun retrieve(request: RetrieveRequest): RetrieveResult
}
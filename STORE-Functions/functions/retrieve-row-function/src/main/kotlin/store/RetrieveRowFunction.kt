package store

import store.api.StoreClient
import store.api.retrieveRow
import io.quarkus.funqy.Funq
import jakarta.inject.Inject

class RetrieveRowFunction {

    @Inject
    lateinit var client: StoreClient

    @Funq
    fun retrieve(input: String): String {
        val response = client.retrieveRow {
            tableName = "test"
            rowKey = input.ifBlank { "test" }
            column("testCol")
            column("testCol2")
            columns("testCol3", "testCol4")
        }

        return if (response.success) {
            "Retrieved row successfully: ${response.data} bytes"
        } else {
            "Error retrieving file: ${response.errorMessage}"
        }
    }

    @Funq
    fun retrieveSimple(input: String): String {
        val response = client.retrieveRow("test", input.ifBlank { "testSimple" }, "testCol", "testCol2")

        return if (response.success) {
            "Retrieved row successfully: ${response.data}"
        } else {
            "Error retrieving row: ${response.errorMessage}"
        }
    }

    @Funq
    fun retrieveWithData(input: RetrieveRequest): String {
        val response = client.retrieveRow {
            tableName = input.table.ifBlank { "test" }
            rowKey = input.key.ifBlank { "test" }
            columns(input.columns)
        }
        return if (response.success) {
            "Retrieved row successfully: ${response.data}"
        } else {
            "Error retrieving row: ${response.errorMessage}"
        }
    }
}

data class RetrieveRequest(val table: String, val key: String, val columns: List<String>)
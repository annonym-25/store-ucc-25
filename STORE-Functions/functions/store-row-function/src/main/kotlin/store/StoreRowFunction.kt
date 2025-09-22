package store

import store.api.*
import io.quarkus.funqy.Funq
import jakarta.inject.Inject
import jakarta.inject.Provider

class StoreRowFunction @Inject constructor(
    private val client: StoreClient,
    private val identityResolver: Provider<IdentityResolver>
) {


    @Funq
    fun store(input: String): String {
        //Demo for custom security level
        val response = client.storeRow {
            tableName = "test"
            rowKey = input.ifBlank { "test" }
            column("testCol", 2, ValueType.INT)
            column("testCol2", "test_test")
            columns("testCol3" to "test3", "testCol4" to "test4")
            securityLevel = SecurityLevel.CUSTOM
            customIdentities = identityResolver.get().getIdentity() + FunctionIdentity("default.retrieve-row-function")
        }
        return if (response.success) {
            "Stored row successfully: ${response.tableName} ${response.rowKey}"
        } else {
            "Error storing row: ${response.errorMessage}"
        }
    }

    @Funq
    fun storeSimple(input: String): String {
        val response = client.storeRow(
            "test",
            input.ifBlank { "testSimple" },
            mapOf("testCol" to 2, "testCol2" to "test_i_test"),
            public = true
        )

        return if (response.success) {
            "Stored row successfully: ${response.tableName} ${response.rowKey}"
        } else {
            "Error storing row: ${response.errorMessage}"
        }
    }

    @Funq
    fun storeWithData(input: StoreRequest): String {
        val response = client.storeRow {
            tableName = input.table.ifBlank { "test" }
            rowKey = input.key.ifBlank { "test" }
            columns(input.columns)
            securityLevel = SecurityLevel.PUBLIC
        }
        return if (response.success) {
            "Stored row successfully: ${response.tableName} ${response.rowKey}"
        } else {
            "Error storing row: ${response.errorMessage}"
        }
    }
}

data class StoreRequest(val table: String, val key: String, val columns: Map<String, String>)
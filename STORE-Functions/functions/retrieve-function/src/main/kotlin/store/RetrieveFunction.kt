package store

import store.api.StoreClient
import store.api.retrieveFile
import io.quarkus.funqy.Funq
import jakarta.inject.Inject

class RetrieveFunction {

    @Inject
    lateinit var client: StoreClient

    @Funq
    fun retrieveSimple(input: String): String {
        val response = client.retrieveFile(input.ifEmpty { "testfile" })
        return if (response.success) {
            "Retrieved file successfully: ${response.size ?: 0} bytes"
        } else {
            "Error retrieving file: ${response.errorMessage}"
        }
    }

    @Funq
    fun retrieve(input: String): String {
        val response = client.retrieveFile {
            name = input.ifEmpty { "testfile" }
        }
        return if (response.success) {
            "Retrieved file successfully: ${response.size ?: 0} bytes"
        } else {
            "Error retrieving file: ${response.errorMessage}"
        }
    }

}
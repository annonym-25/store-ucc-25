package store

import store.api.SecurityLevel
import store.api.StoreClient
import store.api.storeFile
import io.quarkus.funqy.Funq
import jakarta.inject.Inject

class StoreFunction {

    @Inject
    lateinit var client: StoreClient

    @Funq
    fun storeSimple(input: String): String {
        val response = client.storeFile("testsimple", input.toByteArray())
        return if (response.success) {
            "Stored file successfully: ${response.location}"
        } else {
            "Error storing file: ${response.errorMessage}"
        }
    }

    @Funq
    fun store(input: String): String {
        val response = client.storeFile {
            securityLevel = SecurityLevel.PUBLIC
            content = input.toByteArray()
            name = "testfile"
        }
        return if (response.success) {
            "Stored file successfully: ${response.location}"
        } else {
            "Error storing file: ${response.errorMessage}"
        }
    }

    @Funq
    fun storeWithName(input: StoreRequest): String {
        val response = client.storeFile {
            securityLevel = SecurityLevel.PUBLIC
            content = input.content.toByteArray()
            name = input.name
        }

        return if (response.success) {
            "Stored file successfully: ${response.location}"
        } else {
            "Error storing file: ${response.errorMessage}"
        }
    }
}

data class StoreRequest(val name: String, val content: String)

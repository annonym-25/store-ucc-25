package store

import store.api.SecurityLevel
import store.api.StoreClient
import store.api.storeFile
import io.quarkus.funqy.Context
import io.quarkus.funqy.Funq
import io.quarkus.funqy.knative.events.CloudEvent
import io.quarkus.funqy.knative.events.CloudEventMapping
import jakarta.inject.Inject
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class WorkflowStepOne {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }

    @Inject
    lateinit var client: StoreClient

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "step1")
    fun store(input: String, @Context cloudEvent: CloudEvent<Any>): String {
        log.info(cloudEvent.toString())
        val response = client.storeFile {
            securityLevel = SecurityLevel.WORKFLOW
            content = input.toByteArray()
            name = "step1"
        }
        return if (response.success) {
            "Stored file successfully: ${response.location}"
        } else {
            "Error storing file: ${response.errorMessage}"
        }
    }
}
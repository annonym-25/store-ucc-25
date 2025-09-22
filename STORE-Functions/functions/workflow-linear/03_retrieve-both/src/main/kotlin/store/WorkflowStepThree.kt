package store

import store.api.StoreClient
import io.quarkus.funqy.Context
import io.quarkus.funqy.Funq
import io.quarkus.funqy.knative.events.CloudEvent
import io.quarkus.funqy.knative.events.CloudEventMapping
import jakarta.inject.Inject
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class WorkflowStepThree {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }

    @Inject
    lateinit var client: StoreClient

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "step3")
    fun store(input: String?, @Context cloudEvent: CloudEvent<Any>): String {
        log.info(cloudEvent.toString())
        val file = client.retrieveFile("step1")
        if (!file.success || file.content == null) {
            return "Could not retrieve file: ${file.errorMessage}"
        }
        if (input.isNullOrBlank()) {
            return "No input received"
        }
        val row = client.retrieveRow("step2", input)
        return if (row.success) {
            "Retrieved file and row successfully: ${row.data}, ${String(file.content!!)}"
        } else {
            "Error retrieving row: ${row.errorMessage}"
        }
    }
}
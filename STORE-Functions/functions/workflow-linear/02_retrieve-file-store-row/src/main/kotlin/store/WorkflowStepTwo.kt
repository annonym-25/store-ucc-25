package store

import store.api.StoreClient
import store.api.storeRow
import store.binding.quarkus.WorkflowContext
import io.quarkus.funqy.Context
import io.quarkus.funqy.Funq
import io.quarkus.funqy.knative.events.CloudEvent
import io.quarkus.funqy.knative.events.CloudEventMapping
import jakarta.inject.Inject
import jakarta.inject.Provider
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class WorkflowStepTwo @Inject constructor(
    val client: StoreClient,
    val workflowContextProvider: Provider<WorkflowContext>
) {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "step2")
    fun store(input: String?, @Context cloudEvent: CloudEvent<Any>): String {
        log.info(cloudEvent.toString())
        val file = client.retrieveFile("step1")
        if (!file.success || file.content == null) {
            return "Could not retrieve file: ${file.errorMessage}"
        }

        val response = client.storeRow {
            tableName = "step2"
            //TODO do we automatically prefix this internally (is there any usecase where we do not want that?)
            val workflowId = workflowContextProvider.get().workflowId() ?: ""
            rowKey = workflowId + "step2"
            column("input", String(file.content!!))
            column("workflowId", workflowId)
        }
        return if (response.success) {
            "${response.rowKey}"
        } else {
            ""
        }
    }
}
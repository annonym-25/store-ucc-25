package store

import io.quarkus.funqy.Funq
import io.vertx.mutiny.core.buffer.Buffer
import io.vertx.mutiny.ext.web.client.WebClient
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.*

class WorkflowTriggerFunction(
    private val webClient: WebClient
) {

    private val brokerUrl = "http://broker-ingress.knative-eventing.svc.cluster.local/default/default"


    @Funq
    fun triggerWorkflow(input: CartUpdateRequest?): String {
        val workflowId = UUID.randomUUID().toString()
        val payload = input ?: run {
            val itemNames = listOf("apple", "banana", "carrot", "donut", "eggs")
            val quantities = listOf(0, 1, 2, 3, 4, 5)
            CartUpdateRequest(
                userId = "1",
                itemName = itemNames.random(),
                quantity = quantities.random()
            )
        }

        val response = webClient.postAbs(brokerUrl)
            .putHeader("ce-id", workflowId)
            .putHeader("ce-specversion", "1.0")
            .putHeader("ce-source", "workflow-trigger")
            .putHeader("ce-type", "workflow.shoppingcart.start")
            .putHeader("Content-Type", "application/json")
            .sendBufferAndAwait(Buffer.buffer(Json.encodeToString(payload)))

        return "CloudEvent responded with ${response.statusCode()}"
    }
}

@Serializable
data class CartUpdateRequest(
    val userId: String? = null,
    val itemName: String? = null,
    val quantity: Int? = null
)

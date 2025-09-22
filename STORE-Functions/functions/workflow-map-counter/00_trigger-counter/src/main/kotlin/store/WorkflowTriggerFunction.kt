package store

import io.quarkus.funqy.Funq
import io.vertx.mutiny.ext.web.client.WebClient
import java.util.*


class WorkflowTriggerFunction(
    private val webClient: WebClient
) {

    private val brokerUrl = "http://broker-ingress.knative-eventing.svc.cluster.local/default/default"


    @Funq
    fun triggerWorkflow(input: String?): String {
        val workflowId = UUID.randomUUID().toString()

        val response = webClient.postAbs(brokerUrl)
            .putHeader("ce-id", workflowId)
            .putHeader("ce-specversion", "1.0")
            .putHeader("ce-source", "workflow-trigger")
            .putHeader("ce-type", "workflow.counter.start")
            .putHeader("Content-Type", "application/json")
            .sendJsonAndAwait(input)

        return "CloudEvent responded with ${response.statusCode()}"

    }
}

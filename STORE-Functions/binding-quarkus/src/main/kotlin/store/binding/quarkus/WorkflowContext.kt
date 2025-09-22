package store.binding.quarkus

import io.quarkus.vertx.http.runtime.CurrentVertxRequest
import jakarta.enterprise.context.RequestScoped
import jakarta.inject.Inject

@RequestScoped
class WorkflowContext @Inject constructor(private val currentVertxRequest: CurrentVertxRequest) {


    fun workflowId(): String? {
        return currentVertxRequest.current["workflowId"]
    }
}
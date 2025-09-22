package store.binding.quarkus

import store.core.WorkflowNameResolver
import io.vertx.ext.web.Router
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.event.Observes
import jakarta.inject.Inject
import java.util.*


private const val WORKFLOW_ID_HEADER = "ce-workflowId"

/**
 * Use some magic and funqy internal information to intercept and adapt requests.
 * This only supports the header cloudevent format due to technical limitations
 *
 * A cleaner implementation would entail changes to the funqy-knative-eventing quarkus extension.
 * At least some hooks into the system would be great.
 */
@ApplicationScoped
class RequestInterceptor @Inject constructor(private val workflowNameResolver: WorkflowNameResolver) {

    fun setup(@Observes router: Router) {
        router.route().order(-10).handler { ctx ->
            val workflowId = ctx.request().getHeader(WORKFLOW_ID_HEADER) ?: createNewWorkflowExecutionId()
            if (workflowId != null) {
                ctx.put("workflowId", workflowId)
            }

            ctx.addHeadersEndHandler {
                val response = ctx.response()
                if (!response.headers().contains(WORKFLOW_ID_HEADER) && workflowId != null) {
                    response.putHeader(WORKFLOW_ID_HEADER, workflowId)
                }
            }
            ctx.next()
        }
    }

    fun createNewWorkflowExecutionId(): String? {
        return if (workflowNameResolver.getWorkflowName() != null) UUID.randomUUID().toString() else null
    }
}
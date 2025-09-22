package store.binding.quarkus

import store.api.FunctionIdentity
import store.api.Identity
import store.api.IdentityResolver
import store.api.WorkflowIdentity
import store.core.FunctionNameResolver
import store.core.WorkflowNameResolver
import jakarta.enterprise.context.RequestScoped
import jakarta.inject.Inject

@RequestScoped
class CloudEventInterceptingIdentityResolver @Inject constructor(
    val workflowContext: WorkflowContext,
    val functionNameResolver: FunctionNameResolver,
    val workflowNameResolver: WorkflowNameResolver
) : IdentityResolver {

    override fun getIdentity(): List<Identity> {
        val functionIdentity = FunctionIdentity(functionNameResolver.getName())
        val workflowName = workflowNameResolver.getWorkflowName()
        val workflowId = workflowContext.workflowId()
        if (workflowId == null || workflowName == null) return listOf(functionIdentity)
        return listOf(functionIdentity, WorkflowIdentity(workflowName, workflowId))
    }
}